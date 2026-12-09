package com.simpsonsstore.service

import com.simpsonsstore.domain.AssetType
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.CategoryRepository
import com.simpsonsstore.repo.DesignAssetRepository
import com.simpsonsstore.repo.ProductRepository
import com.simpsonsstore.web.ApiException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Read-only catalogue for the customer app. Only active items are visible. */
@Service
@Transactional(readOnly = true)
class CatalogService(
    private val categories: CategoryRepository,
    private val products: ProductRepository,
    private val assets: DesignAssetRepository,
) {
    fun categories(): List<CategoryResponse> = categories.findAll(Sort.by("name")).map { it.toResponse() }

    fun searchProducts(categoryId: Long?, q: String?, page: Int, size: Int): PageResponse<ProductSummary> {
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by("name"))
        return products.searchActive(categoryId, (q ?: "").trim().take(100), pageable).toPageResponse { it.toSummary() }
    }

    fun product(id: Long): ProductDetail {
        val p = products.findById(id).orElseThrow { ApiException.notFound("Product not found") }
        if (!p.active) throw ApiException.notFound("Product not found")
        return p.toDetail(staff = false)
    }

    fun designAssets(type: AssetType?): List<DesignAssetResponse> =
        (if (type == null) assets.findAllByActiveTrueOrderByName() else assets.findAllByTypeAndActiveTrueOrderByName(type))
            .map { it.toResponse() }
}
