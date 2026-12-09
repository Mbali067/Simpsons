package com.simpsonsstore.shared.model

import kotlinx.serialization.Serializable

// These mirror the backend's DTOs. Money is a Double on the client (display only);
// the server always recomputes prices itself.

@Serializable
data class ErrorBody(val message: String = "", val fieldErrors: Map<String, String>? = null)

// ---------- Auth ----------

@Serializable data class RegisterRequest(val email: String, val password: String, val fullName: String)
@Serializable data class LoginRequest(val email: String, val password: String)

@Serializable
data class UserResponse(
    val id: Long,
    val email: String,
    val fullName: String,
    val role: String,
    val enabled: Boolean,
    val createdAt: String = "",
)

@Serializable
data class AuthResponse(val token: String, val expiresInSeconds: Long, val user: UserResponse)

// ---------- Catalogue ----------

@Serializable data class CategoryResponse(val id: Long, val name: String, val slug: String)

@Serializable
data class ProductSummary(
    val id: Long,
    val name: String,
    val categoryId: Long,
    val categoryName: String,
    val basePrice: Double,
    val imageUrl: String? = null,
    val customizable: Boolean,
)

@Serializable
data class VariantResponse(
    val id: Long,
    val sku: String,
    val sizeLabel: String,
    val colorName: String,
    val colorHex: String,
    val price: Double,
    val inStock: Boolean,
    val stockQty: Int? = null,   // staff only
    val active: Boolean = true,
)

@Serializable
data class PrintAreaResponse(
    val id: Long,
    val name: String,
    val xPct: Double,
    val yPct: Double,
    val widthPct: Double,
    val heightPct: Double,
    val extraPrice: Double,
)

@Serializable
data class ProductDetail(
    val id: Long,
    val name: String,
    val description: String? = null,
    val categoryId: Long,
    val categoryName: String,
    val basePrice: Double,
    val imageUrl: String? = null,
    val customizable: Boolean,
    val active: Boolean,
    val variants: List<VariantResponse>,
    val printAreas: List<PrintAreaResponse>,
)

@Serializable
data class DesignAssetResponse(
    val id: Long,
    val name: String,
    val type: String,           // GRAPHIC | FONT
    val url: String? = null,
    val price: Double,
    val active: Boolean,
)

@Serializable
data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
)

@Serializable data class UploadResponse(val url: String)

// ---------- Designer ----------

@Serializable
data class LayerRequest(
    val printAreaId: Long,
    val layerType: String,          // TEXT | GRAPHIC | IMAGE
    val assetId: Long? = null,
    val textContent: String? = null,
    val fontName: String? = null,
    val colorHex: String? = null,
    val imageUrl: String? = null,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Double = 0.0,
    val zIndex: Int = 0,
)

@Serializable
data class DesignRequest(
    val productId: Long,
    val variantId: Long,
    val name: String,
    val previewUrl: String? = null,
    val layers: List<LayerRequest> = emptyList(),
)

@Serializable
data class LayerResponse(
    val id: Long,
    val printAreaId: Long,
    val printAreaName: String,
    val layerType: String,
    val assetId: Long? = null,
    val assetName: String? = null,
    val assetUrl: String? = null,
    val textContent: String? = null,
    val fontName: String? = null,
    val colorHex: String? = null,
    val imageUrl: String? = null,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Double,
    val zIndex: Int,
)

@Serializable
data class DesignResponse(
    val id: Long,
    val productId: Long,
    val productName: String,
    val variantId: Long,
    val name: String,
    val previewUrl: String? = null,
    val layers: List<LayerResponse>,
    val price: Double,
    val updatedAt: String = "",
)

@Serializable data class PriceLine(val label: String, val amount: Double)
@Serializable data class QuoteResponse(val unitPrice: Double, val breakdown: List<PriceLine>)

// ---------- Orders ----------

@Serializable data class OrderItemRequest(val variantId: Long, val designId: Long? = null, val quantity: Int)

@Serializable
data class CreateOrderRequest(
    val shippingName: String,
    val shippingAddress: String,
    val shippingPhone: String,
    val items: List<OrderItemRequest>,
)

@Serializable
data class OrderItemResponse(
    val id: Long,
    val productName: String,
    val sku: String,
    val sizeLabel: String,
    val colorName: String,
    val quantity: Int,
    val unitPrice: Double,
    val lineTotal: Double,
    val design: DesignResponse? = null,
)

@Serializable
data class OrderResponse(
    val id: Long,
    val status: String,
    val total: Double,
    val shippingName: String,
    val shippingAddress: String,
    val shippingPhone: String,
    val createdAt: String = "",
    val customerEmail: String? = null,   // staff only
    val items: List<OrderItemResponse>,
)

@Serializable data class StatusRequest(val status: String)

// ---------- Staff requests ----------

@Serializable data class CategoryRequest(val name: String, val slug: String)

@Serializable
data class ProductRequest(
    val categoryId: Long,
    val name: String,
    val description: String? = null,
    val basePrice: Double,
    val imageUrl: String? = null,
    val customizable: Boolean = false,
    val active: Boolean = true,
)

@Serializable
data class VariantRequest(
    val sku: String,
    val sizeLabel: String,
    val colorName: String,
    val colorHex: String,
    val stockQty: Int = 0,
    val priceAdjustment: Double = 0.0,
    val active: Boolean = true,
)

@Serializable data class StockRequest(val stockQty: Int)

@Serializable
data class PrintAreaRequest(
    val name: String,
    val xPct: Double,
    val yPct: Double,
    val widthPct: Double,
    val heightPct: Double,
    val extraPrice: Double = 0.0,
)

@Serializable
data class DesignAssetRequest(
    val name: String,
    val type: String,
    val url: String? = null,
    val price: Double = 0.0,
    val active: Boolean = true,
)

@Serializable
data class CreateStaffRequest(val email: String, val password: String, val fullName: String, val role: String)

@Serializable
data class UpdateUserRequest(val role: String? = null, val enabled: Boolean? = null)
