package com.simpsonsstore.web

import com.simpsonsstore.domain.OrderStatus
import com.simpsonsstore.dto.*
import com.simpsonsstore.security.AuthPrincipal
import com.simpsonsstore.service.AdminCatalogService
import com.simpsonsstore.service.OrderService
import com.simpsonsstore.service.UploadService
import com.simpsonsstore.service.UserAdminService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import org.springframework.web.multipart.MultipartFile

private const val ADMIN_ONLY = "hasRole('ADMIN')"

/**
 * Staff desktop app. SecurityConfig already requires ADMIN or EMPLOYEE for everything under /api/admin;
 * methods marked ADMIN_ONLY are closed to employees.
 *
 * Employees can: view the catalogue, adjust stock, upload images, and work orders.
 * Admins can also: edit the catalogue and manage accounts.
 */
@RestController
@RequestMapping("/api/admin")
class AdminCatalogController(
    private val catalog: AdminCatalogService,
    private val uploads: UploadService,
) {
    // ----- categories -----
    @GetMapping("/categories") fun categories() = catalog.categories()

    @PreAuthorize(ADMIN_ONLY)
    @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED)
    fun createCategory(@Valid @RequestBody req: CategoryRequest) = catalog.createCategory(req)

    @PreAuthorize(ADMIN_ONLY)
    @PutMapping("/categories/{id}")
    fun updateCategory(@PathVariable id: Long, @Valid @RequestBody req: CategoryRequest) = catalog.updateCategory(id, req)

    @PreAuthorize(ADMIN_ONLY)
    @DeleteMapping("/categories/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteCategory(@PathVariable id: Long) = catalog.deleteCategory(id)

    // ----- products (includes inactive ones and stock counts) -----
    @GetMapping("/products")
    fun products(@RequestParam(defaultValue = "0") page: Int, @RequestParam(defaultValue = "20") size: Int) =
        catalog.products(page, size)

    @GetMapping("/products/{id}") fun product(@PathVariable id: Long) = catalog.product(id)

    @PreAuthorize(ADMIN_ONLY)
    @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED)
    fun createProduct(@Valid @RequestBody req: ProductRequest) = catalog.createProduct(req)

    @PreAuthorize(ADMIN_ONLY)
    @PutMapping("/products/{id}")
    fun updateProduct(@PathVariable id: Long, @Valid @RequestBody req: ProductRequest) = catalog.updateProduct(id, req)

    // ----- variants -----
    @PreAuthorize(ADMIN_ONLY)
    @PostMapping("/products/{id}/variants") @ResponseStatus(HttpStatus.CREATED)
    fun addVariant(@PathVariable id: Long, @Valid @RequestBody req: VariantRequest) = catalog.addVariant(id, req)

    @PreAuthorize(ADMIN_ONLY)
    @PutMapping("/products/{id}/variants/{variantId}")
    fun updateVariant(@PathVariable id: Long, @PathVariable variantId: Long, @Valid @RequestBody req: VariantRequest) =
        catalog.updateVariant(id, variantId, req)

    /** Open to employees: stock takes. */
    @PatchMapping("/products/{id}/variants/{variantId}/stock")
    fun setStock(@PathVariable id: Long, @PathVariable variantId: Long, @Valid @RequestBody req: StockRequest) =
        catalog.setStock(id, variantId, req.stockQty)

    // ----- print areas (where designs can go on a garment) -----
    @PreAuthorize(ADMIN_ONLY)
    @PostMapping("/products/{id}/print-areas") @ResponseStatus(HttpStatus.CREATED)
    fun addPrintArea(@PathVariable id: Long, @Valid @RequestBody req: PrintAreaRequest) = catalog.addPrintArea(id, req)

    @PreAuthorize(ADMIN_ONLY)
    @PutMapping("/products/{id}/print-areas/{areaId}")
    fun updatePrintArea(@PathVariable id: Long, @PathVariable areaId: Long, @Valid @RequestBody req: PrintAreaRequest) =
        catalog.updatePrintArea(id, areaId, req)

    @PreAuthorize(ADMIN_ONLY)
    @DeleteMapping("/products/{id}/print-areas/{areaId}")
    fun deletePrintArea(@PathVariable id: Long, @PathVariable areaId: Long) = catalog.deletePrintArea(id, areaId)

    // ----- designer graphics and fonts -----
    @GetMapping("/design-assets") fun assets() = catalog.assets()

    @PreAuthorize(ADMIN_ONLY)
    @PostMapping("/design-assets") @ResponseStatus(HttpStatus.CREATED)
    fun createAsset(@Valid @RequestBody req: DesignAssetRequest) = catalog.createAsset(req)

    @PreAuthorize(ADMIN_ONLY)
    @PutMapping("/design-assets/{id}")
    fun updateAsset(@PathVariable id: Long, @Valid @RequestBody req: DesignAssetRequest) = catalog.updateAsset(id, req)

    // ----- images for products and graphics -----
    @PostMapping("/uploads/images", consumes = ["multipart/form-data"])
    @ResponseStatus(HttpStatus.CREATED)
    fun upload(@RequestParam("file") file: MultipartFile) = UploadResponse(uploads.saveStaffImage(file))
}

@RestController
@RequestMapping("/api/admin/orders")
class AdminOrderController(private val orders: OrderService) {

    @GetMapping
    fun list(
        @RequestParam(required = false) status: OrderStatus?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ) = orders.listForStaff(status, page, size)

    @GetMapping("/{id}") fun get(@PathVariable id: Long) = orders.getForStaff(id)

    @PatchMapping("/{id}/status")
    fun updateStatus(@PathVariable id: Long, @Valid @RequestBody req: StatusRequest) = orders.updateStatus(id, req.status!!)
}

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize(ADMIN_ONLY)
class AdminUserController(private val users: UserAdminService) {

    @GetMapping fun list() = users.list()

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    fun createStaff(@Valid @RequestBody req: CreateStaffRequest) = users.createStaff(req)

    @PatchMapping("/{id}")
    fun update(@AuthenticationPrincipal p: AuthPrincipal, @PathVariable id: Long, @RequestBody req: UpdateUserRequest) =
        users.update(p.id, id, req)
}
