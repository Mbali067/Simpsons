package com.simpsonsstore.service

import com.simpsonsstore.domain.Role
import com.simpsonsstore.domain.User
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.UserRepository
import com.simpsonsstore.web.ApiException
import org.springframework.data.domain.Sort
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Account management for admins. Controller methods are restricted to the ADMIN role. */
@Service
class UserAdminService(
    private val users: UserRepository,
    private val encoder: PasswordEncoder,
) {
    @Transactional(readOnly = true)
    fun list(): List<UserResponse> = users.findAll(Sort.by("id")).map { it.toResponse() }

    @Transactional
    fun createStaff(req: CreateStaffRequest): UserResponse {
        if (req.role == Role.CUSTOMER) throw ApiException.badRequest("Use the customer sign-up for customer accounts")
        val email = req.email.trim().lowercase()
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("An account with that email already exists")
        return users.save(User(email, encoder.encode(req.password), req.fullName.trim(), req.role!!)).toResponse()
    }

    /** An admin can't change their own role or disable themselves, so the system never ends up with no admin. */
    @Transactional
    fun update(actorId: Long, id: Long, req: UpdateUserRequest): UserResponse {
        val user = users.findById(id).orElseThrow { ApiException.notFound("User not found") }
        if (id == actorId) throw ApiException.badRequest("You can't change your own role or status")
        req.role?.let { user.role = it }
        req.enabled?.let { user.enabled = it }
        return user.toResponse()
    }
}
