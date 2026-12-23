package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import tools.jackson.databind.json.JsonMapper
import tw.agentcraft.minimarket.cart.domain.CartLine
import java.nio.file.Path
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** MINI-S041：庫存不足 409 回應的 JSON 形狀需與 OpenAPI StockShortageError 一致。 */
@org.springframework.context.annotation.Import(tw.agentcraft.minimarket.demo.DemoSettings::class)
@WebMvcTest(OrderController::class)
class StockShortageContractTests {
    @Autowired private lateinit var mvc: MockMvc
    @MockitoBean private lateinit var orders: OrderService
    @MockitoBean private lateinit var jdbc: JdbcTemplate
    private val mapper = JsonMapper.builder().build()

    @Test
    @WithMockUser
    fun `庫存不足回 409 並列出品項 欄位與 OpenAPI 必填欄位一致`() {
        val key = UUID.randomUUID()
        val request = CartRequest(listOf(CartLine(60001, 3)))
        Mockito.`when`(orders.create(key, request)).thenThrow(StockShortageConflict(listOf(StockShortage(60001, "合成測試茶葉", 3, 1))))
        val response = mvc.perform(post("/api/orders").with(csrf()).header("Idempotency-Key", key)
            .contentType(MediaType.APPLICATION_JSON).content("""{"lines":[{"productId":60001,"quantity":3}]}""")).andReturn().response
        assertEquals(409, response.status)
        val body = mapper.readTree(response.contentAsString)
        assertEquals("INSUFFICIENT_STOCK", body.path("code").asString())
        assertEquals("有 1 樣商品庫存不足，請調整數量後再送出", body.path("error").asString())
        val line = body.path("shortages").get(0)
        assertEquals(listOf(60001L, 3L, 1L), listOf(line.path("productId").asLong(), line.path("requested").asLong(), line.path("available").asLong()))
        assertEquals("合成測試茶葉", line.path("name").asString())

        val schemas = mapper.readTree(Path.of("../postman/specs/minimarket.json").toFile()).path("components").path("schemas")
        for (field in schemas.path("StockShortageError").path("required").values()) assertTrue(body.has(field.asString()), "缺少欄位 ${field.asString()}")
        for (field in schemas.path("StockShortage").path("required").values()) assertTrue(line.has(field.asString()), "缺少欄位 ${field.asString()}")
        assertTrue(schemas.path("StockShortage").path("required").size() == 4)
    }
}
