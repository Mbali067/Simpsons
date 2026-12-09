package com.simpsonsstore.web

import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.UserRepository
import com.simpsonsstore.security.AuthPrincipal
import com.simpsonsstore.service.AuthService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*

@RestController
class AuthController(
    private val auth: AuthService,
    private val users: UserRepository,
) {
    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody req: RegisterRequest) = auth.register(req)

    @PostMapping("/api/auth/login")
    fun login(@Valid @RequestBody req: LoginRequest) = auth.loginCustomer(req)

    @PostMapping("/api/admin/auth/login")
    fun staffLogin(@Valid @RequestBody req: LoginRequest) = auth.loginStaff(req)

    /** Current user. Needs a token, so it sits under each app's protected prefix. */
    @GetMapping("/api/store/me")
    fun storeMe(@AuthenticationPrincipal p: AuthPrincipal) = users.findById(p.id).orElseThrow().toResponse()

    @GetMapping("/api/admin/me")
    fun adminMe(@AuthenticationPrincipal p: AuthPrincipal) = users.findById(p.id).orElseThrow().toResponse()
}
