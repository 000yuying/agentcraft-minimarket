package tw.agentcraft.minimarket.catalog

import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.core.annotation.Order
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.csrf.CsrfException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tw.agentcraft.minimarket.demo.DemoSessions
import tw.agentcraft.minimarket.demo.DemoSettings
import tw.agentcraft.minimarket.demo.WriteThrottle

/**
 * /api/admin 底下所有路徑專用的安全設定，排在 StoreSecurity 之前。
 * 沿用同一個登入 Session 與 CSRF token；與網頁後台不同的是：未登入回 401 JSON（不導向登入頁），
 * 已登入但不是店長或缺 CSRF 回 403 JSON。示範重置失效與寫入限流沿用同一組過濾器。
 * 獨立成檔是為了不與其他尚未合併、同樣修改 StoreSecurity 的 PR 衝突；合併後可再評估是否併回。
 */
@Configuration
@Profile("!account-cli")
class AdminCatalogSecurity(
    private val settings: DemoSettings,
    private val jdbc: JdbcTemplate,
    private val transactionManager: PlatformTransactionManager,
    @Value("\${minimarket.throttle.orders-per-minute:10}") private val ordersPerMinute: Int,
    @Value("\${minimarket.throttle.writes-per-minute:60}") private val writesPerMinute: Int
) {
    private fun json(response: HttpServletResponse, status: Int, message: String) {
        response.status = status
        response.setHeader("Cache-Control", "no-store")
        response.contentType = "application/json;charset=UTF-8"
        response.writer.write("{\"error\":\"$message\"}")
    }

    @Bean @Order(1)
    fun adminApiFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/api/admin/**")
        http.authorizeHttpRequests { it.anyRequest().hasRole("MANAGER") }
        http.requestCache { it.disable() }
        http.exceptionHandling {
            it.authenticationEntryPoint { _, response, _ -> json(response, 401, "請先登入店家後台") }
            // 這條安全鏈同時涵蓋商品與訂單後台 API，訊息須依原因與功能區分。
            it.accessDeniedHandler { request, response, error -> json(response, 403, when {
                error is CsrfException -> "頁面已過期，請重新整理後再試"
                request.requestURI.removePrefix(request.contextPath).startsWith("/api/admin/orders") -> "只有店長可以管理訂單"
                else -> "只有店長可以維護商品"
            }) }
        }
        http.addFilterBefore(WriteThrottle(ordersPerMinute, writesPerMinute), UsernamePasswordAuthenticationFilter::class.java)
        http.addFilterBefore(DemoSessions(settings, jdbc, TransactionTemplate(transactionManager)), UsernamePasswordAuthenticationFilter::class.java)
        return http.build()
    }
}
