package com.simpsonsstore

import com.simpsonsstore.domain.*
import com.simpsonsstore.service.PricingCalculator
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals

class PricingCalculatorTest {
    private val fee = BigDecimal("25.00")
    private val category = Category("T-Shirts", "t-shirts", id = 1)
    private val product = Product(category, "Tee", null, BigDecimal("249.00"), customizable = true, id = 1)
    private val variant = ProductVariant(product, "TEE-BLU-XL", "XL", "Blue", "#1F75FE", 5, BigDecimal("20.00"), id = 1)
    private val front = PrintArea(product, "FRONT", 0.2, 0.2, 0.5, 0.5, BigDecimal.ZERO, id = 1)
    private val back = PrintArea(product, "BACK", 0.2, 0.2, 0.5, 0.5, BigDecimal("50.00"), id = 2)
    private val donut = DesignAsset("Donut", AssetType.GRAPHIC, "/x.png", BigDecimal("15.00"), id = 1)
    private val design = CustomDesign(User("a@b.co", "h", "A", id = 1), product, variant, "d", id = 1)

    private fun layer(area: PrintArea, type: LayerType, asset: DesignAsset? = null) =
        DesignLayer(design, area, type, asset, x = 0.0, y = 0.0, width = 0.5, height = 0.5)

    @Test
    fun `plain garment costs base price plus size adjustment`() {
        val q = PricingCalculator.quote(variant, emptyList(), fee)
        assertEquals(BigDecimal("269.00"), q.unitPrice)
        assertEquals(1, q.breakdown.size)
    }

    @Test
    fun `print areas graphics and images are added, text is free`() {
        val layers = listOf(
            layer(front, LayerType.TEXT),
            layer(back, LayerType.GRAPHIC, donut),
            layer(front, LayerType.IMAGE),
            layer(front, LayerType.IMAGE),
        )
        val q = PricingCalculator.quote(variant, layers, fee)
        // 269 + back area 50 + donut 15 + two images 50
        assertEquals(BigDecimal("384.00"), q.unitPrice)
        assertEquals(5, q.breakdown.size)
    }

    @Test
    fun `a print area surcharge is charged once however many layers use it`() {
        val layers = listOf(layer(back, LayerType.TEXT), layer(back, LayerType.TEXT), layer(back, LayerType.TEXT))
        assertEquals(BigDecimal("319.00"), PricingCalculator.quote(variant, layers, fee).unitPrice)
    }
}
