package tw.agentcraft.minimarket.demo

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.filter.OncePerRequestFilter

/** 與 CLI 共用資料庫鎖，跨容器使舊 Session 及其 CSRF token 失效。無持久 token 表。 */
class DemoSessions(private val settings: DemoSettings, private val jdbc: JdbcTemplate, private val transaction: TransactionTemplate) : OncePerRequestFilter() {
    fun signedIn(request: HttpServletRequest) {
        if (settings.enabled) request.getSession(true).setAttribute("demo-generation", generation())
    }
    private fun generation() = jdbc.queryForObject("SELECT generation FROM demo_generation WHERE id=1", Long::class.java)
    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        if (!settings.enabled || (request.getSession(false) == null && request.servletPath != "/login")) { chain.doFilter(request, response); return }
        transaction.executeWithoutResult { current ->
            jdbc.queryForList("SELECT pg_advisory_xact_lock_shared(?)", DemoSettings.LOCK)
            val session = request.getSession(false)
            // 尚未標記世代的匿名 Session（例如登入頁的 CSRF）放行；已標記且過期的才失效
            val stamped = session?.getAttribute("demo-generation")
            if (stamped != null && stamped != generation()) {
                session.invalidate()
                response.status = 401
                response.setHeader("Cache-Control", "no-store")
                return@executeWithoutResult
            }
            chain.doFilter(request, response)
            request.getSession(false)?.setAttribute("demo-generation", generation())
            // 服務拒絕操作時交易已標記復原；這裡主動復原，才會保留原本的 4xx，不會在提交時變成 500。
            if (current.isRollbackOnly && response.status >= 400) current.setRollbackOnly()
        }
    }
}
