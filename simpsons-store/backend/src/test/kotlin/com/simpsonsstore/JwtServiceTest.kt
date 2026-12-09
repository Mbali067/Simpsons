package com.simpsonsstore

import com.simpsonsstore.config.AppProperties
import com.simpsonsstore.domain.Role
import com.simpsonsstore.domain.User
import com.simpsonsstore.security.JwtService
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class JwtServiceTest {
    private fun service(secretSeed: Char, minutes: Long = 60) = JwtService(
        AppProperties(
            jwt = AppProperties.Jwt(Base64.getEncoder().encodeToString(secretSeed.toString().repeat(48).toByteArray()), minutes),
            adminSeed = AppProperties.AdminSeed(),
            uploads = AppProperties.Uploads("uploads"),
            pricing = AppProperties.Pricing(BigDecimal("25.00")),
            login = AppProperties.Login(5, 15),
        )
    )

    private val user = User("a@b.co", "h", "A", Role.EMPLOYEE, id = 7)

    @Test
    fun `a token round-trips to the same identity`() {
        val svc = service('a')
        val id = assertNotNull(svc.verify(svc.issue(user)))
        assertEquals(7L, id.userId)
        assertEquals(Role.EMPLOYEE, id.role)
    }

    @Test
    fun `a token signed with another key is rejected`() {
        assertNull(service('b').verify(service('a').issue(user)))
    }

    @Test
    fun `an expired token is rejected`() {
        val svc = service('a', minutes = -1)
        assertNull(svc.verify(svc.issue(user)))
    }

    @Test
    fun `garbage is rejected`() {
        assertNull(service('a').verify("not.a.token"))
    }
}
