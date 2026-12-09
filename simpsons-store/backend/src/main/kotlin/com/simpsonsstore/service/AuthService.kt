package com.simpsonsstore.service

import com.simpsonsstore.domain.Role
import com.simpsonsstore.domain.User
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.UserRepository
import com.simpsonsstore.security.JwtService
import com.simpsonsstore.security.LoginAttemptService
import com.simpsonsstore.web.ApiException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthService(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    private val jwt: JwtService,
    private val attempts: LoginAttemptService,
) {
    // Hash compared against when the email is unknown, so response time doesn't reveal which emails exist.
    private val dummyHash: String = encoder.encode("not-a-real-password")

    /** Public sign-up. Always creates a CUSTOMER; staff are created by an admin. */
    @Transactional
    fun register(req: RegisterRequest): AuthResponse {
        val email = req.email.trim().lowercase()
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("An account with that email already exists")
        val user = users.save(User(email, encoder.encode(req.password), req.fullName.trim(), Role.CUSTOMER))
        return response(user)
    }

    /** Customer app login: customers only. */
    fun loginCustomer(req: LoginRequest) = login(req, setOf(Role.CUSTOMER))

    /** Admin desktop app login: staff only. */
    fun loginStaff(req: LoginRequest) = login(req, setOf(Role.ADMIN, Role.EMPLOYEE))

    private fun login(req: LoginRequest, allowed: Set<Role>): AuthResponse {
        val email = req.email.trim().lowercase()
        if (attempts.isLocked(email)) throw ApiException.tooMany("Too many failed attempts. Try again later.")

        val user = users.findByEmailIgnoreCase(email)
        val passwordOk = encoder.matches(req.password, user?.passwordHash ?: dummyHash)
        // One generic message for every failure reason, so attackers learn nothing.
        if (user == null || !passwordOk || !user.enabled || user.role !in allowed) {
            attempts.recordFailure(email)
            throw ApiException.unauthorized("Invalid email or password")
        }
        attempts.recordSuccess(email)
        return response(user)
    }

    private fun response(user: User) = AuthResponse(jwt.issue(user), jwt.expiresInSeconds, user.toResponse())
}
