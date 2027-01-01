package tw.agentcraft.minimarket.orders

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import tw.agentcraft.minimarket.admin.LoginThrottle

@Configuration
class PasswordConfiguration {
    @Bean fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)
}

@Configuration
@Profile("!account-cli")
class StoreSecurity(
    private val settings: tw.agentcraft.minimarket.demo.DemoSettings,
    private val jdbc: org.springframework.jdbc.core.JdbcTemplate,
    private val transactionManager: org.springframework.transaction.PlatformTransactionManager,
    @org.springframework.beans.factory.annotation.Value("\${minimarket.throttle.orders-per-minute:10}") private val ordersPerMinute: Int,
    @org.springframework.beans.factory.annotation.Value("\${minimarket.throttle.writes-per-minute:60}") private val writesPerMinute: Int
) {
    @Bean fun security(http: HttpSecurity): SecurityFilterChain {
        val throttle = LoginThrottle()
        val sessions = tw.agentcraft.minimarket.demo.DemoSessions(settings, jdbc, org.springframework.transaction.support.TransactionTemplate(transactionManager))
        http.csrf { it.ignoringRequestMatchers("/api/cart/quote", "/api/orders", "/api/checkout/quote", "/api/orders/lookup") }
        http.authorizeHttpRequests {
            it.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/products/*").permitAll()
            it.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/", "/index.html", "/store.js", "/catalog-filter.js", "/cart-drawer.js", "/cart-drawer.css", "/states.js", "/states.css", "/admin-states.js", "/theme.js", "/favicon.svg", "/brand/**", "/fonts/**", "/icons/**", "/tokens.css", "/store.css", "/admin.css", "/login.js", "/demo.js", "/demo.css", "/api/demo", "/products/**", "/login", "/actuator/health", "/api/products", "/api/cart/quote", "/api/orders", "/api/orders/*", "/api/categories", "/api/checkout/options", "/api/checkout/quote").permitAll()
                .requestMatchers("/admin/stock", "/admin/orders/*/status").hasRole("MANAGER").anyRequest().authenticated()
        }
        http.formLogin {
            it.loginPage("/login")
                .successHandler { request, response, _ -> sessions.signedIn(request); throttle.succeeded(request.remoteAddr); response.sendRedirect("/admin") }
                .failureHandler { request, response, _ -> throttle.failed(request.remoteAddr); response.sendRedirect("/login?error") }
        }
        val apiEntryPoint = Http403ForbiddenEntryPoint()
        val loginEntryPoint = LoginUrlAuthenticationEntryPoint("/login")
        http.exceptionHandling {
            it.authenticationEntryPoint { request, response, exception ->
                val path = request.servletPath
                when {
                    // MINI-S031：後台 JSON API 未登入回 401，與已登入但權限不足的 403 區分。
                    request.requestURI.removePrefix(request.contextPath).startsWith("/api/admin/") -> response.sendError(401)
                    path.startsWith("/api/") -> apiEntryPoint.commence(request, response, exception)
                    path == "/admin" || path.startsWith("/admin/") -> loginEntryPoint.commence(request, response, exception)
                    else -> response.sendError(404)
                }
            }
        }
        http.logout { it.logoutSuccessUrl("/login?logout").invalidateHttpSession(true).deleteCookies("JSESSIONID") }
        http.addFilterBefore(tw.agentcraft.minimarket.demo.WriteThrottle(ordersPerMinute, writesPerMinute), UsernamePasswordAuthenticationFilter::class.java)
        http.addFilterBefore(sessions, UsernamePasswordAuthenticationFilter::class.java)
        http.addFilterBefore(throttle, UsernamePasswordAuthenticationFilter::class.java)
        return http.build()
    }
}
