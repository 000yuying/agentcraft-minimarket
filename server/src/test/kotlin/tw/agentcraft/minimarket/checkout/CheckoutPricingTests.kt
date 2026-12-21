package tw.agentcraft.minimarket.checkout

import org.junit.jupiter.api.Test
import tw.agentcraft.minimarket.cart.domain.CartQuote
import java.math.BigDecimal
import kotlin.test.*

// 金額皆為測試用合成值，不代表店家定價。
class CheckoutPricingTests {
    private fun money(value: String) = BigDecimal(value)
    private fun cart(total: String) = CartQuote(emptyList(), money(total))
    private val policy = CheckoutPolicy(
        convenienceStoreFee = money("30"), homeDeliveryFee = money("70"), freeShippingThreshold = money("500"),
        coupons = listOf(Coupon("TEST40", money("40"), money("200")), Coupon("BIG", money("999")))
    )
    private fun price(total: String, method: ShippingMethod = ShippingMethod.HOME_DELIVERY, code: String? = null) =
        priceCheckout(cart(total), method, code, policy)

    @Test fun `未達門檻收運費 達門檻免運`() {
        assertEquals(money("569.99"), price("499.99").total)
        val free = price("500.00")
        assertTrue(free.freeShippingApplied)
        assertEquals(money("500.00"), free.total)
        assertFalse(price("500", ShippingMethod.STORE_PICKUP).freeShippingApplied)
    }

    @Test fun `優惠碼不分大小寫且免運看折扣前小計`() {
        val quote = price("500", code = " test40 ")
        assertEquals("TEST40", quote.couponCode)
        assertEquals(money("40"), quote.discount)
        assertEquals(money("460"), quote.total)
    }

    @Test fun `折扣最多折到商品小計歸零 不折抵運費`() {
        val quote = price("100", code = "BIG")
        assertEquals(money("100"), quote.discount)
        assertEquals(money("70"), quote.total)
    }

    @Test fun `空白優惠碼視為未使用`() {
        assertNull(price("100", code = "  ").couponCode)
    }

    @Test fun `不存在或未達門檻的優惠碼拒絕`() {
        assertEquals("優惠碼無效", assertFailsWith<IllegalArgumentException> { price("300", code = "NOPE") }.message)
        assertEquals("未達優惠碼消費門檻 200 元", assertFailsWith<IllegalArgumentException> { price("199", code = "TEST40") }.message)
    }

    @Test fun `預設政策只開放到店自取且沒有優惠碼與免運`() {
        val defaults = CheckoutPolicy()
        assertEquals(listOf(true, false, false), checkoutOptions(defaults).shippingMethods.map { it.available })
        assertNull(checkoutOptions(defaults).freeShippingThreshold)
        assertFailsWith<ShippingUnavailable> { priceCheckout(cart("9999"), ShippingMethod.HOME_DELIVERY, null, defaults) }
        assertFailsWith<IllegalArgumentException> { priceCheckout(cart("9999"), ShippingMethod.STORE_PICKUP, "TEST40", defaults) }
    }

    @Test fun `錯誤設定拒絕啟動`() {
        assertFailsWith<IllegalArgumentException> { CheckoutPolicy(homeDeliveryFee = money("-1")) }
        assertFailsWith<IllegalArgumentException> { CheckoutPolicy(coupons = listOf(Coupon("A", money("0")))) }
        assertFailsWith<IllegalArgumentException> { CheckoutPolicy(coupons = listOf(Coupon("A", money("1")), Coupon("a", money("2")))) }
    }
}
