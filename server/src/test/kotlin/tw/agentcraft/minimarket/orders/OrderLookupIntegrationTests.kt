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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private fun registerDatabase(registry: DynamicPropertyRegistry) {
    val url = System.getenv("MINI_TEST_DATABASE_URL")
    require(url.endsWith("/agentcraft_mini_s004_test")) { "只允許 MiniMarket 專用測試資料庫" }
    registry.add("spring.datasource.url") { url }
    registry.add("spring.datasource.username") { System.getenv("MINI_TEST_DATABASE_USERNAME") }
    registry.add("spring.datasource.password") { System.getenv("MINI_TEST_DATABASE_PASSWORD") }
}

abstract class OrderLookupBase {
    @LocalServerPort protected var port: Int = 0
    @Autowired protected lateinit var jdbc: JdbcTemplate
    private val client = HttpClient.newHttpClient()
    protected val mapper = tools.jackson.databind.json.JsonMapper.builder().build()
    // 測試用的假資料，只有三位數字，不對應任何真實電話。
    protected val phone = "246"

    protected fun lookup(orderNumber: String, last3: String, rawBody: String? = null): HttpResponse<String> =
        client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/orders/lookup")).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(rawBody ?: """{"orderNumber":"$orderNumber","phoneLast3":"$last3"}""")).build(), HttpResponse.BodyHandlers.ofString())

    @BeforeEach fun seed() {
        jdbc.update("DELETE FROM guest_order_lines")
        jdbc.update("DELETE FROM guest_orders")
        jdbc.update("DELETE FROM products")
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (92001,'合成茶',19.90,3)")
    }

    protected fun order(last3: String? = phone, quantity: Int = 2): Pair<UUID, String> {
        val id = UUID.randomUUID()
        jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total,phone_last3) VALUES (?,?,?,?,?)", id, UUID.randomUUID(), "lookup-test", 19.90 * quantity, last3)
        jdbc.update("INSERT INTO guest_order_lines(order_id,product_id,name,unit_price,quantity,subtotal) VALUES (?,?,?,?,?,?)", id, 92001, "合成茶", 19.90, quantity, 19.90 * quantity)
        return id to jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, id)!!
    }
}

@Tag("integration")
@EnabledIfEnvironmentVariable(named = "MINI_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["minimarket.throttle.lookup-ip-failures=1000", "minimarket.throttle.lookup-order-failures=5", "minimarket.throttle.writes-per-minute=1000"])
class OrderLookupIntegrationTests : OrderLookupBase() {
    companion object { @JvmStatic @DynamicPropertySource fun database(registry: DynamicPropertyRegistry) = registerDatabase(registry) }

    @Test fun `訂單編號依日期遞增且符合格式`() {
        val numbers = (1..3).map { order().second }
        assertTrue(numbers.all { Regex("MM-[0-9]{8}-[0-9]{3}").matches(it) }, numbers.toString())
        val sequence = numbers.map { it.takeLast(3).toInt() }
        assertEquals(listOf(sequence[0], sequence[0] + 1, sequence[0] + 2), sequence)
        assertEquals(1, numbers.map { it.substring(3, 11) }.toSet().size)
    }

    private fun place(key: UUID, body: String): HttpResponse<String> =
        HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/orders")).header("Content-Type", "application/json")
            .header("Idempotency-Key", key.toString()).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())

    @Test fun `下單留末三碼後可用編號查單，重送不同末三碼會被擋下`() {
        val key = UUID.randomUUID()
        fun body(last3: String) = """{"lines":[{"productId":92001,"quantity":1}],"phoneLast3":$last3}"""
        val created = place(key, body("\"$phone\""))
        assertEquals(201, created.statusCode())
        val number = mapper.readTree(created.body()).path("orderNumber").asString()
        assertEquals(200, lookup(number, phone).statusCode())
        assertEquals(404, lookup(number, "999").statusCode())
        assertEquals(number, mapper.readTree(place(key, body("\"$phone\"")).body()).path("orderNumber").asString())
        assertEquals(409, place(key, body("\"999\"")).statusCode())
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
        assertEquals(2, jdbc.queryForObject("SELECT stock FROM products WHERE id=92001", Int::class.java))
    }

    @Test fun `末三碼可不填，格式不對則不建單不扣庫存`() {
        val lines = """"lines":[{"productId":92001,"quantity":1}]"""
        for (bad in listOf("", "12", "0912345678", "12a", "１２３")) assertEquals(400, place(UUID.randomUUID(), """{$lines,"phoneLast3":"$bad"}""").statusCode(), bad)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
        assertEquals(3, jdbc.queryForObject("SELECT stock FROM products WHERE id=92001", Int::class.java))
        assertEquals(201, place(UUID.randomUUID(), """{$lines}""").statusCode())
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM guest_orders WHERE phone_last3 IS NULL", Int::class.java))
    }

    @Test fun `編號與末三碼正確時回狀態進度與品項且不含個資`() {
        val (_, number) = order()
        val response = lookup(number.lowercase(), " $phone ")
        assertEquals(200, response.statusCode())
        assertEquals("no-store", response.headers().firstValue("Cache-Control").get().substringBefore(",").trim())
        val body = mapper.readTree(response.body())
        assertEquals(number, body.path("orderNumber").asString())
        assertEquals("NEW", body.path("status").asString())
        assertEquals(1, body.path("lines").size())
        assertEquals("合成茶", body.path("lines").path(0).path("name").asString())
        val steps = body.path("steps")
        assertEquals(listOf("NEW", "PREPARING", "COMPLETED"), (0 until 3).map { steps.path(it).path("code").asString() })
        assertEquals(listOf(true, false, false), (0 until 3).map { steps.path(it).path("reached").asBoolean() })
        assertEquals(listOf(true, false, false), (0 until 3).map { steps.path(it).path("current").asBoolean() })
        assertNotNull(steps.path(0).path("at").asString())
        assertFalse(response.body().contains("phone", ignoreCase = true), "回應不得含手機欄位")
        assertFalse(response.body().contains(phone))
        assertFalse(body.has("id"), "不外洩內部 UUID")
    }

    @Test fun `狀態變更後進度與時間由歷程記錄`() {
        val (id, number) = order()
        jdbc.update("UPDATE guest_orders SET status='PREPARING' WHERE id=?", id)
        val preparing = mapper.readTree(lookup(number, phone).body())
        assertEquals("PREPARING", preparing.path("status").asString())
        assertEquals(listOf(true, true, false), (0 until 3).map { preparing.path("steps").path(it).path("reached").asBoolean() })
        assertEquals(listOf(false, true, false), (0 until 3).map { preparing.path("steps").path(it).path("current").asBoolean() })
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM order_status_events WHERE order_id=?", Int::class.java, id))
        jdbc.update("UPDATE guest_orders SET status='COMPLETED' WHERE id=?", id)
        val done = mapper.readTree(lookup(number, phone).body())
        assertEquals(listOf(true, true, true), (0 until 3).map { done.path("steps").path(it).path("reached").asBoolean() })
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM order_status_events WHERE order_id=?", Int::class.java, id))
        // 狀態未變的更新不重複記錄。
        jdbc.update("UPDATE guest_orders SET status='COMPLETED' WHERE id=?", id)
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM order_status_events WHERE order_id=?", Int::class.java, id))
    }

    @Test fun `編號不存在 末三碼不符 未登記手機都回相同的 404`() {
        val (_, number) = order()
        val (_, noPhone) = order(last3 = null)
        val missing = lookup("MM-20000101-999", phone)
        val wrong = lookup(number, "000")
        val unregistered = lookup(noPhone, phone)
        listOf(missing, wrong, unregistered).forEach { assertEquals(404, it.statusCode()) }
        assertEquals(1, setOf(missing.body(), wrong.body(), unregistered.body()).size, "三種失敗訊息必須完全相同")
        assertEquals(200, lookup(number, phone).statusCode())
    }

    @Test fun `格式錯誤回 400 且不誤傷`() {
        order()
        listOf(lookup("abc", phone), lookup("MM-20261213-018", "12"), lookup("MM-20261213-018", "12a"), lookup("", ""),
            lookup("", "", """{"orderNumber":"MM-20261213-018","phoneLast3":"123","extra":1}"""), lookup("", "", "{}"), lookup("", "", "not json"),
            lookup("", "", """{"orderNumber":null,"phoneLast3":null}""")).forEach { assertEquals(400, it.statusCode(), it.body()) }
    }

    @Test fun `同一編號猜錯五次後鎖定連正確答案也暫時拒絕`() {
        val (_, number) = order()
        repeat(5) { assertEquals(404, lookup(number, "00$it").statusCode()) }
        val blocked = lookup(number, phone)
        assertEquals(429, blocked.statusCode())
        assertTrue(blocked.headers().firstValue("Retry-After").get().toLong() > 0)
        // 其他訂單不受影響。
        val (_, other) = order()
        assertEquals(200, lookup(other, phone).statusCode())
    }

    @Test fun `不存在的編號也會被鎖定行為與存在時一致`() {
        repeat(5) { assertEquals(404, lookup("MM-20000101-123", "00$it").statusCode()) }
        assertEquals(429, lookup("MM-20000101-123", "999").statusCode())
    }

    @Test fun `成功查詢會清掉該編號的失敗次數`() {
        val (_, number) = order()
        repeat(4) { assertEquals(404, lookup(number, "00$it").statusCode()) }
        assertEquals(200, lookup(number, phone).statusCode())
        repeat(4) { assertEquals(404, lookup(number, "00$it").statusCode()) }
        assertEquals(200, lookup(number, phone).statusCode())
    }

    @Test fun `既有 GET 以 UUID 查單仍可用`() {
        val (id, _) = order()
        val client = HttpClient.newHttpClient()
        val get = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/orders/$id")).GET().build(), HttpResponse.BodyHandlers.ofString())
        assertEquals(200, get.statusCode())
    }
}

@Tag("integration")
@EnabledIfEnvironmentVariable(named = "MINI_TEST_DATABASE_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["minimarket.throttle.lookup-ip-failures=3", "minimarket.throttle.lookup-order-failures=1000", "minimarket.throttle.writes-per-minute=1000"])
class OrderLookupIpThrottleTests : OrderLookupBase() {
    companion object { @JvmStatic @DynamicPropertySource fun database(registry: DynamicPropertyRegistry) = registerDatabase(registry) }

    @Test fun `同一 IP 逐一嘗試不同編號累積失敗後被擋`() {
        val (_, number) = order()
        repeat(3) { assertEquals(404, lookup("MM-20000101-00$it", phone).statusCode()) }
        assertEquals(429, lookup(number, phone).statusCode())
    }
}
