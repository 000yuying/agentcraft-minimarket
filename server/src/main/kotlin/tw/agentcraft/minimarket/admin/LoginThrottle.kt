package tw.agentcraft.minimarket.admin

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Clock

class LoginThrottle(private val clock: Clock = Clock.systemUTC()) : OncePerRequestFilter() {
    private data class Attempts(var count: Int, val until: Long)
    private val attempts = mutableMapOf<String, Attempts>()
    @Synchronized fun blocked(ip: String): Boolean {
        attempts.entries.removeIf { it.value.until <= clock.millis() }
        return (attempts[ip]?.count ?: 0) >= 5 || (attempts.size >= 10000 && ip !in attempts)
    }
    @Synchronized fun failed(ip: String) {
        blocked(ip)
        if (attempts.size >= 10000 && ip !in attempts) return
        val entry = attempts.getOrPut(ip) { Attempts(0, clock.millis() + 900000) }
        entry.count++
    }
    @Synchronized fun succeeded(ip: String) { attempts.remove(ip) }
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        if (request.method == "POST" && request.servletPath == "/login" && blocked(request.remoteAddr)) {
            response.sendRedirect("/login?error"); return
        }
        chain.doFilter(request, response)
    }
}
