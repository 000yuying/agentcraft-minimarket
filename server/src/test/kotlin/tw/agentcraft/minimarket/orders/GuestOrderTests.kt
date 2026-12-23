package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.Callable
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Tag("integration")
@EnabledIfEnvironmentVariable(named="MINI_TEST_DATABASE_URL", matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties=["minimarket.throttle.orders-per-minute=1000"])
class GuestOrderTests {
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
    private val cart = """{"lines":[{"productId":91001,"quantity":2}]}"""
    private fun call(path: String, body: String? = null, key: UUID = UUID.randomUUID()): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(15))
        if (body != null) request.header("Content-Type","application/json").header("Idempotency-Key",key.toString()).POST(HttpRequest.BodyPublishers.ofString(body)) else request.GET()
        return client.send(request.build(),HttpResponse.BodyHandlers.ofString())
    }
    @BeforeEach fun seed() {
        jdbc.update("DELETE FROM guest_order_lines")
        jdbc.update("DELETE FROM guest_orders")
        jdbc.update("DELETE FROM products")
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (91001,'合成茶',19.90,3)")
    }
    @Test fun `商品 報價 下單 查詢與庫存更新完整流程`() {
        assertEquals(200,call("/").statusCode())
        val catalog = call("/api/products").body()
        assertTrue(catalog.contains("合成茶"))
        assertTrue(catalog.contains("\"category\":\"其他\""))
        assertTrue(catalog.contains("\"illustration\":null"))
        assertTrue(call("/api/cart/quote",cart).body().contains("39.80"))
        assertEquals(3,jdbc.queryForObject("SELECT stock FROM products WHERE id=91001",Int::class.java))
        val response = call("/api/orders",cart)
        assertEquals(201,response.statusCode())
        val mapper = tools.jackson.databind.json.JsonMapper.builder().build()
        val created = mapper.readTree(response.body())
        assertEquals("NEW", created.path("status").asString())
        java.time.Instant.parse(created.path("createdAt").asString())
        val id = Regex("\"id\":\"([^\"]+)\"").find(response.body())!!.groupValues[1]
        val found = call("/api/orders/$id")
        assertEquals(200,found.statusCode())
        assertEquals(created.path("status"), mapper.readTree(found.body()).path("status"))
        assertEquals(created.path("createdAt"), mapper.readTree(found.body()).path("createdAt"))
        assertEquals(1,jdbc.queryForObject("SELECT stock FROM products WHERE id=91001",Int::class.java))
        assertEquals(404,call("/api/orders/${UUID.randomUUID()}").statusCode())
        assertEquals(403,call("/api/private-probe").statusCode())
    }
    @Test fun `HTTP 建單取得可讀編號 冪等重送與查詢回傳同一編號`() {
        val mapper = tools.jackson.databind.json.JsonMapper.builder().build()
        val key = UUID.randomUUID()
        val response = call("/api/orders", cart, key)
        assertEquals(201, response.statusCode())
        val created = mapper.readTree(response.body())
        val number = created.path("orderNumber").asString("")
        assertTrue(Regex("MM-[0-9]{8}-[0-9]{3,}").matches(number), "建單回應須含可讀訂單編號：${response.body()}")
        val id = created.path("id").asString()
        assertEquals(number, jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, UUID.fromString(id)))
        val repeated = call("/api/orders", cart, key)
        assertEquals(201, repeated.statusCode())
        assertEquals(number, mapper.readTree(repeated.body()).path("orderNumber").asString(""))
        assertEquals(number, mapper.readTree(call("/api/orders/$id").body()).path("orderNumber").asString(""))
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
        val another = mapper.readTree(call("/api/orders", cart.replace("quantity\":2", "quantity\":1")).body())
        assertTrue(another.path("orderNumber").asString("") !in listOf("", number), "不同訂單須有不同編號")
    }
    @Test fun `同鍵多連線重送只建立一筆且不同內容回衝突`() {
        val key = UUID.randomUUID()
        val pool = Executors.newFixedThreadPool(6)
        try {
            val results = pool.invokeAll((1..6).map { Callable { call("/api/orders",cart,key) } }).map { it.get() }
            assertTrue(results.all { it.statusCode()==201 })
            assertEquals(1,results.map { it.body() }.toSet().size)
            assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM guest_orders",Int::class.java))
            assertEquals(1,jdbc.queryForObject("SELECT stock FROM products WHERE id=91001",Int::class.java))
            assertEquals(409,call("/api/orders",cart.replace("quantity\":2","quantity\":1"),key).statusCode())
        } finally { pool.shutdownNow() }
    }
    @Test fun `不同鍵同時搶購不得超賣`() {
        val pool = Executors.newFixedThreadPool(2)
        try {
            val results=pool.invokeAll((1..2).map { Callable { call("/api/orders",cart) } }).map { it.get().statusCode() }.sorted()
            assertEquals(listOf(201,409),results)
            assertEquals(1,jdbc.queryForObject("SELECT stock FROM products WHERE id=91001",Int::class.java))
        } finally { pool.shutdownNow() }
    }
    @Test fun `非法輸入與交易失敗不留下訂單或扣庫存`() {
        assertEquals(400,call("/api/orders",cart.replace("quantity\":2","quantity\":0")).statusCode())
        assertEquals(400,call("/api/orders",cart.replace("quantity\":2","quantity\":1.5")).statusCode())
        assertEquals(400,call("/api/orders",cart.replace("quantity\":2","quantity\":2,\"unitPrice\":0")).statusCode())
        assertEquals(409,call("/api/orders",cart.replace("quantity\":2","quantity\":4")).statusCode())
        assertEquals(400,call("/api/orders","""{"lines":[{"productId":99999,"quantity":1}]}""").statusCode())
        jdbc.execute("ALTER TABLE guest_order_lines ADD CONSTRAINT test_reject_line CHECK (quantity < 2)")
        try { assertEquals(500,call("/api/orders",cart).statusCode()) }
        finally { jdbc.execute("ALTER TABLE guest_order_lines DROP CONSTRAINT test_reject_line") }
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM guest_orders",Int::class.java))
        assertEquals(3,jdbc.queryForObject("SELECT stock FROM products WHERE id=91001",Int::class.java))
    }
}
