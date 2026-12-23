package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** MINI-S041：結帳時庫存不足擋下；以真實 PostgreSQL 與多執行緒同時送單驗證不超賣。 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "MINI_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["minimarket.throttle.orders-per-minute=1000"])
class StockGuardIntegrationTests {
    companion object {
        @JvmStatic @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            val url = System.getenv("MINI_TEST_DATABASE_URL")
            require(url.endsWith("/agentcraft_mini_s004_test")) { "只允許 MiniMarket 專用測試資料庫" }
            registry.add("spring.datasource.url") { url }
            registry.add("spring.datasource.username") { System.getenv("MINI_TEST_DATABASE_USERNAME") }
            registry.add("spring.datasource.password") { System.getenv("MINI_TEST_DATABASE_PASSWORD") }
        }
        private const val TEA = 92001L
        private const val COOKIE = 92002L
        private const val NUTS = 92003L
    }

    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate
    private val client = HttpClient.newHttpClient()
    private val mapper = JsonMapper.builder().build()

    private fun order(body: String, key: UUID = UUID.randomUUID()): HttpResponse<String> = client.send(
        HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/orders")).timeout(java.time.Duration.ofSeconds(30))
            .header("Content-Type", "application/json").header("Idempotency-Key", key.toString())
            .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
        HttpResponse.BodyHandlers.ofString())
    private fun cart(vararg lines: Pair<Long, Int>) =
        lines.joinToString(",", """{"lines":[""", "]}") { """{"productId":${it.first},"quantity":${it.second}}""" }
    private fun stock(id: Long) = jdbc.queryForObject("SELECT stock FROM products WHERE id=?", Int::class.java, id)!!
    private fun soldQuantity(id: Long) = jdbc.queryForObject("SELECT COALESCE(SUM(quantity),0) FROM guest_order_lines WHERE product_id=?", Int::class.java, id)!!

    /** 所有執行緒先在柵欄前等待，再同時送出，盡量讓交易彼此重疊。 */
    private fun race(bodies: List<String>): List<HttpResponse<String>> {
        val pool = Executors.newFixedThreadPool(bodies.size)
        val gate = CountDownLatch(1)
        try {
            val futures = bodies.map { body -> pool.submit(Callable { gate.await(); order(body) }) }
            gate.countDown()
            return futures.map { it.get(60, TimeUnit.SECONDS) }
        } finally { pool.shutdownNow() }
    }

    @BeforeEach fun seed() {
        jdbc.update("DELETE FROM guest_order_lines")
        jdbc.update("DELETE FROM guest_orders")
        jdbc.update("DELETE FROM product_variants")
        jdbc.update("DELETE FROM products")
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (?,'測試烏龍茶',520,5),(?,'測試奶油餅乾',180,10),(?,'測試綜合堅果',220,10)", TEA, COOKIE, NUTS)
    }

    @Test fun `二十個執行緒同時搶五件 只成立五筆且庫存歸零不為負`() {
        val results = race((1..20).map { cart(TEA to 1) })
        val codes = results.map { it.statusCode() }
        assertEquals(5, codes.count { it == 201 }, "狀態碼：$codes")
        assertEquals(15, codes.count { it == 409 }, "狀態碼：$codes")
        assertEquals(0, stock(TEA))
        assertEquals(5, soldQuantity(TEA))
        assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
    }

    @Test fun `多商品反向順序同時下單不死結且各商品售出量等於扣除量`() {
        // 一半購物車寫成 餅乾→堅果，另一半寫成 堅果→餅乾；服務端須依商品識別排序加鎖，否則可能死結回 500。
        val bodies = (1..16).map { if (it % 2 == 0) cart(COOKIE to 1, NUTS to 1) else cart(NUTS to 1, COOKIE to 1) }
        val codes = race(bodies).map { it.statusCode() }
        assertTrue(codes.none { it >= 500 }, "不得出現伺服器錯誤：$codes")
        assertEquals(10, codes.count { it == 201 }, "狀態碼：$codes")
        assertEquals(6, codes.count { it == 409 }, "狀態碼：$codes")
        for (id in listOf(COOKIE, NUTS)) {
            assertEquals(0, stock(id))
            assertEquals(10, soldQuantity(id))
        }
    }

    @Test fun `部分商品不足時整單不成立 回應列出不足品項且其他商品不扣庫存`() {
        val response = order(cart(TEA to 6, COOKIE to 1, NUTS to 1))
        assertEquals(409, response.statusCode())
        val body = mapper.readTree(response.body())
        assertEquals("INSUFFICIENT_STOCK", body.path("code").asString())
        assertTrue(body.path("error").asString().isNotBlank())
        val shortages = body.path("shortages")
        assertEquals(1, shortages.size())
        assertEquals(TEA, shortages.get(0).path("productId").asLong())
        assertEquals("測試烏龍茶", shortages.get(0).path("name").asString())
        assertEquals(6, shortages.get(0).path("requested").asInt())
        assertEquals(5, shortages.get(0).path("available").asInt())
        assertEquals(listOf(5, 10, 10), listOf(stock(TEA), stock(COOKIE), stock(NUTS)))
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
    }

    @Test fun `售完商品與多項不足依商品識別排序回報 調整後可成立`() {
        jdbc.update("UPDATE products SET stock=0 WHERE id=?", NUTS)
        val response = order(cart(NUTS to 1, TEA to 9))
        assertEquals(409, response.statusCode())
        val shortages = mapper.readTree(response.body()).path("shortages")
        assertEquals(listOf(TEA, NUTS), (0 until shortages.size()).map { shortages.get(it).path("productId").asLong() })
        assertEquals(listOf(5, 0), (0 until shortages.size()).map { shortages.get(it).path("available").asInt() })
        assertEquals(201, order(cart(TEA to 5)).statusCode())
        assertEquals(0, stock(TEA))
    }

    @Test fun `重送衝突仍回 409 但不帶庫存不足代碼`() {
        val key = UUID.randomUUID()
        assertEquals(201, order(cart(TEA to 1), key).statusCode())
        val conflict = order(cart(TEA to 2), key)
        assertEquals(409, conflict.statusCode())
        assertTrue(mapper.readTree(conflict.body()).path("code").isMissingNode)
        assertEquals(4, stock(TEA))
    }
}
