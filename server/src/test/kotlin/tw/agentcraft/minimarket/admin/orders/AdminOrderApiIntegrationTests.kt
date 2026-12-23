package tw.agentcraft.minimarket.admin.orders

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tw.agentcraft.minimarket.TestcontainersConfiguration
import tw.agentcraft.minimarket.cart.domain.CartLine
import tw.agentcraft.minimarket.orders.CartRequest
import tw.agentcraft.minimarket.orders.OrderService
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@AutoConfigureMockMvc
@SpringBootTest(properties = ["minimarket.throttle.orders-per-minute=1000", "minimarket.throttle.writes-per-minute=1000"])
class AdminOrderApiIntegrationTests {
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var orders: OrderService
    @Autowired private lateinit var service: AdminOrderService
    private val mapper = JsonMapper.builder().build()
    private val manager = user("s031-manager").roles("MANAGER")
    private val staff = user("s031-staff").roles("STAFF")
    private val products = mutableListOf<Long>()
    private val created = mutableListOf<UUID>()

    @BeforeEach fun seed() {
        for ((name, price) in listOf("後台訂單測試甲" to "120", "後台訂單測試乙" to "35.50")) {
            products += jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES (?,?,50) RETURNING id", Long::class.java, name, BigDecimal(price))!!
        }
    }

    @AfterEach fun cleanup() {
        created.forEach { jdbc.update("DELETE FROM guest_order_lines WHERE order_id=?", it); jdbc.update("DELETE FROM guest_orders WHERE id=?", it) }
        products.forEach { jdbc.update("DELETE FROM products WHERE id=?", it) }
        created.clear(); products.clear()
    }

    private fun order(vararg lines: Pair<Int, Int>): UUID =
        orders.create(UUID.randomUUID(), CartRequest(lines.map { (index, quantity) -> CartLine(products[index], quantity) })).id.also { created += it }
    private fun run(builder: MockHttpServletRequestBuilder): MockHttpServletResponse = mvc.perform(builder).andReturn().response
    private fun json(response: MockHttpServletResponse): JsonNode = mapper.readTree(response.contentAsString)
    private fun JsonNode.items(): List<JsonNode> = (0 until size()).map { get(it) }
    private fun advance(id: Any, body: String) = post("/api/admin/orders/$id/status").contentType(MediaType.APPLICATION_JSON).content(body)
    private fun status(id: UUID) = jdbc.queryForObject("SELECT status FROM guest_orders WHERE id=?", String::class.java, id)

    @Test fun `未登入回 401 店員回 403 且不改資料 缺 CSRF 回 403`() {
        val id = order(0 to 1)
        for (path in listOf("/api/admin/orders", "/api/admin/orders/$id")) {
            assertEquals(401, run(get(path)).status, path)
            assertEquals(403, run(get(path).with(staff)).status, path)
        }
        assertEquals(401, run(advance(id, """{"status":"PREPARING"}""").with(csrf())).status)
        // CSRF 檢查先於登入檢查，未帶 token 的寫入一律 403。
        assertEquals(403, run(advance(id, """{"status":"PREPARING"}""")).status)
        assertEquals(403, run(advance(id, """{"status":"PREPARING"}""").with(staff).with(csrf())).status)
        assertEquals(403, run(advance(id, """{"status":"PREPARING"}""").with(manager)).status)
        assertEquals("只有店長可以管理訂單", json(run(get("/api/admin/orders").with(staff))).path("error").asString())
        // 與商品後台共用安全鏈：未登入與缺 CSRF 都要回可讀的 JSON，不可誤說成沒有店長權限。
        assertEquals("請先登入店家後台", json(run(get("/api/admin/orders"))).path("error").asString())
        assertEquals("頁面已過期，請重新整理後再試", json(run(advance(id, """{"status":"PREPARING"}""").with(manager))).path("error").asString())
        assertEquals("只有店長可以維護商品", json(run(get("/api/admin/products").with(staff))).path("error").asString())
        assertEquals("NEW", status(id))
    }

