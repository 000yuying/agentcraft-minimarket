package tw.agentcraft.minimarket.checkout

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import tw.agentcraft.minimarket.cart.domain.CartLine
import tw.agentcraft.minimarket.orders.CartRequest
import tw.agentcraft.minimarket.orders.OrderService

data class CheckoutRequest(val lines: List<CartLine>, val shippingMethod: ShippingMethod, val couponCode: String? = null)

/** 免註冊結帳試算：不建立訂單、不扣庫存、不收聯絡資料或付款資訊。 */
@RestController
@RequestMapping("/api/checkout")
@EnableConfigurationProperties(CheckoutPolicy::class)
class CheckoutController(private val orders: OrderService, private val policy: CheckoutPolicy) {
    @GetMapping("/options") fun options() = checkoutOptions(policy)

    @PostMapping("/quote")
    fun quote(@RequestBody request: CheckoutRequest) =
        priceCheckout(orders.quote(CartRequest(request.lines)), request.shippingMethod, request.couponCode, policy)

    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(error: IllegalArgumentException) = mapOf("error" to (error.message ?: "輸入無效"))
    @ExceptionHandler(ShippingUnavailable::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun unavailable(error: ShippingUnavailable) = mapOf("error" to error.message)
}
