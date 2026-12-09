package com.simpsonsstore.shared.api

import com.simpsonsstore.shared.model.*
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val ApiJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

/** [status] is 0 when the server couldn't be reached at all. */
class ApiException(val status: Int, override val message: String) : Exception(message)

/**
 * One client for both apps. The customer app uses the /api/store and /api/auth calls,
 * the staff app uses the /api/admin calls. Set [token] after login.
 */
class ApiClient(
    private val baseUrl: String,
    private val http: HttpClient = createHttpClient(),
) {
    var token: String? = null
    var onUnauthorized: (() -> Unit)? = null

    val serverUrl: String get() = baseUrl.trimEnd('/')

    // ---------- plumbing ----------

    private suspend fun raw(method: HttpMethod, path: String, bodyJson: String?, query: Map<String, Any?>): HttpResponse =
        http.request(serverUrl + path) {
            this.method = method
            token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
            query.forEach { (k, v) -> if (v != null) parameter(k, v) }
            if (bodyJson != null) {
                contentType(ContentType.Application.Json)
                setBody(bodyJson)
            }
        }

    private suspend fun bodyOf(resp: HttpResponse): String {
        val text = resp.bodyAsText()
        if (resp.status.isSuccess()) return text
        if (resp.status.value == 401) onUnauthorized?.invoke()
        val err = try { ApiJson.decodeFromString<ErrorBody>(text) } catch (e: Exception) { null }
        val details = err?.fieldErrors?.entries?.joinToString("\n") { "${it.key}: ${it.value}" }
        val message = when {
            !details.isNullOrBlank() -> details
            !err?.message.isNullOrBlank() -> err!!.message
            else -> "Request failed (${resp.status.value})"
        }
        throw ApiException(resp.status.value, message)
    }

    private suspend fun <T> guarded(block: suspend () -> T): T = try {
        block()
    } catch (e: ApiException) {
        throw e
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw ApiException(0, "Can't reach the server. Check your connection and try again.")
    }

    private suspend inline fun <reified R> get(path: String, query: Map<String, Any?> = emptyMap()): R =
        ApiJson.decodeFromString<R>(guarded { bodyOf(raw(HttpMethod.Get, path, null, query)) })

    private suspend inline fun <reified B, reified R> send(method: HttpMethod, path: String, body: B): R =
        ApiJson.decodeFromString<R>(guarded { bodyOf(raw(method, path, ApiJson.encodeToString(body), emptyMap())) })

    private suspend inline fun <reified R> sendEmpty(method: HttpMethod, path: String): R =
        ApiJson.decodeFromString<R>(guarded { bodyOf(raw(method, path, null, emptyMap())) })

    private suspend fun delete(path: String) {
        guarded { bodyOf(raw(HttpMethod.Delete, path, null, emptyMap())) }
    }

    private suspend fun upload(path: String, bytes: ByteArray, mime: String): UploadResponse {
        val text = guarded {
            bodyOf(
                http.submitFormWithBinaryData(
                    url = serverUrl + path,
                    formData = formData {
                        append("file", bytes, Headers.build {
                            append(HttpHeaders.ContentType, mime)
                            append(HttpHeaders.ContentDisposition, "filename=\"upload\"")
                        })
                    },
                ) {
                    token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                }
            )
        }
        return ApiJson.decodeFromString(text)
    }

    // ---------- auth ----------

    suspend fun register(email: String, password: String, fullName: String): AuthResponse =
        send(HttpMethod.Post, "/api/auth/register", RegisterRequest(email, password, fullName))

    suspend fun login(email: String, password: String): AuthResponse =
        send(HttpMethod.Post, "/api/auth/login", LoginRequest(email, password))

    suspend fun staffLogin(email: String, password: String): AuthResponse =
        send(HttpMethod.Post, "/api/admin/auth/login", LoginRequest(email, password))

    suspend fun me(): UserResponse = get("/api/store/me")
    suspend fun staffMe(): UserResponse = get("/api/admin/me")

    // ---------- customer: catalogue ----------

    suspend fun categories(): List<CategoryResponse> = get("/api/store/categories")

    suspend fun products(categoryId: Long?, q: String, page: Int = 0, size: Int = 20): PageResponse<ProductSummary> =
        get("/api/store/products", mapOf("categoryId" to categoryId, "q" to q.ifBlank { null }, "page" to page, "size" to size))

    suspend fun product(id: Long): ProductDetail = get("/api/store/products/$id")

    suspend fun designAssets(type: String? = null): List<DesignAssetResponse> =
        get("/api/store/design-assets", mapOf("type" to type))

    // ---------- customer: designer ----------

    suspend fun designs(): List<DesignResponse> = get("/api/store/designs")
    suspend fun design(id: Long): DesignResponse = get("/api/store/designs/$id")
    suspend fun createDesign(req: DesignRequest): DesignResponse = send(HttpMethod.Post, "/api/store/designs", req)
    suspend fun updateDesign(id: Long, req: DesignRequest): DesignResponse = send(HttpMethod.Put, "/api/store/designs/$id", req)
    suspend fun deleteDesign(id: Long) = delete("/api/store/designs/$id")
    suspend fun quoteDesign(req: DesignRequest): QuoteResponse = send(HttpMethod.Post, "/api/store/designs/quote", req)
    suspend fun uploadImage(bytes: ByteArray, mime: String): UploadResponse = upload("/api/store/uploads/images", bytes, mime)

    // ---------- customer: orders ----------

    suspend fun createOrder(req: CreateOrderRequest): OrderResponse = send(HttpMethod.Post, "/api/store/orders", req)
    suspend fun orders(): List<OrderResponse> = get("/api/store/orders")
    suspend fun order(id: Long): OrderResponse = get("/api/store/orders/$id")
    suspend fun cancelOrder(id: Long): OrderResponse = sendEmpty(HttpMethod.Post, "/api/store/orders/$id/cancel")

    // ---------- staff: catalogue ----------

    suspend fun adminCategories(): List<CategoryResponse> = get("/api/admin/categories")
    suspend fun createCategory(req: CategoryRequest): CategoryResponse = send(HttpMethod.Post, "/api/admin/categories", req)
    suspend fun updateCategory(id: Long, req: CategoryRequest): CategoryResponse = send(HttpMethod.Put, "/api/admin/categories/$id", req)
    suspend fun deleteCategory(id: Long) = delete("/api/admin/categories/$id")

    suspend fun adminProducts(page: Int = 0, size: Int = 100): PageResponse<ProductSummary> =
        get("/api/admin/products", mapOf("page" to page, "size" to size))

    suspend fun adminProduct(id: Long): ProductDetail = get("/api/admin/products/$id")
    suspend fun createProduct(req: ProductRequest): ProductDetail = send(HttpMethod.Post, "/api/admin/products", req)
    suspend fun updateProduct(id: Long, req: ProductRequest): ProductDetail = send(HttpMethod.Put, "/api/admin/products/$id", req)

    suspend fun addVariant(productId: Long, req: VariantRequest): ProductDetail =
        send(HttpMethod.Post, "/api/admin/products/$productId/variants", req)

    suspend fun updateVariant(productId: Long, variantId: Long, req: VariantRequest): ProductDetail =
        send(HttpMethod.Put, "/api/admin/products/$productId/variants/$variantId", req)

    suspend fun setStock(productId: Long, variantId: Long, qty: Int): ProductDetail =
        send(HttpMethod.Patch, "/api/admin/products/$productId/variants/$variantId/stock", StockRequest(qty))

    suspend fun addPrintArea(productId: Long, req: PrintAreaRequest): ProductDetail =
        send(HttpMethod.Post, "/api/admin/products/$productId/print-areas", req)

    suspend fun updatePrintArea(productId: Long, areaId: Long, req: PrintAreaRequest): ProductDetail =
        send(HttpMethod.Put, "/api/admin/products/$productId/print-areas/$areaId", req)

    suspend fun deletePrintArea(productId: Long, areaId: Long): ProductDetail =
        ApiJson.decodeFromString(guarded { bodyOf(raw(HttpMethod.Delete, "/api/admin/products/$productId/print-areas/$areaId", null, emptyMap())) })

    suspend fun adminAssets(): List<DesignAssetResponse> = get("/api/admin/design-assets")
    suspend fun createAsset(req: DesignAssetRequest): DesignAssetResponse = send(HttpMethod.Post, "/api/admin/design-assets", req)
    suspend fun updateAsset(id: Long, req: DesignAssetRequest): DesignAssetResponse = send(HttpMethod.Put, "/api/admin/design-assets/$id", req)
    suspend fun staffUploadImage(bytes: ByteArray, mime: String): UploadResponse = upload("/api/admin/uploads/images", bytes, mime)

    // ---------- staff: orders and users ----------

    suspend fun adminOrders(status: String?, page: Int = 0, size: Int = 50): PageResponse<OrderResponse> =
        get("/api/admin/orders", mapOf("status" to status, "page" to page, "size" to size))

    suspend fun adminOrder(id: Long): OrderResponse = get("/api/admin/orders/$id")

    suspend fun setOrderStatus(id: Long, status: String): OrderResponse =
        send(HttpMethod.Patch, "/api/admin/orders/$id/status", StatusRequest(status))

    suspend fun users(): List<UserResponse> = get("/api/admin/users")
    suspend fun createStaff(req: CreateStaffRequest): UserResponse = send(HttpMethod.Post, "/api/admin/users", req)
    suspend fun updateUser(id: Long, req: UpdateUserRequest): UserResponse = send(HttpMethod.Patch, "/api/admin/users/$id", req)
}
