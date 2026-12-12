package tw.agentcraft.minimarket.demo

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.core.env.Environment
import org.springframework.security.web.util.matcher.IpAddressMatcher
import org.springframework.web.filter.ForwardedHeaderFilter
import org.springframework.web.filter.OncePerRequestFilter
import java.net.InetAddress
import java.util.Collections

/** 先清理不可信標頭，再讓 Spring 統一處理 remoteAddr、scheme 與 secure。 */
class TrustedForwarding(value: String) : OncePerRequestFilter() {
    private val proxies = parse(value)
    private val spring = ForwardedHeaderFilter(false)
    private fun trusted(ip: String) = proxies.any { it.matches(ip) }
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        var client: String? = null
        var proto: String? = null
        if (trusted(request.remoteAddr)) {
            val hops = Collections.list(request.getHeaders("X-Forwarded-For")).flatMap { it.split(',') }.map { it.trim() }
            // 由右往左走，第一個不可信來源就是訪客；左側值一律忽略。
            for (hop in hops.asReversed()) {
                if (!literalIp(hop)) { client = null; break }
                client = InetAddress.getByName(hop).hostAddress
                if (!trusted(hop)) break
            }
            if (client != null) proto = request.getHeader("X-Forwarded-Proto")?.takeIf { it in setOf("http", "https") }
        }
        val headers = mutableMapOf<String, String>()
        client?.let { headers["x-forwarded-for"] = it }
        proto?.let { headers["x-forwarded-proto"] = it }
        val cleaned = object : HttpServletRequestWrapper(request) {
            private fun forwarded(name: String) = name.equals("Forwarded", true) || name.startsWith("X-Forwarded-", true)
            override fun getHeader(name: String): String? = if (forwarded(name)) headers[name.lowercase()] else super.getHeader(name)
            override fun getHeaders(name: String): java.util.Enumeration<String> = if (forwarded(name)) Collections.enumeration(listOfNotNull(getHeader(name))) else super.getHeaders(name)
            override fun getHeaderNames(): java.util.Enumeration<String> = Collections.enumeration(Collections.list(super.getHeaderNames()).filterNot(::forwarded) + headers.keys)
        }
        spring.doFilter(cleaned, response, chain)
    }
    companion object {
        fun literalIp(value: String): Boolean = try {
            value.isNotEmpty() && !value.contains('%') &&
                (if (value.contains(':')) value.matches(Regex("[0-9a-fA-F:]+")) && InetAddress.getByName(value).address.size == 16
                 else value.split('.').let { it.size == 4 && it.all { part -> part.matches(Regex("0|[1-9][0-9]{0,2}")) && part.toInt() <= 255 } })
        } catch (_: Exception) { false }
        fun parse(value: String): List<IpAddressMatcher> {
            if (value.isBlank()) return emptyList()
            return value.split(',').map { entry ->
                val parts = entry.trim().split('/')
                require(parts.size in 1..2 && literalIp(parts[0])) { "TRUSTED_PROXIES 僅接受明確 IP／CIDR，禁止萬用字元" }
                if (parts.size == 2) {
                    val prefix = parts[1].toIntOrNull()
                    require(prefix != null && prefix in 0..(if (parts[0].contains(':')) 128 else 32)) { "TRUSTED_PROXIES CIDR 無效" }
                }
                IpAddressMatcher(entry.trim())
            }
        }
    }
}

@Configuration
class ForwardingConfiguration {
    @Bean
    fun trustedForwarding(env: Environment): FilterRegistrationBean<TrustedForwarding> =
        FilterRegistrationBean(TrustedForwarding(env.getProperty("TRUSTED_PROXIES", ""))).also { it.order = Ordered.HIGHEST_PRECEDENCE }
}
