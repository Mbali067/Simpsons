package com.simpsonsstore.service

import com.simpsonsstore.domain.*
import com.simpsonsstore.dto.*
import com.simpsonsstore.repo.*
import com.simpsonsstore.web.ApiException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode

@Service
class OrderService(
    private val orders: OrderRepository,
    private val variants: ProductVariantRepository,
    private val users: UserRepository,
    private val designs: DesignService,
) {

    // ---------- customer ----------

    /**
     * Places an order. Prices come from the database (never from the app), stock is checked
     * under a row lock so two customers can't buy the last item, and every custom design is
     * frozen into a snapshot so later edits don't change what gets printed.
     */
    @Transactional
    fun create(userId: Long, req: CreateOrderRequest): OrderResponse {
        val locked = lockVariants(req.items.map { it.variantId!! })

        req.items.groupBy { it.variantId!! }.forEach { (id, lines) ->
            val v = locked.getValue(id)
            if (!v.active || !v.product.active) throw ApiException.badRequest("${v.product.name} (${v.sku}) is no longer available")
            if (v.stockQty < lines.sumOf { it.quantity }) throw ApiException.conflict("Not enough stock for ${v.product.name} (${v.sizeLabel}, ${v.colorName})")
        }

        val order = Order(users.getReferenceById(userId), shippingName = req.shippingName.trim(),
            shippingAddress = req.shippingAddress.trim(), shippingPhone = req.shippingPhone.trim())

        var total = BigDecimal.ZERO
        req.items.forEach { line ->
            val v = locked.getValue(line.variantId!!)
            var unit = PricingCalculator.variantPrice(v)
            var snapshot: CustomDesign? = null

            if (line.designId != null) {
                val design = designs.ownedDesign(userId, line.designId)
                if (design.product.id != v.product.id || !v.product.customizable) throw ApiException.badRequest("That design doesn't fit this product")
                if (design.layers.any { it.asset?.active == false }) throw ApiException.badRequest("Design \"${design.name}\" uses a graphic that is no longer available")
                unit = designs.price(design, v).unitPrice
                snapshot = designs.snapshot(design, v)
            }

            v.stockQty -= line.quantity
            order.items.add(OrderItem(order, v, snapshot, line.quantity, unit))
            total += unit.multiply(BigDecimal(line.quantity))
        }
        order.total = total.setScale(2, RoundingMode.HALF_UP)
        return toResponse(orders.save(order), staff = false)
    }

    @Transactional(readOnly = true)
    fun listForCustomer(userId: Long): List<OrderResponse> =
        orders.findAllByUserIdOrderByCreatedAtDesc(userId).map { toResponse(it, staff = false) }

    @Transactional(readOnly = true)
    fun getForCustomer(userId: Long, id: Long): OrderResponse =
        toResponse(orders.findByIdAndUserId(id, userId) ?: throw ApiException.notFound("Order not found"), staff = false)

    /** Customers can only cancel an order that hasn't been paid yet. */
    @Transactional
    fun cancelByCustomer(userId: Long, id: Long): OrderResponse {
        val order = orders.findByIdAndUserId(id, userId) ?: throw ApiException.notFound("Order not found")
        if (order.status != OrderStatus.PENDING) throw ApiException.conflict("Only unpaid orders can be cancelled here. Please contact us.")
        return toResponse(cancel(order), staff = false)
    }

    // ---------- staff ----------

    @Transactional(readOnly = true)
    fun listForStaff(status: OrderStatus?, page: Int, size: Int): PageResponse<OrderResponse> {
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by(Sort.Direction.DESC, "createdAt"))
        val result = if (status == null) orders.findAll(pageable) else orders.findByStatus(status, pageable)
        return result.toPageResponse { toResponse(it, staff = true) }
    }

    @Transactional(readOnly = true)
    fun getForStaff(id: Long): OrderResponse =
        toResponse(orders.findById(id).orElseThrow { ApiException.notFound("Order not found") }, staff = true)

    @Transactional
    fun updateStatus(id: Long, next: OrderStatus): OrderResponse {
        val order = orders.findById(id).orElseThrow { ApiException.notFound("Order not found") }
        if (!canTransition(order.status, next)) throw ApiException.conflict("An order can't go from ${order.status} to $next")
        if (next == OrderStatus.CANCELLED) cancel(order) else order.status = next
        return toResponse(order, staff = true)
    }

    // ---------- internals ----------

    /** Cancelling puts the stock back. */
    private fun cancel(order: Order): Order {
        val locked = lockVariants(order.items.map { it.variant.id!! })
        order.items.forEach { locked.getValue(it.variant.id!!).stockQty += it.quantity }
        order.status = OrderStatus.CANCELLED
        return order
    }

    /** Locks in ascending id order so two concurrent orders can't deadlock each other. */
    private fun lockVariants(ids: List<Long>): Map<Long, ProductVariant> =
        ids.distinct().sorted().associateWith {
            variants.findByIdForUpdate(it) ?: throw ApiException.notFound("Item $it not found")
        }

    private fun toResponse(o: Order, staff: Boolean) = OrderResponse(
        o.id!!, o.status, o.total, o.shippingName, o.shippingAddress, o.shippingPhone, o.createdAt,
        customerEmail = if (staff) o.user.email else null,
        items = o.items.map { i ->
            val v = i.variant
            OrderItemResponse(
                i.id!!, v.product.name, v.sku, v.sizeLabel, v.colorName, i.quantity, i.unitPrice,
                i.unitPrice.multiply(BigDecimal(i.quantity)), i.design?.let { designs.toResponse(it) },
            )
        },
    )

    companion object {
        private val ALLOWED = mapOf(
            OrderStatus.PENDING to setOf(OrderStatus.PAID, OrderStatus.CANCELLED),
            OrderStatus.PAID to setOf(OrderStatus.IN_PRODUCTION, OrderStatus.CANCELLED),
            OrderStatus.IN_PRODUCTION to setOf(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
            OrderStatus.SHIPPED to setOf(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED to emptySet<OrderStatus>(),
            OrderStatus.CANCELLED to emptySet<OrderStatus>(),
        )

        fun canTransition(from: OrderStatus, to: OrderStatus) = to in ALLOWED.getValue(from)
    }
}
