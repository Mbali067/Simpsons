package com.simpsonsstore.service

import com.simpsonsstore.domain.DesignLayer
import com.simpsonsstore.domain.LayerType
import com.simpsonsstore.domain.ProductVariant
import com.simpsonsstore.dto.PriceLine
import com.simpsonsstore.dto.QuoteResponse
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Price of one garment = variant price
 *   + the surcharge of each print area that has at least one layer on it
 *   + the price of each graphic used
 *   + a flat fee per uploaded image.
 * Text is free. The server always recomputes this; prices sent by the app are never trusted.
 */
object PricingCalculator {

    fun variantPrice(variant: ProductVariant): BigDecimal =
        (variant.product.basePrice + variant.priceAdjustment).setScale(2, RoundingMode.HALF_UP)

    fun quote(variant: ProductVariant, layers: List<DesignLayer>, uploadedImageFee: BigDecimal): QuoteResponse {
        val lines = mutableListOf<PriceLine>()
        lines += PriceLine("${variant.product.name} (${variant.sizeLabel}, ${variant.colorName})", variantPrice(variant))

        layers.map { it.printArea }.distinctBy { it.id }
            .filter { it.extraPrice.signum() > 0 }
            .forEach { lines += PriceLine("Print area: ${it.name}", it.extraPrice) }

        layers.filter { it.layerType == LayerType.GRAPHIC }.forEach {
            val asset = it.asset
            if (asset != null && asset.price.signum() > 0) lines += PriceLine("Graphic: ${asset.name}", asset.price)
        }

        val imageCount = layers.count { it.layerType == LayerType.IMAGE }
        repeat(imageCount) { lines += PriceLine("Uploaded image", uploadedImageFee) }

        val total = lines.fold(BigDecimal.ZERO) { acc, l -> acc + l.amount }.setScale(2, RoundingMode.HALF_UP)
        return QuoteResponse(total, lines)
    }
}
