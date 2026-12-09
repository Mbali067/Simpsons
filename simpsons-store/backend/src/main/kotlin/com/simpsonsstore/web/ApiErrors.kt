package com.simpsonsstore.web

import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException

class ApiException(val status: HttpStatus, override val message: String) : RuntimeException(message) {
    companion object {
        fun badRequest(msg: String) = ApiException(HttpStatus.BAD_REQUEST, msg)
        fun notFound(msg: String) = ApiException(HttpStatus.NOT_FOUND, msg)
        fun conflict(msg: String) = ApiException(HttpStatus.CONFLICT, msg)
        fun forbidden(msg: String) = ApiException(HttpStatus.FORBIDDEN, msg)
        fun unauthorized(msg: String) = ApiException(HttpStatus.UNAUTHORIZED, msg)
        fun tooMany(msg: String) = ApiException(HttpStatus.TOO_MANY_REQUESTS, msg)
    }
}

data class ErrorResponse(val message: String, val fieldErrors: Map<String, String>? = null)

@RestControllerAdvice
class ApiExceptionHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApi(e: ApiException) = ResponseEntity.status(e.status).body(ErrorResponse(e.message))

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(e: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> {
        val fields = e.bindingResult.fieldErrors.associate { it.field to (it.defaultMessage ?: "Invalid value") }
        return ResponseEntity.badRequest().body(ErrorResponse("Validation failed", fields))
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(e: HttpMessageNotReadableException) =
        ResponseEntity.badRequest().body(ErrorResponse("Malformed request body"))

    // Spring's own request errors. Without these they would fall through to the 500 handler below.
    @ExceptionHandler(
        org.springframework.web.bind.MissingServletRequestParameterException::class,
        org.springframework.web.multipart.support.MissingServletRequestPartException::class,
        org.springframework.web.method.annotation.MethodArgumentTypeMismatchException::class,
    )
    fun handleBadRequest(e: Exception) = ResponseEntity.badRequest().body(ErrorResponse("Invalid request"))

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException::class)
    fun handleNoResource(e: Exception) = ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse("Not found"))

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException::class)
    fun handleMethod(e: Exception) = ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(ErrorResponse("Method not allowed"))

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException::class)
    fun handleMediaType(e: Exception) = ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(ErrorResponse("Unsupported content type"))

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handleTooLarge(e: MaxUploadSizeExceededException) =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(ErrorResponse("File is too large (max 5 MB)"))

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleIntegrity(e: DataIntegrityViolationException): ResponseEntity<ErrorResponse> {
        log.warn("Data integrity violation", e)
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ErrorResponse("That change conflicts with existing data (duplicate value or item still in use)"))
    }

    // Thrown by @PreAuthorize (e.g. an EMPLOYEE calling an ADMIN-only endpoint).
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException::class)
    fun handleDenied(e: org.springframework.security.access.AccessDeniedException) =
        ResponseEntity.status(HttpStatus.FORBIDDEN).body(ErrorResponse("You do not have permission to do that"))

    @ExceptionHandler(Exception::class)
    fun handleOther(e: Exception): ResponseEntity<ErrorResponse> {
        log.error("Unhandled error", e)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ErrorResponse("Something went wrong"))
    }
}
