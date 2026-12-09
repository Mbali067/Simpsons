package com.simpsonsstore.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.math.BigDecimal

@ConfigurationProperties(prefix = "app")
data class AppProperties(
    val jwt: Jwt,
    val adminSeed: AdminSeed,
    val uploads: Uploads,
    val pricing: Pricing,
    val login: Login,
) {
    data class Jwt(val secret: String, val expirationMinutes: Long)
    data class AdminSeed(val email: String = "", val password: String = "")
    data class Uploads(val dir: String)
    data class Pricing(val uploadedImageFee: BigDecimal)
    data class Login(val maxFailedAttempts: Int, val lockoutMinutes: Long)
}
