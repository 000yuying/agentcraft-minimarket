package tw.agentcraft.minimarket.orders

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tw.agentcraft.minimarket.catalog.domain.CatalogFilter
import java.math.BigDecimal
import java.util.UUID

@RestController
@RequestMapping("/api")
class OrderController(private val orders: OrderService) {
    @GetMapping("/products")
    fun products(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) category: List<String>?,
        @RequestParam(required = false) minPrice: BigDecimal?,
        @RequestParam(required = false) maxPrice: BigDecimal?,
        @RequestParam(required = false) inStock: Boolean?,
        @RequestParam(required = false) sort: String?
    ) = CatalogFilter.of(q, category, minPrice, maxPrice, inStock ?: false, sort).let {
        if (it == CatalogFilter()) orders.products() else orders.search(it)
    }
    @GetMapping("/categories") fun categories() = orders.categories()
    @GetMapping("/products/{id}") fun product(@PathVariable id: Long) = orders.product(id)
    @PostMapping("/cart/quote") fun quote(@RequestBody request: CartRequest) = orders.quote(request)
    @PostMapping("/orders") @ResponseStatus(HttpStatus.CREATED)
    fun create(@RequestHeader("Idempotency-Key") key: UUID, @RequestBody request: OrderRequest) =
        orders.create(key, CartRequest(request.lines), request.phoneLast3)
    @GetMapping("/orders/{id}") fun get(@PathVariable id: UUID) = orders.get(id)

    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(error: IllegalArgumentException) = mapOf("error" to (error.message ?: "輸入無效"))
    @ExceptionHandler(OrderConflict::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict(error: OrderConflict) = mapOf("error" to error.message)
    @ExceptionHandler(StockShortageConflict::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun shortage(error: StockShortageConflict) = mapOf("error" to error.message, "code" to "INSUFFICIENT_STOCK", "shortages" to error.shortages)
    @ExceptionHandler(OrderMissing::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun missing() = mapOf("error" to "訂單不存在")
    @ExceptionHandler(ProductMissing::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun productMissing() = mapOf("error" to "商品不存在")
}
