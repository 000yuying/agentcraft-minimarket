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
class StoreSecurity {
    @Bean fun security(http: HttpSecurity): SecurityFilterChain {
        val throttle = LoginThrottle()
        http.csrf { it.ignoringRequestMatchers("/api/cart/quote", "/api/orders") }
        http.authorizeHttpRequests {
            it.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/", "/index.html", "/store.js", "/tokens.css", "/store.css", "/admin.css", "/login.js", "/illustrations/**", "/login", "/actuator/health", "/api/products", "/api/cart/quote", "/api/orders", "/api/orders/*").permitAll()
                .requestMatchers("/admin/stock", "/admin/orders/*/status").hasRole("MANAGER").anyRequest().authenticated()
        }
        http.formLogin {
            it.loginPage("/login")
                .successHandler { request, response, _ -> throttle.succeeded(request.remoteAddr); response.sendRedirect("/admin") }
                .failureHandler { request, response, _ -> throttle.failed(request.remoteAddr); response.sendRedirect("/login?error") }
        }
        val apiEntryPoint = Http403ForbiddenEntryPoint()
        val loginEntryPoint = LoginUrlAuthenticationEntryPoint("/login")
        http.exceptionHandling {
            it.authenticationEntryPoint { request, response, exception ->
                val entryPoint = if (request.servletPath.startsWith("/api/")) apiEntryPoint else loginEntryPoint
                entryPoint.commence(request, response, exception)
            }
        }
        http.logout { it.logoutSuccessUrl("/login?logout").invalidateHttpSession(true).deleteCookies("JSESSIONID") }
        http.addFilterBefore(throttle, UsernamePasswordAuthenticationFilter::class.java)
        return http.build()
    }
}
