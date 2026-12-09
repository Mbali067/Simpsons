package com.simpsonsstore.dto

import com.simpsonsstore.domain.*
import jakarta.validation.Valid
import jakarta.validation.constraints.*
import java.math.BigDecimal
import java.time.Instant

private const val HEX_COLOR = "^#[0-9A-Fa-f]{6}$"

// ---------- Auth ----------

data class RegisterRequest(
    @field:Email @field:NotBlank @field:Size(max = 255) val email: String,
    @field:NotBlank @field:Size(min = 8, max = 72, message = "Password must be 8-72 characters") val password: String,
    @field:NotBlank @field:Size(max = 150) val fullName: String,
)

data class LoginRequest(
    @field:NotBlank val email: String,
    @field:NotBlank val password: String,
)

data class AuthResponse(
    val token: String,
    val expiresInSeconds: Long,
    val user: UserResponse,
)

data class UserResponse(
    val id: Long,
    val email: String,
    val fullName: String,
    val role: Role,
    val enabled: Boolean,
    val createdAt: Instant,
)

fun User.toResponse() = UserResponse(id!!, email, fullName, role, enabled, createdAt)

// ---------- Catalogue (customer side) ----------

data class CategoryResponse(val id: Long, val name: String, val slug: String)

data class ProductSummary(
    val id: Long,
    val name: String,
    val categoryId: Long,
    val categoryName: String,
    val basePrice: BigDecimal,
    val imageUrl: String?,
    val customizable: Boolean,
)

data class VariantResponse(
    val id: Long,
    val sku: String,
    val sizeLabel: String,
    val colorName: String,
    val colorHex: String,
    val price: BigDecimal,
    val inStock: Boolean,
    val stockQty: Int?,       // only filled in for staff
    val active: Boolean = true,
)

data class PrintAreaResponse(
    val id: Long,
    val name: String,
    val xPct: Double,
    val yPct: Double,
    val widthPct: Double,
    val heightPct: Double,
    val extraPrice: BigDecimal,
)

data class ProductDetail(
    val id: Long,
    val name: String,
    val description: String?,
    val categoryId: Long,
    val categoryName: String,
    val basePrice: BigDecimal,
    val imageUrl: String?,
    val customizable: Boolean,
    val active: Boolean,
    val variants: List<VariantResponse>,
    val printAreas: List<PrintAreaResponse>,
)

data class DesignAssetResponse(val id: Long, val name: String, val type: AssetType, val url: String?, val price: BigDecimal, val active: Boolean)

fun Category.toResponse() = CategoryResponse(id!!, name, slug)

fun Product.toSummary() = ProductSummary(id!!, name, category.id!!, category.name, basePrice, imageUrl, customizable)

fun ProductVariant.toResponse(staff: Boolean) = VariantResponse(
    id!!, sku, sizeLabel, colorName, colorHex, product.basePrice + priceAdjustment,
    inStock = active && stockQty > 0, stockQty = if (staff) stockQty else null, active = active,
)

fun PrintArea.toResponse() = PrintAreaResponse(id!!, name, xPct, yPct, widthPct, heightPct, extraPrice)

fun DesignAsset.toResponse() = DesignAssetResponse(id!!, name, type, url, price, active)

fun Product.toDetail(staff: Boolean) = ProductDetail(
    id!!, name, description, category.id!!, category.name, basePrice, imageUrl, customizable, active,
    variants = variants.filter { staff || it.active }.map { it.toResponse(staff) },
    printAreas = printAreas.map { it.toResponse() },
)

// ---------- Catalogue (admin requests) ----------

data class CategoryRequest(
    @field:NotBlank @field:Size(max = 100) val name: String,
    @field:NotBlank @field:Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$", message = "Lowercase letters, digits and dashes only") @field:Size(max = 100) val slug: String,
)

data class ProductRequest(
    @field:NotNull val categoryId: Long?,
    @field:NotBlank @field:Size(max = 200) val name: String,
    @field:Size(max = 2000) val description: String? = null,
    @field:NotNull @field:DecimalMin("0.00") @field:Digits(integer = 8, fraction = 2) val basePrice: BigDecimal?,
    @field:Size(max = 500) val imageUrl: String? = null,
    val customizable: Boolean = false,
    val active: Boolean = true,
)

data class VariantRequest(
    @field:NotBlank @field:Size(max = 60) val sku: String,
    @field:NotBlank @field:Size(max = 20) val sizeLabel: String,
    @field:NotBlank @field:Size(max = 50) val colorName: String,
    @field:NotBlank @field:Pattern(regexp = HEX_COLOR, message = "Use a hex colour like #FED90F") val colorHex: String,
    @field:Min(0) @field:Max(1_000_000) val stockQty: Int = 0,
    @field:Digits(integer = 8, fraction = 2) val priceAdjustment: BigDecimal = BigDecimal.ZERO,
    val active: Boolean = true,
)

data class StockRequest(@field:Min(0) @field:Max(1_000_000) val stockQty: Int)

