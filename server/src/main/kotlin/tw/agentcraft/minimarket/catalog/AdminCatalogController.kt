package tw.agentcraft.minimarket.catalog

import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.*
import tw.agentcraft.minimarket.orders.ProductMissing

/** 店長商品維護 JSON API；權限與錯誤格式由 AdminCatalogSecurity 處理（401 未登入、403 非店長或缺 CSRF）。 */
@RestController
@RequestMapping("/api/admin/products")
class AdminCatalogController(private val catalog: AdminCatalogService) {
    @GetMapping fun list() = catalog.list()
    @GetMapping("/{id}") fun get(@PathVariable id: Long) = catalog.get(id)
    @PostMapping @ResponseStatus(HttpStatus.CREATED) fun create(@RequestBody input: NewProduct) = catalog.create(input)
    @PutMapping("/{id}") fun update(@PathVariable id: Long, @RequestBody input: ProductChange) = catalog.update(id, input)
    @PutMapping("/{id}/stock") fun stock(@PathVariable id: Long, @RequestBody input: StockChange) = catalog.stock(id, input)
    @PutMapping("/{id}/variants") fun variants(@PathVariable id: Long, @RequestBody input: VariantsChange) = catalog.variants(id, input)

    @ExceptionHandler(IllegalArgumentException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(error: IllegalArgumentException) = mapOf("error" to (error.message ?: "輸入無效"))
    @ExceptionHandler(HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun unreadable() = mapOf("error" to "請求內容格式錯誤或含未知欄位")
    @ExceptionHandler(ProductMissing::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun missing() = mapOf("error" to "商品不存在")
    @ExceptionHandler(CatalogConflict::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict(error: CatalogConflict) = mapOf("error" to error.message)
}
