package com.simpsonsstore.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.simpsonsstore.security.JwtAuthFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val jwtAuthFilter: JwtAuthFilter,
    private val objectMapper: ObjectMapper,
) {

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            // Stateless token API for native apps: no cookies, so no CSRF and no CORS needed.
            csrf { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            authorizeHttpRequests {
                // Public
                authorize("/api/auth/**", permitAll)
                authorize("/api/admin/auth/login", permitAll)
                authorize(HttpMethod.GET, "/api/store/categories/**", permitAll)
                authorize(HttpMethod.GET, "/api/store/products/**", permitAll)
                authorize(HttpMethod.GET, "/api/store/design-assets/**", permitAll)
                authorize(HttpMethod.GET, "/uploads/**", permitAll)
                authorize(HttpMethod.GET, "/assets/**", permitAll)   // bundled graphics: src/main/resources/static/assets
                authorize("/v3/api-docs/**", permitAll)   // only served in the "dev" profile
                authorize("/swagger-ui/**", permitAll)
                authorize("/swagger-ui.html", permitAll)
                // Staff app
                authorize("/api/admin/**", hasAnyRole("ADMIN", "EMPLOYEE"))
                // Customer app
                authorize("/api/store/**", hasRole("CUSTOMER"))
                // Anything we forgot to list is closed.
                authorize(anyRequest, denyAll)
            }
            exceptionHandling {
                authenticationEntryPoint = org.springframework.security.web.AuthenticationEntryPoint { _, res, _ ->
                    writeError(res, HttpStatus.UNAUTHORIZED, "Authentication required")
                }
                accessDeniedHandler = org.springframework.security.web.access.AccessDeniedHandler { _, res, _ ->
                    writeError(res, HttpStatus.FORBIDDEN, "You do not have permission to do that")
                }
            }
            headers {
                contentTypeOptions { }      // X-Content-Type-Options: nosniff (important for /uploads)
                frameOptions { deny = true }
            }
            addFilterBefore<UsernamePasswordAuthenticationFilter>(jwtAuthFilter)
        }
        return http.build()
    }

    private fun writeError(res: jakarta.servlet.http.HttpServletResponse, status: HttpStatus, message: String) {
        res.status = status.value()
        res.contentType = MediaType.APPLICATION_JSON_VALUE
        res.writer.write(objectMapper.writeValueAsString(mapOf("message" to message)))
    }
}