    @Test fun `店長列表依狀態篩選 搜尋 分頁 排序並回傳各狀態數量`() {
        val before = json(run(get("/api/admin/orders").with(manager))).path("counts")
        val first = order(0 to 2, 1 to 1)
        val second = order(1 to 3)
        val third = order(0 to 1)
        service.advance(second, "PREPARING")
        service.advance(third, "PREPARING"); service.advance(third, "COMPLETED")

        val all = json(run(get("/api/admin/orders").with(manager).param("size", "100")))
        val counts = all.path("counts")
        for ((key, delta) in mapOf("NEW" to 1, "PREPARING" to 1, "COMPLETED" to 1, "ALL" to 3)) {
            assertEquals(before.path(key).asInt() + delta, counts.path(key).asInt(), key)
        }
        val times = all.path("orders").items().map { Instant.parse(it.path("createdAt").asString()) }
        assertEquals(times.sorted(), times, "預設由舊到新")
        val newest = json(run(get("/api/admin/orders").with(manager).param("sort", "newest").param("size", "100")))
        assertEquals(times.sortedDescending(), newest.path("orders").items().map { Instant.parse(it.path("createdAt").asString()) })

        val preparing = json(run(get("/api/admin/orders").with(manager).param("status", "PREPARING").param("size", "100")))
        assertTrue(preparing.path("orders").items().all { it.path("status").asString() == "PREPARING" })
        assertTrue(preparing.path("orders").items().any { it.path("id").asString() == second.toString() })
        assertEquals(counts.path("PREPARING").asInt(), preparing.path("totalItems").asInt())

        val found = json(run(get("/api/admin/orders").with(manager).param("q", "#" + first.toString().take(13).uppercase())))
        assertEquals(1, found.path("totalItems").asInt())
        val row = found.path("orders").get(0)
        assertEquals(first.toString(), row.path("id").asString())
        assertEquals(3, row.path("itemCount").asInt())
        assertEquals(2, row.path("lineCount").asInt())
        assertEquals(0, BigDecimal("275.50").compareTo(row.path("total").decimalValue()))
        assertEquals(1, found.path("counts").path("ALL").asInt())

        val paged = json(run(get("/api/admin/orders").with(manager).param("size", "1").param("page", "2")))
        assertEquals(1, paged.path("orders").size())
        assertEquals(paged.path("totalItems").asInt(), paged.path("totalPages").asInt())
        assertEquals(all.path("orders").get(1).path("id").asString(), paged.path("orders").get(0).path("id").asString())
        val beyond = json(run(get("/api/admin/orders").with(manager).param("page", "9999")))
        assertEquals(0, beyond.path("orders").size())
    }

    @Test fun `可用可讀編號或識別開頭搜尋 清單 明細與推進都回傳可讀編號`() {
        val first = order(0 to 1)
        val second = order(1 to 1)
        fun number(id: UUID) = jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, id)!!
        fun search(q: String) = run(get("/api/admin/orders").with(manager).param("q", q).param("size", "100"))
        fun ids(response: MockHttpServletResponse) = json(response).path("orders").items().map { it.path("id").asString() }
        val number = number(first)
        for (q in listOf(number, number.lowercase(), " #$number ")) {
            val response = search(q)
            assertEquals(200, response.status, q)
            assertTrue(first.toString() in ids(response), q)
            assertTrue(second.toString() !in ids(response), q)
            assertTrue(json(response).path("orders").items().all { it.path("orderNumber").asString("").startsWith(number) }, q)
            assertEquals(json(response).path("totalItems").asInt(), json(response).path("counts").path("ALL").asInt(), q)
        }
        val sameDay = ids(search(number.take(12)))
        assertTrue(first.toString() in sameDay && second.toString() in sameDay, "同一天的編號開頭可找到兩筆")
        val byId = json(search(second.toString().take(13)))
        assertEquals(1, byId.path("totalItems").asInt())
        assertEquals(number(second), byId.path("orders").get(0).path("orderNumber").asString(""))
        assertEquals(0, json(search("MM-20000101-999")).path("totalItems").asInt())
        for (q in listOf("MM%", "MM-2026_223", "MMX", "MM-" + "1".repeat(30))) assertEquals(400, search(q).status, q)

