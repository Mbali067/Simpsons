package com.simpsonsstore.security

import com.simpsonsstore.repo.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/** Who is making the current request. Available in controllers via @AuthenticationPrincipal. */
data class AuthPrincipal(val id: Long, val email: String, val role: com.simpsonsstore.domain.Role)

@Component
class JwtAuthFilter(
    private val jwtService: JwtService,
    private val users: UserRepository,
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val header = request.getHeader("Authorization")
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().authentication == null) {
            val identity = jwtService.verify(header.substring(7).trim())
            if (identity != null) {
                // Re-check the DB so disabled users and role changes take effect immediately,
                // not only when their token expires.
                val user = users.findById(identity.userId).orElse(null)
                if (user != null && user.enabled) {
                    val principal = AuthPrincipal(user.id!!, user.email, user.role)
                    val auth = UsernamePasswordAuthenticationToken(
                        principal, null, listOf(SimpleGrantedAuthority("ROLE_${user.role.name}"))
                    )
                    SecurityContextHolder.getContext().authentication = auth
                }
            }
        }
        chain.doFilter(request, response)
    }
}
