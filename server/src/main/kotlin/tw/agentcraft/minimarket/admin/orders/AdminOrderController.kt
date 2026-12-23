package tw.agentcraft.minimarket.admin.orders

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.server.ResponseStatusException
import tw.agentcraft.minimarket.orders.OrderMissing
import java.util.UUID

/**
 * 後台訂單 JSON API，只限店長（MANAGER）。未登入由 StoreSecurity 回 401；
 * 店員（STAFF）已登入但無權限回 403。寫入須帶 Session 的 CSRF token。
 */
@RestController
@RequestMapping("/api/admin/orders")
class AdminOrderController(private val service: AdminOrderService) {
    private fun requireManager(request: HttpServletRequest) {
        if (!request.isUserInRole("MANAGER")) throw ResponseStatusException(HttpStatus.FORBIDDEN, "只有店長可以管理訂單")
    }

    @GetMapping
    fun list(
        request: HttpServletRequest,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "1") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(defaultValue = "oldest") sort: String,
    ): AdminOrderPage {
        requireManager(request)
        return service.list(status, q, page, size, sort)
    }

    @GetMapping("/{id}")
    fun detail(request: HttpServletRequest, @PathVariable id: UUID): AdminOrderDetail {
        requireManager(request)
        return service.detail(id)
    }

    @PostMapping("/{id}/status")
    fun advance(request: HttpServletRequest, @PathVariable id: UUID, @RequestBody body: StatusChange): AdminOrderDetail {
        requireManager(request)
        return service.advance(id, body.status)
    }

    @ExceptionHandler(ResponseStatusException::class)
    fun status(error: ResponseStatusException) =
        org.springframework.http.ResponseEntity.status(error.statusCode).body(mapOf("error" to (error.reason ?: "無法處理這個請求")))
    @ExceptionHandler(IllegalArgumentException::class, MethodArgumentTypeMismatchException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(error: Exception) = mapOf("error" to ((error as? IllegalArgumentException)?.message ?: "輸入格式不正確"))
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun unreadable() = mapOf("error" to "請求內容必須是 JSON，例如 {\"status\":\"PREPARING\"}")
    @ExceptionHandler(OrderMissing::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun missing() = mapOf("error" to "訂單不存在")
    @ExceptionHandler(StatusConflict::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict(error: StatusConflict) = mapOf("error" to error.message, "currentStatus" to error.current)
}
