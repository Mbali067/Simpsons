package com.simpsonsstore.service

import com.simpsonsstore.domain.*
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.*
import com.simpsonsstore.web.ApiException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Catalogue management for the staff desktop app. Role checks live on the controller methods. */
@Service
class AdminCatalogService(
    private val categories: CategoryRepository,
    private val products: ProductRepository,
    private val variants: ProductVariantRepository,
    private val areas: PrintAreaRepository,
    private val assets: DesignAssetRepository,
) {
    // ---------- categories ----------

    @Transactional(readOnly = true)
    fun categories(): List<CategoryResponse> = categories.findAll(Sort.by("name")).map { it.toResponse() }

    @Transactional
    fun createCategory(req: CategoryRequest): CategoryResponse {
        if (categories.existsBySlug(req.slug)) throw ApiException.conflict("That slug is already used")
        return categories.save(Category(req.name.trim(), req.slug)).toResponse()
    }

    @Transactional
    fun updateCategory(id: Long, req: CategoryRequest): CategoryResponse {
        val c = category(id)
        if (c.slug != req.slug && categories.existsBySlug(req.slug)) throw ApiException.conflict("That slug is already used")
        c.name = req.name.trim()
        c.slug = req.slug
        return c.toResponse()
    }

    @Transactional
    fun deleteCategory(id: Long) {
        categories.delete(category(id))
        categories.flush()   // surfaces "still has products" as a 409 here, not later
    }

    // ---------- products ----------

    @Transactional(readOnly = true)
    fun products(page: Int, size: Int): PageResponse<ProductSummary> =
        products.findAllWithCategory(PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("id")))
            .toPageResponse { it.toSummary() }

    @Transactional(readOnly = true)
    fun product(id: Long): ProductDetail = product0(id).toDetail(staff = true)

    @Transactional
    fun createProduct(req: ProductRequest): ProductDetail {
        requireSafeUrl(req.imageUrl)
        val p = Product(
            category(req.categoryId!!), req.name.trim(), req.description?.trim(), req.basePrice!!,
            req.imageUrl, req.customizable, req.active,
        )
        return products.save(p).toDetail(staff = true)
    }

    /** Products are never hard-deleted (orders reference them). Set active=false to hide one. */
    @Transactional
    fun updateProduct(id: Long, req: ProductRequest): ProductDetail {
        requireSafeUrl(req.imageUrl)
        val p = product0(id)
        p.category = category(req.categoryId!!)
        p.name = req.name.trim()
        p.description = req.description?.trim()
        p.basePrice = req.basePrice!!
        p.imageUrl = req.imageUrl
        p.customizable = req.customizable
        p.active = req.active
        return p.toDetail(staff = true)
    }

    // ---------- variants ----------

    @Transactional
    fun addVariant(productId: Long, req: VariantRequest): ProductDetail {
        val p = product0(productId)
        if (variants.existsBySku(req.sku)) throw ApiException.conflict("SKU ${req.sku} already exists")
        p.variants.add(variants.save(newVariant(p, req)))
        return p.toDetail(staff = true)
    }

    @Transactional
    fun updateVariant(productId: Long, variantId: Long, req: VariantRequest): ProductDetail {
        val p = product0(productId)
        val v = variant(p, variantId)
        if (v.sku != req.sku && variants.existsBySku(req.sku)) throw ApiException.conflict("SKU ${req.sku} already exists")
        v.sku = req.sku.trim()
        v.sizeLabel = req.sizeLabel.trim()
        v.colorName = req.colorName.trim()
        v.colorHex = req.colorHex
        v.stockQty = req.stockQty
        v.priceAdjustment = req.priceAdjustment
        v.active = req.active
        return p.toDetail(staff = true)
    }

    /** Staff (including employees) can adjust stock levels. */
    @Transactional
    fun setStock(productId: Long, variantId: Long, qty: Int): ProductDetail {
        val p = product0(productId)
        // Lock so a stock count can't race with a customer's checkout.
        val v = variants.findByIdForUpdate(variant(p, variantId).id!!)!!
        v.stockQty = qty
        return p.toDetail(staff = true)
    }

    // ---------- print areas ----------

    @Transactional
    fun addPrintArea(productId: Long, req: PrintAreaRequest): ProductDetail {
        val p = product0(productId)
        checkBox(req)
        p.printAreas.add(areas.save(PrintArea(p, req.name.trim().uppercase(), req.xPct, req.yPct, req.widthPct, req.heightPct, req.extraPrice)))
        return p.toDetail(staff = true)
    }

    @Transactional
    fun updatePrintArea(productId: Long, areaId: Long, req: PrintAreaRequest): ProductDetail {
        val p = product0(productId)
        checkBox(req)
        val a = area(p, areaId)
        a.name = req.name.trim().uppercase()
        a.xPct = req.xPct; a.yPct = req.yPct; a.widthPct = req.widthPct; a.heightPct = req.heightPct
        a.extraPrice = req.extraPrice
        return p.toDetail(staff = true)
    }

    @Transactional
    fun deletePrintArea(productId: Long, areaId: Long): ProductDetail {
        val p = product0(productId)
        val a = area(p, areaId)
        areas.delete(a)
        areas.flush()   // 409 if saved designs still use this area
        p.printAreas.remove(a)
        return p.toDetail(staff = true)
    }

    // ---------- design assets ----------

    @Transactional(readOnly = true)
    fun assets(): List<DesignAssetResponse> = assets.findAll(Sort.by("type", "name")).map { it.toResponse() }

    @Transactional
    fun createAsset(req: DesignAssetRequest): DesignAssetResponse {
        requireSafeUrl(req.url)
        return assets.save(DesignAsset(req.name.trim(), req.type!!, req.url, req.price, req.active)).toResponse()
    }

    /** Assets are deactivated rather than deleted, because saved designs and orders reference them. */
    @Transactional
    fun updateAsset(id: Long, req: DesignAssetRequest): DesignAssetResponse {
        requireSafeUrl(req.url)
        val a = assets.findById(id).orElseThrow { ApiException.notFound("Asset not found") }
        a.name = req.name.trim(); a.type = req.type!!; a.url = req.url; a.price = req.price; a.active = req.active
        return a.toResponse()
    }

    // ---------- helpers ----------

    private fun category(id: Long) = categories.findById(id).orElseThrow { ApiException.notFound("Category not found") }
    private fun product0(id: Long) = products.findById(id).orElseThrow { ApiException.notFound("Product not found") }
    private fun variant(p: Product, id: Long) = p.variants.firstOrNull { it.id == id } ?: throw ApiException.notFound("Variant not found")
    private fun area(p: Product, id: Long) = p.printAreas.firstOrNull { it.id == id } ?: throw ApiException.notFound("Print area not found")

    private fun newVariant(p: Product, r: VariantRequest) = ProductVariant(
        p, r.sku.trim(), r.sizeLabel.trim(), r.colorName.trim(), r.colorHex, r.stockQty, r.priceAdjustment, r.active,
    )

    private fun checkBox(r: PrintAreaRequest) {
        if (r.xPct + r.widthPct > 1.0001 || r.yPct + r.heightPct > 1.0001) {
            throw ApiException.badRequest("The print area extends outside the garment image")
        }
    }

    /** Image URLs are shown by the apps, so only allow our own paths or https links. */
    private fun requireSafeUrl(url: String?) {
        if (url == null) return
        if (!Regex("^(/[A-Za-z0-9._~/-]+|https://\\S+)$").matches(url)) {
            throw ApiException.badRequest("Image URL must be a /path or an https:// link")
        }
    }
}
