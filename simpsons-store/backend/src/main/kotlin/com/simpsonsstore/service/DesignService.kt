package com.simpsonsstore.service

import com.simpsonsstore.config.AppProperties
import com.simpsonsstore.domain.*
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.*
import com.simpsonsstore.web.ApiException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/** The visual designer: customers compose text, graphics and uploaded images on a product's print areas. */
@Service
class DesignService(
    private val designs: CustomDesignRepository,
    private val products: ProductRepository,
    private val variants: ProductVariantRepository,
    private val assets: DesignAssetRepository,
    private val users: UserRepository,
    private val uploads: UploadService,
    private val props: AppProperties,
) {

    @Transactional(readOnly = true)
    fun list(userId: Long): List<DesignResponse> =
        designs.findAllByUserIdAndSnapshotFalseOrderByUpdatedAtDesc(userId).map { toResponse(it) }

    @Transactional(readOnly = true)
    fun get(userId: Long, id: Long): DesignResponse = toResponse(owned(userId, id))

    @Transactional
    fun create(userId: Long, req: DesignRequest): DesignResponse {
        val design = designs.saveAndFlush(build(userId, req))
        return toResponse(design)
    }

    @Transactional
    fun update(userId: Long, id: Long, req: DesignRequest): DesignResponse {
        val design = owned(userId, id)
        val rebuilt = build(userId, req)
        if (rebuilt.product.id != design.product.id) throw ApiException.badRequest("A design can't be moved to a different product")
        design.name = rebuilt.name
        design.variant = rebuilt.variant
        design.previewUrl = rebuilt.previewUrl
        design.updatedAt = Instant.now()
        design.layers.clear()
        rebuilt.layers.forEach { it.design = design; design.layers.add(it) }
        return toResponse(designs.saveAndFlush(design))
    }

    @Transactional
    fun delete(userId: Long, id: Long) {
        designs.delete(owned(userId, id))
    }

    /** Live price while the customer is still designing. Nothing is saved. */
    @Transactional(readOnly = true)
    fun quote(userId: Long, req: DesignRequest): QuoteResponse {
        val design = build(userId, req)
        return PricingCalculator.quote(design.variant, design.layers, props.pricing.uploadedImageFee)
    }

    /**
     * Frozen copy of a design for an order, so later edits or deletion by the customer
     * never change what the print shop receives. Called by OrderService.
     */
    fun snapshot(design: CustomDesign, variant: ProductVariant): CustomDesign {
        val copy = CustomDesign(design.user, design.product, variant, design.name, design.previewUrl, snapshot = true)
        design.layers.forEach {
            copy.layers.add(
                DesignLayer(
                    copy, it.printArea, it.layerType, it.asset, it.textContent, it.fontName, it.colorHex,
                    it.imageUrl, it.x, it.y, it.width, it.height, it.rotation, it.zIndex,
                )
            )
        }
        return designs.save(copy)
    }

    fun ownedDesign(userId: Long, id: Long): CustomDesign = owned(userId, id)

    fun price(design: CustomDesign, variant: ProductVariant = design.variant): QuoteResponse =
        PricingCalculator.quote(variant, design.layers, props.pricing.uploadedImageFee)

    fun toResponse(d: CustomDesign) = DesignResponse(
        d.id!!, d.product.id!!, d.product.name, d.variant.id!!, d.name, d.previewUrl,
        d.layers.map { it.toResponse() }, price(d).unitPrice, d.updatedAt,
    )

    // ---------- internals ----------

    private fun owned(userId: Long, id: Long): CustomDesign =
        designs.findByIdAndUserIdAndSnapshotFalse(id, userId) ?: throw ApiException.notFound("Design not found")

    /** Validates the request against the catalogue and builds an unsaved design. */
    private fun build(userId: Long, req: DesignRequest): CustomDesign {
        val product = products.findById(req.productId!!).orElseThrow { ApiException.notFound("Product not found") }
        if (!product.active || !product.customizable) throw ApiException.badRequest("This product can't be customised")

        val variant = variants.findById(req.variantId!!).orElseThrow { ApiException.notFound("Variant not found") }
        if (variant.product.id != product.id || !variant.active) {
            throw ApiException.badRequest("That size/colour isn't available for this product")
        }
        req.previewUrl?.let { uploads.requireOwnedByCustomer(userId, it) }

        val design = CustomDesign(users.getReferenceById(userId), product, variant, req.name.trim(), req.previewUrl)
        val areas = product.printAreas.associateBy { it.id }
        req.layers.forEach { design.layers.add(buildLayer(userId, design, areas, it)) }
        return design
    }

    private fun buildLayer(userId: Long, design: CustomDesign, areas: Map<Long?, PrintArea>, l: LayerRequest): DesignLayer {
        val area = areas[l.printAreaId] ?: throw ApiException.badRequest("Print area ${l.printAreaId} doesn't belong to this product")
        if (l.x + l.width > 1.0001 || l.y + l.height > 1.0001) {
            throw ApiException.badRequest("A layer extends outside its print area")
        }
        val layer = DesignLayer(
            design, area, l.layerType!!, x = l.x, y = l.y, width = l.width, height = l.height,
            rotation = l.rotation, zIndex = l.zIndex,
        )
        when (l.layerType) {
            LayerType.TEXT -> {
                val text = l.textContent?.trim().orEmpty()
                if (text.isEmpty()) throw ApiException.badRequest("Text layers need text")
                val font = l.fontName ?: throw ApiException.badRequest("Text layers need a font")
                assets.findByNameAndTypeAndActiveTrue(font, AssetType.FONT) ?: throw ApiException.badRequest("Unknown font: $font")
                layer.textContent = text
                layer.fontName = font
                layer.colorHex = l.colorHex ?: throw ApiException.badRequest("Text layers need a colour")
            }
            LayerType.GRAPHIC -> {
                val id = l.assetId ?: throw ApiException.badRequest("Graphic layers need an assetId")
                layer.asset = assets.findById(id).filter { it.active && it.type == AssetType.GRAPHIC }
                    .orElseThrow { ApiException.badRequest("Graphic $id isn't available") }
            }
            LayerType.IMAGE -> {
                val url = l.imageUrl ?: throw ApiException.badRequest("Image layers need an imageUrl")
                uploads.requireOwnedByCustomer(userId, url)
                layer.imageUrl = url
            }
            null -> Unit
        }
        return layer
    }
}
