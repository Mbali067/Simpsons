package com.simpsonsstore.security

import com.simpsonsstore.config.AppProperties
import com.simpsonsstore.domain.Role
import com.simpsonsstore.domain.User
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.io.Decoders
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.Date
import javax.crypto.SecretKey

/** The identity we get back from a verified token. */
data class TokenIdentity(val userId: Long, val role: Role)

@Service
class JwtService(private val props: AppProperties) {

    private val key: SecretKey = run {
        val bytes = Decoders.BASE64.decode(props.jwt.secret)
        require(bytes.size >= 32) { "JWT_SECRET must be base64 of at least 32 bytes (try: openssl rand -base64 48)" }
        Keys.hmacShaKeyFor(bytes)
    }

    fun issue(user: User): String {
        val now = Instant.now()
        return Jwts.builder()
            .subject(user.id.toString())
            .claim("role", user.role.name)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(Duration.ofMinutes(props.jwt.expirationMinutes))))
            .signWith(key)
            .compact()
    }

    /** Returns null for anything invalid: bad signature, expired, malformed, unknown role. */
    fun verify(token: String): TokenIdentity? = try {
        val claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).payload
        TokenIdentity(
            userId = claims.subject.toLong(),
            role = Role.valueOf(claims["role"] as String),
        )
    } catch (_: JwtException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    val expiresInSeconds: Long get() = props.jwt.expirationMinutes * 60
}
