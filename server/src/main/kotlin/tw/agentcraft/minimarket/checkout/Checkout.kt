package tw.agentcraft.minimarket.checkout

import org.springframework.boot.context.properties.ConfigurationProperties
import tw.agentcraft.minimarket.cart.domain.CartQuote
import tw.agentcraft.minimarket.cart.domain.QuotedLine
import java.math.BigDecimal

enum class ShippingMethod { STORE_PICKUP, CONVENIENCE_STORE, HOME_DELIVERY }

/** 折固定金額的優惠碼；期間、張數與每人次數屬 MINI-S035。 */
data class Coupon(val code: String, val amount: BigDecimal, val minSpend: BigDecimal = BigDecimal.ZERO)

/**
 * 運費、免運門檻與優惠碼都是店家決定，未設定就不提供：
 * 沒有運費的取貨方式不可選、沒有門檻就不免運、沒有優惠碼清單就一律無效。
 * 只有到店自取免運費是各設計稿一致的內容。
 */
@ConfigurationProperties("minimarket.checkout")
data class CheckoutPolicy(
    val storePickupFee: BigDecimal = BigDecimal.ZERO,
    val convenienceStoreFee: BigDecimal? = null,
    val homeDeliveryFee: BigDecimal? = null,
    val freeShippingThreshold: BigDecimal? = null,
    val coupons: List<Coupon> = emptyList()
) {
    init {
        require(listOfNotNull(storePickupFee, convenienceStoreFee, homeDeliveryFee, freeShippingThreshold).all { it.signum() >= 0 }) { "運費與免運門檻不得為負數" }
        require(coupons.all { it.code.isNotBlank() && it.amount.signum() > 0 && it.minSpend.signum() >= 0 }) { "優惠碼設定無效" }
        require(coupons.map { it.code.uppercase() }.toSet().size == coupons.size) { "優惠碼不得重複" }
    }

    fun fee(method: ShippingMethod): BigDecimal? = when (method) {
        ShippingMethod.STORE_PICKUP -> storePickupFee
        ShippingMethod.CONVENIENCE_STORE -> convenienceStoreFee
        ShippingMethod.HOME_DELIVERY -> homeDeliveryFee
    }
}

data class ShippingOption(val method: ShippingMethod, val available: Boolean, val fee: BigDecimal?)
data class CheckoutOptions(val shippingMethods: List<ShippingOption>, val freeShippingThreshold: BigDecimal?)
data class CheckoutQuote(
    val lines: List<QuotedLine>,
    val subtotal: BigDecimal,
    val shippingMethod: ShippingMethod,
    val shippingFee: BigDecimal,
    val freeShippingApplied: Boolean,
    val couponCode: String?,
    val discount: BigDecimal,
    val total: BigDecimal
)

class ShippingUnavailable : RuntimeException("此取貨方式尚未開放")

fun checkoutOptions(policy: CheckoutPolicy) = CheckoutOptions(
    ShippingMethod.entries.map { ShippingOption(it, policy.fee(it) != null, policy.fee(it)) },
    policy.freeShippingThreshold
)

/** 免運門檻看折扣前的商品小計；折扣只折商品、最多折到 0，不折抵運費。 */
fun priceCheckout(cart: CartQuote, method: ShippingMethod, couponCode: String?, policy: CheckoutPolicy): CheckoutQuote {
    val baseFee = policy.fee(method) ?: throw ShippingUnavailable()
    val subtotal = cart.total
    val free = baseFee.signum() > 0 && policy.freeShippingThreshold?.let { subtotal >= it } == true
    val fee = if (free) BigDecimal.ZERO else baseFee
    val coupon = couponCode?.trim()?.takeIf { it.isNotEmpty() }?.let { code ->
        requireNotNull(policy.coupons.find { it.code.equals(code, ignoreCase = true) }) { "優惠碼無效" }
    }
    if (coupon != null) require(subtotal >= coupon.minSpend) { "未達優惠碼消費門檻 ${coupon.minSpend.toPlainString()} 元" }
    val discount = coupon?.amount?.min(subtotal) ?: BigDecimal.ZERO
    return CheckoutQuote(cart.lines, subtotal, method, fee, free, coupon?.code, discount, subtotal - discount + fee)
}
