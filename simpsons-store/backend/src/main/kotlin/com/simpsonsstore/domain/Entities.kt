package com.simpsonsstore.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant

enum class Role { CUSTOMER, EMPLOYEE, ADMIN }
enum class AssetType { GRAPHIC, FONT }
enum class LayerType { TEXT, IMAGE, GRAPHIC }
enum class OrderStatus { PENDING, PAID, IN_PRODUCTION, SHIPPED, DELIVERED, CANCELLED }

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true) var email: String,
    @Column(name = "password_hash", nullable = false) var passwordHash: String,
    @Column(name = "full_name", nullable = false) var fullName: String,
    @Enumerated(EnumType.STRING) @Column(nullable = false) var role: Role = Role.CUSTOMER,
    @Column(nullable = false) var enabled: Boolean = true,
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "categories")
class Category(
    @Column(nullable = false) var name: String,
    @Column(nullable = false, unique = true) var slug: String,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "products")
class Product(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id") var category: Category,
    @Column(nullable = false) var name: String,
    @Column var description: String? = null,
    @Column(name = "base_price", nullable = false) var basePrice: BigDecimal,
    @Column(name = "image_url") var imageUrl: String? = null,
    @Column(nullable = false) var customizable: Boolean = false,
    @Column(nullable = false) var active: Boolean = true,
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
) {
    @OneToMany(mappedBy = "product") @OrderBy("id")
    var variants: MutableList<ProductVariant> = mutableListOf()

    @OneToMany(mappedBy = "product") @OrderBy("id")
    var printAreas: MutableList<PrintArea> = mutableListOf()
}

@Entity
@Table(name = "product_variants")
class ProductVariant(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id") var product: Product,
    @Column(nullable = false, unique = true) var sku: String,
    @Column(name = "size_label", nullable = false) var sizeLabel: String,
    @Column(name = "color_name", nullable = false) var colorName: String,
    @Column(name = "color_hex", nullable = false) var colorHex: String,
    @Column(name = "stock_qty", nullable = false) var stockQty: Int = 0,
    @Column(name = "price_adjustment", nullable = false) var priceAdjustment: BigDecimal = BigDecimal.ZERO,
    @Column(nullable = false) var active: Boolean = true,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "print_areas")
class PrintArea(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id") var product: Product,
    @Column(nullable = false) var name: String,
    @Column(name = "x_pct", nullable = false) var xPct: Double,
    @Column(name = "y_pct", nullable = false) var yPct: Double,
    @Column(name = "width_pct", nullable = false) var widthPct: Double,
    @Column(name = "height_pct", nullable = false) var heightPct: Double,
    @Column(name = "extra_price", nullable = false) var extraPrice: BigDecimal = BigDecimal.ZERO,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "design_assets")
class DesignAsset(
    @Column(nullable = false) var name: String,
    @Enumerated(EnumType.STRING) @Column(nullable = false) var type: AssetType,
    @Column var url: String? = null,
    @Column(nullable = false) var price: BigDecimal = BigDecimal.ZERO,
    @Column(nullable = false) var active: Boolean = true,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "custom_designs")
class CustomDesign(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") var user: User,
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "product_id") var product: Product,
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "variant_id") var variant: ProductVariant,
    @Column(nullable = false) var name: String,
    @Column(name = "preview_url") var previewUrl: String? = null,
    @Column(name = "is_snapshot", nullable = false) var snapshot: Boolean = false,
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false) var updatedAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
) {
    @OneToMany(mappedBy = "design", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("zIndex, id")
    var layers: MutableList<DesignLayer> = mutableListOf()
}

@Entity
@Table(name = "design_layers")
class DesignLayer(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "design_id") var design: CustomDesign,
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "print_area_id") var printArea: PrintArea,
    @Enumerated(EnumType.STRING) @Column(name = "layer_type", nullable = false) var layerType: LayerType,
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "asset_id") var asset: DesignAsset? = null,
    @Column(name = "text_content") var textContent: String? = null,
    @Column(name = "font_name") var fontName: String? = null,
    @Column(name = "color_hex") var colorHex: String? = null,
    @Column(name = "image_url") var imageUrl: String? = null,
    @Column(nullable = false) var x: Double = 0.0,
    @Column(nullable = false) var y: Double = 0.0,
    @Column(nullable = false) var width: Double = 0.0,
    @Column(nullable = false) var height: Double = 0.0,
    @Column(nullable = false) var rotation: Double = 0.0,
    @Column(name = "z_index", nullable = false) var zIndex: Int = 0,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)

@Entity
@Table(name = "orders")
class Order(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") var user: User,
    @Enumerated(EnumType.STRING) @Column(nullable = false) var status: OrderStatus = OrderStatus.PENDING,
    @Column(nullable = false) var total: BigDecimal = BigDecimal.ZERO,
    @Column(name = "shipping_name", nullable = false) var shippingName: String,
    @Column(name = "shipping_address", nullable = false) var shippingAddress: String,
    @Column(name = "shipping_phone", nullable = false) var shippingPhone: String,
    @Column(name = "created_at", nullable = false) var createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
) {
    @OneToMany(mappedBy = "order", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("id")
    var items: MutableList<OrderItem> = mutableListOf()
}

@Entity
@Table(name = "order_items")
class OrderItem(
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id") var order: Order,
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "variant_id") var variant: ProductVariant,
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "design_id") var design: CustomDesign? = null,
    @Column(nullable = false) var quantity: Int,
    @Column(name = "unit_price", nullable = false) var unitPrice: BigDecimal,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long? = null,
)
