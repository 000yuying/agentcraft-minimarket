package tw.agentcraft.minimarket

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 跨任務流程：上架（S033）→ 搜尋（S026）→ 試算（S023）→ 庫存不足（S041）→ 下單與重送（S045）→ 推進（S031）→ 查單（S028）。 */
@Tag("integration")
@Import(TestcontainersConfiguration::class)
@AutoConfigureMockMvc
@SpringBootTest
class CombinedStoreFlowIntegrationTests {
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var jdbc: JdbcTemplate
    private val mapper = JsonMapper.builder().build()
    private val manager = user("combined-manager").roles("MANAGER")
    private val name = "整合流程測試商品"

    @AfterEach fun cleanup() {
        val orders = jdbc.queryForList("SELECT order_id FROM guest_order_lines WHERE name=?", UUID::class.java, name)
        jdbc.update("DELETE FROM guest_order_lines WHERE name=?", name)
        orders.forEach { jdbc.update("DELETE FROM guest_orders WHERE id=?", it) }
        jdbc.update("DELETE FROM products WHERE name=?", name)
    }

    private fun call(expected: Int, request: MockHttpServletRequestBuilder, body: String? = null): JsonNode {
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body)
        val response = mvc.perform(request).andReturn().response
        assertEquals(expected, response.status, response.contentAsString)
        return mapper.readTree(response.getContentAsString(Charsets.UTF_8))
    }

    @Test fun `店長上架後訪客可搜尋試算下單 店長推進後訪客查到進度且庫存只扣一次`() {
        val id = call(201, post("/api/admin/products").with(manager).with(csrf()),
            """{"name":"$name","category":"整合測試","unitPrice":60,"stock":3}""").path("product").path("id").asLong()
        fun stock() = call(200, get("/api/products/$id")).path("product").path("stock").asInt()
        fun cart(quantity: Int) = """{"lines":[{"productId":$id,"quantity":$quantity}]}"""

        // 以下訪客請求都不帶登入與 CSRF，經合併後的正式安全設定。
        assertEquals(id, call(200, get("/api/products").param("q", "整合流程").param("inStock", "true")).get(0).path("id").asLong())
        assertTrue(call(200, get("/api/categories")).values().any { it.path("name").asString() == "整合測試" })
        call(200, get("/api/checkout/options"))
        assertEquals(120, call(200, post("/api/checkout/quote"), """{"lines":[{"productId":$id,"quantity":2}],"shippingMethod":"STORE_PICKUP"}""").path("total").asInt())

        val key = UUID.randomUUID().toString()
        assertEquals("INSUFFICIENT_STOCK", call(409, post("/api/orders").header("Idempotency-Key", key), cart(4)).path("code").asString())
        assertEquals(3, stock())
        val order = call(201, post("/api/orders").header("Idempotency-Key", key), cart(2)).path("id").asString()
        assertEquals(order, call(201, post("/api/orders").header("Idempotency-Key", key), cart(2)).path("id").asString())
        assertEquals(1, stock(), "試算、失敗與重送都不可多扣庫存")

        // 手機末三碼尚無寫入路徑（S028 待決定），以 SQL 補測試用假資料。
        jdbc.update("UPDATE guest_orders SET phone_last3='246' WHERE id=?", UUID.fromString(order))
        val number = jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, UUID.fromString(order))
        call(200, post("/api/admin/orders/$order/status").with(manager).with(csrf()), """{"status":"PREPARING"}""")
        call(409, post("/api/admin/orders/$order/status").with(manager).with(csrf()), """{"status":"PREPARING"}""")
        val found = call(200, post("/api/orders/lookup"), """{"orderNumber":"$number","phoneLast3":"246"}""")
        assertEquals("PREPARING", found.path("status").asString())
        assertEquals(listOf(true, true, false), found.path("steps").values().map { it.path("reached").asBoolean() })
        assertTrue(found.path("steps").get(1).path("at").isString, "後台 API 推進也要留下時間")
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM order_status_events WHERE order_id=?", Int::class.java, UUID.fromString(order)))
        assertEquals(1, stock())
    }
}
