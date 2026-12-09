package com.simpsonsstore.security

import com.simpsonsstore.config.AppProperties
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Simple in-memory brute-force protection: after N failed logins for an email,
 * further attempts are refused for a cool-down period.
 *
 * In-memory means it resets on restart and isn't shared between multiple server
 * instances. Fine for one server; use Redis or the database if you scale out.
 */
@Service
class LoginAttemptService(private val props: AppProperties) {

    private data class Attempts(val failures: Int, val lockedUntil: Instant?)

    private val attempts = ConcurrentHashMap<String, Attempts>()

    fun isLocked(email: String): Boolean {
        val entry = attempts[key(email)] ?: return false
        val until = entry.lockedUntil ?: return false
        if (Instant.now().isAfter(until)) {
            attempts.remove(key(email))
            return false
        }
        return true
    }

    fun recordFailure(email: String) {
        attempts.compute(key(email)) { _, current ->
            val failures = (current?.failures ?: 0) + 1
            val lockedUntil = if (failures >= props.login.maxFailedAttempts)
                Instant.now().plus(Duration.ofMinutes(props.login.lockoutMinutes)) else null
            Attempts(failures, lockedUntil)
        }
    }

    fun recordSuccess(email: String) {
        attempts.remove(key(email))
    }

    private fun key(email: String) = email.trim().lowercase()
}
