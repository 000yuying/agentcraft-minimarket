package tw.agentcraft.minimarket.orders

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.CacheControl
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.*
import tw.agentcraft.minimarket.cart.domain.QuotedLine
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant

/** 查單請求；刻意不實作 toString，避免手機末三碼進入日誌。 */
class OrderLookupRequest(val orderNumber: String = "", val phoneLast3: String = "")
data class OrderStep(val code: String, val reached: Boolean, val current: Boolean, val at: Instant?)
data class OrderLookupResult(
    val orderNumber: String, val status: String, val createdAt: Instant,
    val lines: List<QuotedLine>, val total: BigDecimal, val steps: List<OrderStep>
)
/** 查無、末三碼不符一律同一種結果，避免被用來確認訂單是否存在。 */
class LookupFailed : RuntimeException("查無符合的訂單")
class LookupBlocked(val retryAfterSeconds: Long) : RuntimeException("查詢次數過多，請稍後再試")

/**
 * 查單限流（單一 app 記憶體計數；擴充副本前須改共用計數）。
 * 兩道：同 IP 每個視窗失敗次數、同一訂單編號每個視窗失敗次數（編號不存在也照算，行為一致）。
 * 後者讓攻擊者換 IP 也只能對一個編號試有限次末三碼（共 1000 種）。
 */
class LookupThrottle(
    private val ipFailures: Int, private val orderFailures: Int, private val windowMillis: Long,
    private val clock: Clock = Clock.systemUTC()
) {
    private class Counter(val until: Long, var count: Int = 0)
    private val ips = mutableMapOf<String, Counter>()
    private val orders = mutableMapOf<String, Counter>()
    private fun purge(map: MutableMap<String, Counter>) { val now = clock.millis(); map.entries.removeIf { it.value.until <= now } }
    private fun wait(counter: Counter?, limit: Int): Long? =
        if (counter != null && counter.count >= limit) maxOf(1, (counter.until - clock.millis() + 999) / 1000) else null
    /** 回傳需等待秒數；null 表示可以查。 */
    @Synchronized fun blockedFor(ip: String, order: String): Long? {
        purge(ips); purge(orders)
        return listOfNotNull(wait(ips[ip], ipFailures), wait(orders[order], orderFailures)).maxOrNull()
    }
    @Synchronized fun failed(ip: String, order: String) {
        purge(ips); purge(orders)
        // 記憶體上限：滿了就拒絕新鍵，寧可擋人也不被灌爆。
        if (ips.size < 10000 || ip in ips) ips.getOrPut(ip) { Counter(clock.millis() + windowMillis) }.count++
        if (orders.size < 10000 || order in orders) orders.getOrPut(order) { Counter(clock.millis() + windowMillis) }.count++
    }
    @Synchronized fun succeeded(order: String) { orders.remove(order) }
    @Synchronized fun overloaded(ip: String, order: String): Boolean {
        purge(ips); purge(orders)
        return (ips.size >= 10000 && ip !in ips) || (orders.size >= 10000 && order !in orders)
    }
}

@Service
class OrderLookupService(private val jdbc: JdbcTemplate, private val throttle: LookupThrottle) {
    private val progress = listOf("NEW", "PREPARING", "COMPLETED")
    private val numberPattern = Regex("MM-[0-9]{8}-[0-9]{3,}")
    private val phonePattern = Regex("[0-9]{3}")

    fun lookup(ip: String, request: OrderLookupRequest): OrderLookupResult {
        val number = request.orderNumber.trim().uppercase()
        val phone = request.phoneLast3.trim()
        require(number.length <= 20 && numberPattern.matches(number)) { "訂單編號格式不正確" }
        require(phonePattern.matches(phone)) { "手機末三碼須為三位數字" }
        throttle.blockedFor(ip, number)?.let { throw LookupBlocked(it) }
        if (throttle.overloaded(ip, number)) throw LookupBlocked(60)
        val row = jdbc.queryForList("SELECT id,total,status,created_at,phone_last3 FROM guest_orders WHERE order_no=?", number).firstOrNull()
        // 無論訂單是否存在、是否登記電話都比對固定長度雜湊，縮小回應時間差。
        val expected = (row?.get("phone_last3") as String?)?.trim().orEmpty().ifEmpty { "---" }
        val matched = MessageDigest.isEqual(digest(expected), digest(phone)) && row != null
        if (!matched) { throttle.failed(ip, number); throw LookupFailed() }
        throttle.succeeded(number)
        val id = row!!["id"] as java.util.UUID
        val lines = jdbc.query("SELECT product_id,name,unit_price,quantity,subtotal FROM guest_order_lines WHERE order_id=? ORDER BY product_id", { rs, _ ->
            QuotedLine(rs.getLong("product_id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("quantity"), rs.getBigDecimal("subtotal"))
        }, id)
        val reachedAt = mutableMapOf<String, Instant>()
        jdbc.query("SELECT status,occurred_at FROM order_status_events WHERE order_id=? ORDER BY occurred_at,id", { rs ->
            reachedAt.putIfAbsent(rs.getString("status"), rs.getTimestamp("occurred_at").toInstant())
        }, id)
        val status = row["status"] as String
        val current = progress.indexOf(status)
        val steps = progress.mapIndexed { index, code -> OrderStep(code, index <= current, index == current, if (index <= current) reachedAt[code] else null) }
        return OrderLookupResult(number, status, (row["created_at"] as java.sql.Timestamp).toInstant(), lines, row["total"] as BigDecimal, steps)
    }
    private fun digest(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
}

@org.springframework.context.annotation.Configuration
class LookupThrottleConfiguration {
    @org.springframework.context.annotation.Bean
    fun lookupThrottle(
        @org.springframework.beans.factory.annotation.Value("\${minimarket.throttle.lookup-ip-failures:10}") ipFailures: Int,
        @org.springframework.beans.factory.annotation.Value("\${minimarket.throttle.lookup-order-failures:5}") orderFailures: Int,
        @org.springframework.beans.factory.annotation.Value("\${minimarket.throttle.lookup-window-seconds:900}") windowSeconds: Long
    ) = LookupThrottle(ipFailures, orderFailures, windowSeconds * 1000)
}

@RestController
@RequestMapping("/api/orders")
class OrderLookupController(private val lookups: OrderLookupService) {
    /** 用 POST 讓訂單編號與手機末三碼不出現在網址、存取日誌或瀏覽紀錄。 */
    @PostMapping("/lookup")
    fun lookup(@RequestBody request: OrderLookupRequest, http: HttpServletRequest): ResponseEntity<OrderLookupResult> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(lookups.lookup(http.remoteAddr, request))

    @ExceptionHandler(IllegalArgumentException::class)
    fun invalid(error: IllegalArgumentException) = ResponseEntity.status(HttpStatus.BAD_REQUEST).cacheControl(CacheControl.noStore()).body(mapOf("error" to (error.message ?: "輸入無效")))
    @ExceptionHandler(LookupFailed::class)
    fun notFound(error: LookupFailed) = ResponseEntity.status(HttpStatus.NOT_FOUND).cacheControl(CacheControl.noStore()).body(mapOf("error" to error.message))
    @ExceptionHandler(LookupBlocked::class)
    fun blocked(error: LookupBlocked) = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).cacheControl(CacheControl.noStore())
        .header(HttpHeaders.RETRY_AFTER, error.retryAfterSeconds.toString()).body(mapOf("error" to error.message))
}
