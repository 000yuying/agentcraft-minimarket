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
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** MINI-S045：以真實 HTTP 與 PostgreSQL 驗證下單重送識別（Idempotency-Key）只建立一筆訂單。 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "MINI_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = ["minimarket.throttle.orders-per-minute=1000"])
class IdempotencyIntegrationTests {
    companion object {
        @JvmStatic @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            val url = System.getenv("MINI_TEST_DATABASE_URL")
            require(url.endsWith("/agentcraft_mini_s004_test")) { "只允許 MiniMarket 專用測試資料庫" }
            registry.add("spring.datasource.url") { url }
            registry.add("spring.datasource.username") { System.getenv("MINI_TEST_DATABASE_USERNAME") }
            registry.add("spring.datasource.password") { System.getenv("MINI_TEST_DATABASE_PASSWORD") }
        }
    }

    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate
    private val client = HttpClient.newHttpClient()
    private val cart = """{"lines":[{"productId":92001,"quantity":1}]}"""

    private fun post(body: String, key: String?): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/orders")).timeout(java.time.Duration.ofSeconds(20))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body))
        if (key != null) request.header("Idempotency-Key", key)
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }
    private fun count(sql: String) = jdbc.queryForObject(sql, Int::class.java)!!
    private fun stock() = count("SELECT stock FROM products WHERE id=92001")

    @BeforeEach fun seed() {
        jdbc.update("DELETE FROM guest_order_lines")
        jdbc.update("DELETE FROM guest_orders")
        jdbc.update("DELETE FROM products")
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (92001,'合成餅乾',10.00,50)")
    }

    @Test fun `二十條連線同時用同一識別重送只建立一筆訂單且只扣一次庫存`() {
        val key = UUID.randomUUID().toString()
        val threads = 20
        val pool = Executors.newFixedThreadPool(threads)
        try {
            val futures = pool.invokeAll((1..threads).map { Callable { post(cart, key) } })
            val results = futures.map { it.get() }
            assertTrue(results.all { it.statusCode() == 201 }, results.map { it.statusCode() }.toString())
            assertEquals(1, results.map { it.body() }.toSet().size, "所有回應必須是同一筆訂單")
            assertEquals(1, count("SELECT count(*) FROM guest_orders WHERE request_key='$key'"))
            assertEquals(1, count("SELECT count(*) FROM guest_order_lines"))
            assertEquals(49, stock())
        } finally { pool.shutdownNow() }
    }

    @Test fun `同一識別同時送不同內容只會有一種內容成立 其餘回衝突`() {
        val key = UUID.randomUUID().toString()
        val bodies = listOf(cart, """{"lines":[{"productId":92001,"quantity":2}]}""")
        val pool = Executors.newFixedThreadPool(8)
        try {
            val results = pool.invokeAll((0 until 8).map { i -> Callable { bodies[i % 2] to post(bodies[i % 2], key) } }).map { it.get() }
            val statuses = results.map { it.second.statusCode() }
            val winners = results.filter { it.second.statusCode() == 201 }.map { it.first }.toSet()
            assertEquals(1, winners.size, "只能有一種內容成立：$statuses")
            val winner = winners.single()
            results.forEach { (body, response) ->
                assertEquals(if (body == winner) 201 else 409, response.statusCode(), "送出 $body，勝出內容 $winner，全部狀態 $statuses")
            }
            assertEquals(1, results.filter { it.first == winner }.map { it.second.body() }.toSet().size)
            assertEquals(1, count("SELECT count(*) FROM guest_orders"))
            assertEquals(1, count("SELECT count(*) FROM guest_order_lines"))
            val bought = count("SELECT quantity FROM guest_order_lines")
            assertEquals(if (winner == cart) 1 else 2, bought, "訂單數量必須來自勝出內容")
            assertEquals(50 - bought, stock())
        } finally { pool.shutdownNow() }
    }

    @Test fun `不同識別各自建立訂單 同時重送互不影響`() {
        val keys = (1..5).map { UUID.randomUUID().toString() }
        val pool = Executors.newFixedThreadPool(15)
        try {
            val results = pool.invokeAll(keys.flatMap { k -> (1..3).map { Callable { k to post(cart, k) } } }).map { it.get() }
            assertTrue(results.all { it.second.statusCode() == 201 })
            keys.forEach { k -> assertEquals(1, results.filter { it.first == k }.map { it.second.body() }.toSet().size) }
            assertEquals(5, count("SELECT count(*) FROM guest_orders"))
            assertEquals(45, stock())
        } finally { pool.shutdownNow() }
    }

    @Test fun `原訂單成立後庫存售完 同識別重送仍回原訂單而非庫存不足`() {
        jdbc.update("UPDATE products SET stock=1 WHERE id=92001")
        val key = UUID.randomUUID().toString()
        val first = post(cart, key)
        assertEquals(201, first.statusCode())
        assertEquals(0, stock())
        val again = post(cart, key)
        assertEquals(201, again.statusCode())
        assertEquals(first.body(), again.body())
        assertEquals(409, post(cart, UUID.randomUUID().toString()).statusCode())
        assertEquals(1, count("SELECT count(*) FROM guest_orders"))
    }

    @Test fun `首次因庫存不足失敗不佔用識別 補貨後同識別可成立`() {
        jdbc.update("UPDATE products SET stock=0 WHERE id=92001")
        val key = UUID.randomUUID().toString()
        assertEquals(409, post(cart, key).statusCode())
        assertEquals(0, count("SELECT count(*) FROM guest_orders"))
        jdbc.update("UPDATE products SET stock=5 WHERE id=92001")
        assertEquals(201, post(cart, key).statusCode())
        assertEquals(4, stock())
    }

    @Test fun `缺少或格式錯誤的識別被拒絕且不建立訂單`() {
        val missing = post(cart, null)
        val invalid = post(cart, "not-a-uuid")
        assertEquals(400, missing.statusCode())
        assertEquals(400, invalid.statusCode())
        assertEquals(0, count("SELECT count(*) FROM guest_orders"))
        assertEquals(50, stock())
    }

    @Test fun `明細順序不同但內容相同視為同一購物車`() {
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (92002,'合成糖',5.00,50)")
        val key = UUID.randomUUID().toString()
        val a = """{"lines":[{"productId":92001,"quantity":1},{"productId":92002,"quantity":2}]}"""
        val b = """{"lines":[{"productId":92002,"quantity":2},{"productId":92001,"quantity":1}]}"""
        val first = post(a, key)
        val second = post(b, key)
        assertEquals(201, first.statusCode())
        assertEquals(201, second.statusCode())
        assertEquals(first.body(), second.body())
        assertEquals(1, count("SELECT count(*) FROM guest_orders"))
        assertEquals(49, stock())
    }
}
