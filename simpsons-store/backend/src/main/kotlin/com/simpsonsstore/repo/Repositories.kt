package com.simpsonsstore.repo

import com.simpsonsstore.domain.*
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserRepository : JpaRepository<User, Long> {
    fun findByEmailIgnoreCase(email: String): User?
    fun existsByEmailIgnoreCase(email: String): Boolean
    fun existsByRole(role: Role): Boolean
    fun findAllByRoleIn(roles: Collection<Role>): List<User>
}

interface CategoryRepository : JpaRepository<Category, Long> {
    fun existsBySlug(slug: String): Boolean
}

interface ProductRepository : JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = ["category"])
    @Query(
        """
        select p from Product p
        where p.active = true
          and (:categoryId is null or p.category.id = :categoryId)
          and (:q = '' or lower(p.name) like lower(concat('%', :q, '%')))
        """
    )
    fun searchActive(
        @Param("categoryId") categoryId: Long?,
        @Param("q") q: String,
        pageable: Pageable,
    ): Page<Product>

    @EntityGraph(attributePaths = ["category"])
    @Query("select p from Product p")
    fun findAllWithCategory(pageable: Pageable): Page<Product>
}

interface ProductVariantRepository : JpaRepository<ProductVariant, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from ProductVariant v where v.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): ProductVariant?

    fun existsBySku(sku: String): Boolean
}

interface PrintAreaRepository : JpaRepository<PrintArea, Long>

interface DesignAssetRepository : JpaRepository<DesignAsset, Long> {
    fun findAllByActiveTrueOrderByName(): List<DesignAsset>
    fun findAllByTypeAndActiveTrueOrderByName(type: AssetType): List<DesignAsset>
    fun findByNameAndTypeAndActiveTrue(name: String, type: AssetType): DesignAsset?
}

interface CustomDesignRepository : JpaRepository<CustomDesign, Long> {
    fun findAllByUserIdAndSnapshotFalseOrderByUpdatedAtDesc(userId: Long): List<CustomDesign>
    fun findByIdAndUserIdAndSnapshotFalse(id: Long, userId: Long): CustomDesign?
}

interface OrderRepository : JpaRepository<Order, Long> {
    fun findAllByUserIdOrderByCreatedAtDesc(userId: Long): List<Order>
    fun findByIdAndUserId(id: Long, userId: Long): Order?
    fun findByStatus(status: OrderStatus, pageable: Pageable): Page<Order>
}
