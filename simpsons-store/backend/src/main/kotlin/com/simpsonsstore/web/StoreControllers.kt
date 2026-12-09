package com.simpsonsstore.web

import com.simpsonsstore.domain.AssetType
import com.simpsonsstore.dto.*
import com.simpsonsstore.security.AuthPrincipal
import com.simpsonsstore.service.CatalogService
import com.simpsonsstore.service.DesignService
import com.simpsonsstore.service.OrderService
import com.simpsonsstore.service.UploadService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

/** Customer app, public part: browsing needs no login. */
@RestController
@RequestMapping("/api/store")
class StoreCatalogController(private val catalog: CatalogService) {

    @GetMapping("/categories")
    fun categories() = catalog.categories()

    @GetMapping("/products")
    fun products(
        @RequestParam(required = false) categoryId: Long?,
        @RequestParam(required = false) q: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ) = catalog.searchProducts(categoryId, q, page, size)

    @GetMapping("/products/{id}")
    fun product(@PathVariable id: Long) = catalog.product(id)

    @GetMapping("/design-assets")
    fun designAssets(@RequestParam(required = false) type: AssetType?) = catalog.designAssets(type)
}

/** Customer app: the visual designer. Requires a CUSTOMER token. */
@RestController
@RequestMapping("/api/store")
class StoreDesignController(
    private val designs: DesignService,
    private val uploads: UploadService,
) {
    @GetMapping("/designs")
    fun list(@AuthenticationPrincipal p: AuthPrincipal) = designs.list(p.id)

    @GetMapping("/designs/{id}")
    fun get(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long) = designs.get(p.id, id)

    @PostMapping("/designs")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal p: AuthPrincipal, @Valid @RequestBody req: DesignRequest) = designs.create(p.id, req)

    @PutMapping("/designs/{id}")
    fun update(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long, @Valid @RequestBody req: DesignRequest) =
        designs.update(p.id, id, req)

    @DeleteMapping("/designs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long) = designs.delete(p.id, id)

    /** Live price while designing; saves nothing. */
    @PostMapping("/designs/quote")
    fun quote(@AuthenticationPrincipal p: AuthPrincipal, @Valid @RequestBody req: DesignRequest) = designs.quote(p.id, req)

    /** Upload a photo/logo (PNG, JPEG or WebP, max 5 MB) to use as an IMAGE layer, or a design preview. */
    @PostMapping("/uploads/images", consumes = ["multipart/form-data"])
    @ResponseStatus(HttpStatus.CREATED)
    fun upload(@AuthenticationPrincipal p: AuthPrincipal, @RequestParam("file") file: MultipartFile) =
        UploadResponse(uploads.saveCustomerImage(p.id, file))
}

/** Customer app: orders. Requires a CUSTOMER token. */
@RestController
@RequestMapping("/api/store/orders")
class StoreOrderController(private val orders: OrderService) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@AuthenticationPrincipal p: AuthPrincipal, @Valid @RequestBody req: CreateOrderRequest) = orders.create(p.id, req)

    @GetMapping
    fun list(@AuthenticationPrincipal p: AuthPrincipal) = orders.listForCustomer(p.id)

    @GetMapping("/{id}")
    fun get(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long) = orders.getForCustomer(p.id, id)

    @PostMapping("/{id}/cancel")
    fun cancel(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long) = orders.cancelByCustomer(p.id, id)
}
