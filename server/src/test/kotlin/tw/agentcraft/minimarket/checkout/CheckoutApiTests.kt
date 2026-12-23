package tw.agentcraft.minimarket.checkout

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.transaction.PlatformTransactionManager
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tw.agentcraft.minimarket.cart.domain.CartLine
import tw.agentcraft.minimarket.cart.domain.CartQuote
import tw.agentcraft.minimarket.cart.domain.QuotedLine
import tw.agentcraft.minimarket.orders.CartRequest
import tw.agentcraft.minimarket.orders.OrderService
import java.math.BigDecimal
import java.nio.file.Path
import kotlin.test.assertEquals

/** 經正式安全設定（匿名、無 CSRF）呼叫結帳 API；金額為測試用合成值。 */
@WebMvcTest(CheckoutController::class, properties = [
    "minimarket.checkout.home-delivery-fee=70",
    "minimarket.checkout.coupons[0].code=TEST40",
    "minimarket.checkout.coupons[0].amount=40",
    "minimarket.checkout.coupons[0].min-spend=100"
])
@Import(tw.agentcraft.minimarket.orders.StoreSecurity::class, tw.agentcraft.minimarket.demo.DemoSettings::class)
class CheckoutApiTests {
    @Autowired private lateinit var mvc: MockMvc
    @MockitoBean private lateinit var orders: OrderService
    @MockitoBean private lateinit var jdbc: JdbcTemplate
    @MockitoBean private lateinit var transactions: PlatformTransactionManager

    private val mapper = JsonMapper.builder().build()
    private val spec = mapper.readTree(Path.of("../postman/specs/minimarket.json").toFile())
    private val cart = CartRequest(listOf(CartLine(1, 2)))

    private fun stubCart() {
        val line = QuotedLine(1, "合成茶", BigDecimal("60"), 2, BigDecimal("120"))
        org.mockito.Mockito.`when`(orders.quote(cart)).thenReturn(CartQuote(listOf(line), BigDecimal("120")))
    }
    private fun quote(body: String) = mvc.perform(post("/api/checkout/quote").contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().response
    private fun body(extra: String) = """{"lines":[{"productId":1,"quantity":2}],$extra}"""
    private fun assertMatchesSchema(name: String, json: JsonNode) {
        val schema = spec.path("components").path("schemas").path(name)
        assertEquals(schema.path("properties").propertyNames().toSet(), json.propertyNames().toSet(), "$name 欄位須與 OpenAPI 一致")
    }

    @Test fun `取貨選項回傳可用性與運費並符合契約`() {
        val response = mvc.perform(get("/api/checkout/options")).andReturn().response
        assertEquals(200, response.status)
        val json = mapper.readTree(response.contentAsString)
        assertMatchesSchema("CheckoutOptions", json)
        json.path("shippingMethods").values().forEach { assertMatchesSchema("ShippingOption", it) }
        assertEquals(listOf(true, false, true), json.path("shippingMethods").values().map { it.path("available").asBoolean() })
        assertEquals(
            spec.path("components").path("schemas").path("ShippingMethod").path("enum").values().map { it.asString() },
            json.path("shippingMethods").values().map { it.path("method").asString() }
        )
    }

    @Test fun `匿名試算套用運費與優惠碼並符合契約`() {
        stubCart()
        val response = quote(body(""""shippingMethod":"HOME_DELIVERY","couponCode":"test40""""))
        assertEquals(200, response.status)
        val json = mapper.readTree(response.contentAsString)
        assertMatchesSchema("CheckoutQuote", json)
        assertEquals(150, json.path("total").asInt())
        assertEquals(40, json.path("discount").asInt())
    }

    @Test fun `非法輸入回 400 未開放的取貨方式回 409`() {
        stubCart()
        val invalidCoupon = quote(body(""""shippingMethod":"HOME_DELIVERY","couponCode":"NOPE""""))
        assertEquals(400, invalidCoupon.status)
        assertEquals("優惠碼無效", mapper.readTree(invalidCoupon.getContentAsString(Charsets.UTF_8)).path("error").asString())
        assertEquals(400, quote(body(""""shippingMethod":"DRONE"""")).status)
        assertEquals(400, quote("""{"lines":[{"productId":1,"quantity":2}]}""").status)
        assertEquals(400, quote(body(""""shippingMethod":"HOME_DELIVERY","shippingFee":0""")).status)
        assertEquals(409, quote(body(""""shippingMethod":"CONVENIENCE_STORE"""")).status)
    }
}
