package tw.agentcraft.minimarket.demo

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Clock

/** 單一 app 的固定視窗限流，限制記憶體筆數；擴充副本前須改共用計數。 */
class WriteThrottle(
    private val orderLimit: Int = 10,
    private val writeLimit: Int = 60,
    private val clock: Clock = Clock.systemUTC()
) : OncePerRequestFilter() {
    private data class Counter(val until: Long, var count: Int = 0)
    private val counters = mutableMapOf<String, Counter>()
    @Synchronized fun allow(ip: String, guest: Boolean): Boolean {
        val now = clock.millis()
        counters.entries.removeIf { it.value.until <= now }
        val key = "${if (guest) "order" else "write"}:$ip"
        if (counters.size >= 10000 && key !in counters) return false
        val counter = counters.getOrPut(key) { Counter(now + 60000) }
        return ++counter.count <= if (guest) orderLimit else writeLimit
    }
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val guest = request.method == "POST" && request.servletPath == "/api/orders"
        val write = request.method in setOf("POST", "PUT", "PATCH", "DELETE") &&
            request.servletPath !in setOf("/api/orders", "/api/cart/quote", "/login")
        if ((guest || write) && !allow(request.remoteAddr, guest)) {
            response.status = 429
            response.setHeader("Retry-After", "60")
            response.contentType = "application/json;charset=UTF-8"
            response.writer.write("{\"error\":\"請求過於頻繁，請稍後再試\"}")
            return
        }
        chain.doFilter(request, response)
    }
}