data class PrintAreaRequest(
    @field:NotBlank @field:Size(max = 50) val name: String,
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val xPct: Double,
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val yPct: Double,
    @field:DecimalMin("0.01") @field:DecimalMax("1.0") val widthPct: Double,
    @field:DecimalMin("0.01") @field:DecimalMax("1.0") val heightPct: Double,
    @field:DecimalMin("0.00") @field:Digits(integer = 8, fraction = 2) val extraPrice: BigDecimal = BigDecimal.ZERO,
)

data class DesignAssetRequest(
    @field:NotBlank @field:Size(max = 100) val name: String,
    @field:NotNull val type: AssetType?,
    @field:Size(max = 500) val url: String? = null,
    @field:DecimalMin("0.00") @field:Digits(integer = 8, fraction = 2) val price: BigDecimal = BigDecimal.ZERO,
    val active: Boolean = true,
)

// ---------- Designs (visual designer) ----------

data class LayerRequest(
    @field:NotNull val printAreaId: Long?,
    @field:NotNull val layerType: LayerType?,
    val assetId: Long? = null,                      // GRAPHIC layers
    @field:Size(max = 100) val textContent: String? = null,   // TEXT layers
    @field:Size(max = 100) val fontName: String? = null,      // TEXT layers
    @field:Pattern(regexp = HEX_COLOR, message = "Use a hex colour like #FED90F") val colorHex: String? = null,
    @field:Size(max = 500) val imageUrl: String? = null,      // IMAGE layers: a URL returned by the upload endpoint
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val x: Double,
    @field:DecimalMin("0.0") @field:DecimalMax("1.0") val y: Double,
    @field:DecimalMin("0.01") @field:DecimalMax("1.0") val width: Double,
    @field:DecimalMin("0.01") @field:DecimalMax("1.0") val height: Double,
    @field:DecimalMin("-360.0") @field:DecimalMax("360.0") val rotation: Double = 0.0,
    @field:Min(0) @field:Max(1000) val zIndex: Int = 0,
)

data class DesignRequest(
    @field:NotNull val productId: Long?,
    @field:NotNull val variantId: Long?,
    @field:NotBlank @field:Size(max = 100) val name: String,
    @field:Size(max = 500) val previewUrl: String? = null,
    @field:Size(max = 30, message = "A design can have at most 30 layers") @field:Valid val layers: List<LayerRequest> = emptyList(),
)

data class LayerResponse(
    val id: Long,
    val printAreaId: Long,
    val printAreaName: String,
    val layerType: LayerType,
    val assetId: Long?,
    val assetName: String?,
    val assetUrl: String?,
    val textContent: String?,
    val fontName: String?,
    val colorHex: String?,
    val imageUrl: String?,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Double,
    val zIndex: Int,
)

data class DesignResponse(
    val id: Long,
    val productId: Long,
    val productName: String,
    val variantId: Long,
    val name: String,
    val previewUrl: String?,
    val layers: List<LayerResponse>,
    val price: BigDecimal,
    val updatedAt: Instant,
)

data class QuoteResponse(val unitPrice: BigDecimal, val breakdown: List<PriceLine>)
data class PriceLine(val label: String, val amount: BigDecimal)

fun DesignLayer.toResponse() = LayerResponse(
    id!!, printArea.id!!, printArea.name, layerType, asset?.id, asset?.name, asset?.url,
    textContent, fontName, colorHex, imageUrl, x, y, width, height, rotation, zIndex,
)

// ---------- Orders ----------

data class OrderItemRequest(
    @field:NotNull val variantId: Long?,
    val designId: Long? = null,
    @field:Min(1) @field:Max(100) val quantity: Int,
)

data class CreateOrderRequest(
    @field:NotBlank @field:Size(max = 150) val shippingName: String,
    @field:NotBlank @field:Size(max = 500) val shippingAddress: String,
    @field:NotBlank @field:Pattern(regexp = "^[0-9+()\\-\\s]{7,30}$", message = "Enter a valid phone number") val shippingPhone: String,
    @field:Size(min = 1, max = 50, message = "An order needs 1-50 items") @field:Valid val items: List<OrderItemRequest>,
)

data class OrderItemResponse(
    val id: Long,
    val productName: String,
    val sku: String,
    val sizeLabel: String,
    val colorName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val lineTotal: BigDecimal,
    val design: DesignResponse?,
)

data class OrderResponse(
    val id: Long,
    val status: OrderStatus,
    val total: BigDecimal,
    val shippingName: String,
    val shippingAddress: String,
    val shippingPhone: String,
    val createdAt: Instant,
    val customerEmail: String?,        // staff only
    val items: List<OrderItemResponse>,
)

data class StatusRequest(@field:NotNull val status: OrderStatus?)

// ---------- Admin: users ----------

data class CreateStaffRequest(
    @field:Email @field:NotBlank @field:Size(max = 255) val email: String,
    @field:NotBlank @field:Size(min = 8, max = 72) val password: String,
    @field:NotBlank @field:Size(max = 150) val fullName: String,
    @field:NotNull val role: Role?,
)

data class UpdateUserRequest(val role: Role? = null, val enabled: Boolean? = null)
