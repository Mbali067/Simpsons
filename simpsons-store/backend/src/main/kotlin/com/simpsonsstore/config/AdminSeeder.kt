package com.simpsonsstore.config

import com.simpsonsstore.domain.Role
import com.simpsonsstore.domain.User
import com.simpsonsstore.repo.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

/**
 * Creates the first ADMIN from ADMIN_EMAIL / ADMIN_PASSWORD, but only when no admin exists yet.
 * There is deliberately no default password anywhere in the code.
 */
@Component
class AdminSeeder(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
    private val props: AppProperties,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun run(args: ApplicationArguments) {
        if (users.existsByRole(Role.ADMIN)) return
        val email = props.adminSeed.email.trim().lowercase()
        val password = props.adminSeed.password
        if (email.isEmpty() || password.length < 12) {
            log.warn("No admin account exists. Set ADMIN_EMAIL and ADMIN_PASSWORD (12+ chars) in backend/.env and restart.")
            return
        }
        users.save(User(email, encoder.encode(password), "Administrator", Role.ADMIN))
        log.info("Created initial admin account for {}. Remove ADMIN_PASSWORD from .env now.", email)
    }
}
