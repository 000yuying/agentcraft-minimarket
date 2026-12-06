package tw.agentcraft.minimarket.orders

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.web.SecurityFilterChain

@Configuration
class StoreSecurity {
    @Bean
    fun users(): org.springframework.security.core.userdetails.UserDetailsService = org.springframework.security.provisioning.InMemoryUserDetailsManager()

    @Bean
    fun security(http: HttpSecurity): SecurityFilterChain {
        // Guest checkout uses no session or cookies. Order UUID is the guest lookup capability.
        http.csrf { it.ignoringRequestMatchers("/api/cart/quote", "/api/orders") }
        http.authorizeHttpRequests { it.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll().requestMatchers("/", "/index.html", "/store.js", "/actuator/health", "/api/products", "/api/cart/quote", "/api/orders", "/api/orders/*").permitAll().anyRequest().authenticated() }
        return http.build()
    }
}