        assertEquals(number, json(run(get("/api/admin/orders/$first").with(manager))).path("orderNumber").asString(""))
        assertEquals(number, json(run(advance(first, """{"status":"PREPARING"}""").with(manager).with(csrf()))).path("orderNumber").asString(""))
    }

    @Test fun `列表非法參數回 400`() {
        val invalid = listOf("status" to "SHIPPED", "status" to "new", "page" to "0", "page" to "abc", "size" to "0",
            "size" to "101", "sort" to "due", "q" to "訂單", "q" to "x".repeat(37), "q" to "1' OR '1'='1")
        for ((name, value) in invalid) {
            val response = run(get("/api/admin/orders").with(manager).param(name, value))
            assertEquals(400, response.status, "$name=$value")
            assertTrue(json(response).path("error").asString().isNotBlank())
        }
    }

    @Test fun `店長查看明細含揀貨清單 不存在 404 非法識別 400`() {
        val id = order(0 to 2, 1 to 1)
        val detail = json(run(get("/api/admin/orders/$id").with(manager)))
        assertEquals("NEW", detail.path("status").asString())
        assertEquals("PREPARING", detail.path("nextStatus").asString())
        assertEquals(3, detail.path("itemCount").asInt())
        assertEquals(listOf("後台訂單測試甲", "後台訂單測試乙"), detail.path("lines").items().map { it.path("name").asString() })
        assertEquals(listOf(2, 1), detail.path("lines").items().map { it.path("quantity").asInt() })
        assertEquals(404, run(get("/api/admin/orders/${UUID.randomUUID()}").with(manager)).status)
        assertEquals(400, run(get("/api/admin/orders/not-a-uuid").with(manager)).status)
    }

    @Test fun `狀態只能逐步前進 重送跳級倒退回 409 並附目前狀態`() {
        val id = order(0 to 1)
        assertEquals(409, run(advance(id, """{"status":"COMPLETED"}""").with(manager).with(csrf())).status, "不可跳級")
        val moved = run(advance(id, """{"status":"PREPARING"}""").with(manager).with(csrf()))
        assertEquals(200, moved.status)
        assertEquals("PREPARING", json(moved).path("status").asString())
        assertEquals("COMPLETED", json(moved).path("nextStatus").asString())
        val repeated = run(advance(id, """{"status":"PREPARING"}""").with(manager).with(csrf()))
        assertEquals(409, repeated.status, "重送不重複變更")
        assertEquals("PREPARING", json(repeated).path("currentStatus").asString())
        assertEquals(409, run(advance(id, """{"status":"NEW"}""").with(manager).with(csrf())).status, "不可倒退")
        val done = json(run(advance(id, """{"status":"COMPLETED"}""").with(manager).with(csrf())))
        assertEquals("COMPLETED", done.path("status").asString())
        assertNull(done.path("nextStatus").asString(null))
        assertEquals(409, run(advance(id, """{"status":"COMPLETED"}""").with(manager).with(csrf())).status)
        assertEquals("COMPLETED", status(id))
    }

    @Test fun `狀態推進的非法輸入與不存在訂單`() {
        val id = order(0 to 1)
        for (body in listOf("""{"status":"SHIPPED"}""", "{}", """{"status":null}""", "not json")) {
            assertEquals(400, run(advance(id, body).with(manager).with(csrf())).status, body)
        }
        assertEquals(400, run(advance("not-a-uuid", """{"status":"PREPARING"}""").with(manager).with(csrf())).status)
        assertEquals(404, run(advance(UUID.randomUUID(), """{"status":"PREPARING"}""").with(manager).with(csrf())).status)
        assertEquals("NEW", status(id))
    }

    @Test fun `兩位店長同時推進同一筆只有一次成功`() {
        val id = order(0 to 1)
        val pool = Executors.newFixedThreadPool(4)
        try {
            val results = (1..4).map { pool.submit(Callable { runCatching { service.advance(id, "PREPARING") }.isSuccess }) }.map { it.get() }
            assertEquals(1, results.count { it })
        } finally { pool.shutdownNow() }
        assertEquals("PREPARING", status(id))
    }
}
