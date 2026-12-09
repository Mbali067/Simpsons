package com.simpsonsstore

import com.simpsonsstore.domain.OrderStatus.*
import com.simpsonsstore.service.OrderService
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OrderStatusTransitionTest {
    @Test
    fun `happy path moves forward one step at a time`() {
        assertTrue(OrderService.canTransition(PENDING, PAID))
        assertTrue(OrderService.canTransition(PAID, IN_PRODUCTION))
        assertTrue(OrderService.canTransition(IN_PRODUCTION, SHIPPED))
        assertTrue(OrderService.canTransition(SHIPPED, DELIVERED))
    }

    @Test
    fun `cannot skip steps or go backwards`() {
        assertFalse(OrderService.canTransition(PENDING, SHIPPED))
        assertFalse(OrderService.canTransition(PAID, PENDING))
        assertFalse(OrderService.canTransition(DELIVERED, SHIPPED))
    }

    @Test
    fun `cancelled and delivered are final, shipped orders cannot be cancelled`() {
        assertFalse(OrderService.canTransition(CANCELLED, PENDING))
        assertFalse(OrderService.canTransition(DELIVERED, CANCELLED))
        assertFalse(OrderService.canTransition(SHIPPED, CANCELLED))
    }
}
