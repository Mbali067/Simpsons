package com.simpsonsstore.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.simpsonsstore.shared.model.LayerResponse
import com.simpsonsstore.shared.model.PrintAreaResponse
import com.simpsonsstore.shared.util.hexColor

enum class GarmentKind { TEE, HOODIE, CAP }

fun garmentKindOf(vararg names: String?): GarmentKind {
    val n = names.filterNotNull().joinToString(" ").lowercase()
    return when {
        "hood" in n -> GarmentKind.HOODIE
        "cap" in n || "hat" in n -> GarmentKind.CAP
        else -> GarmentKind.TEE
    }
}

private fun Color.shade(f: Float) = Color(red * f, green * f, blue * f, alpha)

/**
 * A drawn garment silhouette in any colour. Print-area coordinates from the backend
 * (fractions 0..1 of this square) line up with it, so no photo files are needed.
 */
@Composable
fun GarmentMockup(kind: GarmentKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        val w = size.width
        val h = size.height
        val outline = Color(0x44000000)
        fun p(x: Float, y: Float) = Offset(x * w, y * h)

        when (kind) {
            GarmentKind.TEE, GarmentKind.HOODIE -> {
                if (kind == GarmentKind.HOODIE) {
                    drawOval(color.shade(0.85f), topLeft = p(0.30f, 0.02f), size = Size(0.40f * w, 0.30f * h))
                }
                val body = Path().apply {
                    moveTo(0.34f * w, 0.10f * h)
                    lineTo(0.08f * w, 0.24f * h)
                    lineTo(0.16f * w, 0.42f * h)
                    lineTo(0.27f * w, 0.36f * h)
                    lineTo(0.27f * w, 0.92f * h)
                    lineTo(0.73f * w, 0.92f * h)
                    lineTo(0.73f * w, 0.36f * h)
                    lineTo(0.84f * w, 0.42f * h)
                    lineTo(0.92f * w, 0.24f * h)
                    lineTo(0.66f * w, 0.10f * h)
                    quadraticBezierTo(0.50f * w, 0.24f * h, 0.34f * w, 0.10f * h)
                    close()
                }
                drawPath(body, color)
                drawPath(body, outline, style = Stroke(width = 2f))
                if (kind == GarmentKind.HOODIE) {
                    drawRoundRect(
                        color.shade(0.9f), topLeft = p(0.36f, 0.70f), size = Size(0.28f * w, 0.16f * h),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }
            GarmentKind.CAP -> {
                drawArc(
                    color = color, startAngle = 180f, sweepAngle = 180f, useCenter = true,
                    topLeft = p(0.20f, 0.15f), size = Size(0.60f * w, 0.80f * h),
                )
                drawRoundRect(
                    color.shade(0.85f), topLeft = p(0.14f, 0.53f), size = Size(0.72f * w, 0.10f * h),
                    cornerRadius = CornerRadius(20f, 20f),
                )
            }
        }
    }
}

/** One layer of a design, in the form the canvas draws. Positions are fractions (0..1) of the print area. */
data class LayerView(
    val key: Any,
    val printAreaId: Long,
    val type: String,           // TEXT | GRAPHIC | IMAGE
    val text: String? = null,
    val fontName: String? = null,
    val colorHex: String? = null,
    val imageUrl: String? = null,
    val assetName: String? = null,
    val assetUrl: String? = null,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Double = 0.0,
    val zIndex: Int = 0,
)

/**
 * Garment + the chosen print area + its layers. Used read-only for previews (cart, orders, staff view)
 * and interactive in the designer (pass [onSelect] / [onMove]).
 */
@Composable
fun DesignCanvas(
    kind: GarmentKind,
    garmentColor: Color,
    area: PrintAreaResponse?,
    layers: List<LayerView>,
    baseUrl: String,
    modifier: Modifier = Modifier,
    selectedKey: Any? = null,
    onSelect: ((Any?) -> Unit)? = null,
    onMove: ((key: Any, dx: Double, dy: Double) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val density = LocalDensity.current
        GarmentMockup(kind, garmentColor, Modifier.fillMaxSize())

        if (area != null) {
            val areaW = maxWidth * area.widthPct.toFloat()
            val areaH = maxHeight * area.heightPct.toFloat()
            val areaWpx = with(density) { areaW.toPx() }
            val areaHpx = with(density) { areaH.toPx() }
            val select by rememberUpdatedState(onSelect)
            val move by rememberUpdatedState(onMove)

            Box(
                Modifier
                    .offset(maxWidth * area.xPct.toFloat(), maxHeight * area.yPct.toFloat())
                    .size(areaW, areaH)
                    .then(
                        if (onSelect != null) {
                            Modifier
                                .drawBehind {
                                    drawRect(
                                        Color(0xAA1F75FE),
                                        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                                    )
                                }
                                .pointerInput(Unit) { detectTapGestures { select?.invoke(null) } }
                        } else Modifier
                    )
            ) {
                layers.filter { it.printAreaId == area.id }.sortedBy { it.zIndex }.forEach { l ->
                    key(l.key) {
                        val lw = areaW * l.width.toFloat()
                        val lh = areaH * l.height.toFloat()
                        Box(
                            Modifier
                                .offset(areaW * l.x.toFloat(), areaH * l.y.toFloat())
                                .size(lw, lh)
                                .then(
                                    if (onSelect != null) {
                                        Modifier
                                            .pointerInput(l.key) { detectTapGestures { select?.invoke(l.key) } }
                                            .pointerInput(l.key, areaWpx, areaHpx) {
                                                detectDragGestures(onDragStart = { select?.invoke(l.key) }) { change, drag ->
                                                    change.consume()
                                                    move?.invoke(l.key, (drag.x / areaWpx).toDouble(), (drag.y / areaHpx).toDouble())
                                                }
                                            }
                                    } else Modifier
                                )
                                .graphicsLayer { rotationZ = l.rotation.toFloat() }
                                .then(if (selectedKey != null && selectedKey == l.key) Modifier.border(2.dp, Simpsons.Blue) else Modifier)
                        ) {
                            LayerContent(l, lw.value, lh.value, baseUrl)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayerContent(l: LayerView, widthDp: Float, heightDp: Float, baseUrl: String) {
    when (l.type) {
        "TEXT" -> {
            val (family, weight, style) = fontFor(l.fontName)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = l.text.orEmpty(),
                    color = hexColor(l.colorHex, Simpsons.Brown),
                    fontSize = (heightDp * 0.7f).coerceAtLeast(6f).sp,
                    fontFamily = family,
                    fontWeight = weight,
                    fontStyle = style,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        "GRAPHIC" -> {
            var failed by remember(l.assetUrl) { mutableStateOf(true) }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (failed) {
                    // The sample graphics point at placeholder files, so show an emoji until a real image loads.
                    Text(
                        assetEmoji(l.assetName),
                        fontSize = (minOf(widthDp, heightDp) * 0.75f).sp,
                    )
                }
                if (!l.assetUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = fullUrl(baseUrl, l.assetUrl),
                        contentDescription = l.assetName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        onSuccess = { failed = false },
                        onError = { failed = true },
                    )
                }
            }
        }
        "IMAGE" -> AsyncImage(
            model = fullUrl(baseUrl, l.imageUrl),
            contentDescription = "Uploaded image",
            modifier = Modifier.fillMaxSize().background(Color.Transparent),
            contentScale = ContentScale.Fit,
        )
    }
}

fun fullUrl(baseUrl: String, path: String?): String? = when {
    path.isNullOrBlank() -> null
    path.startsWith("http") -> path
    else -> baseUrl.trimEnd('/') + path
}

fun assetEmoji(name: String?): String {
    val n = name.orEmpty().lowercase()
    return when {
        "donut" in n -> "🍩"
        "bolt" in n || "lightning" in n -> "⚡"
        "cloud" in n -> "☁️"
        "shades" in n || "cool" in n -> "😎"
        "skate" in n -> "🛹"
        "couch" in n -> "🛋️"
        else -> "⭐"
    }
}

/** Approximate previews of the cartoon fonts using built-in font families (real font files can be bundled later). */
private fun fontFor(name: String?): Triple<FontFamily, FontWeight, FontStyle> = when (name) {
    "Bangers" -> Triple(FontFamily.SansSerif, FontWeight.ExtraBold, FontStyle.Italic)
    "Luckiest Guy" -> Triple(FontFamily.Default, FontWeight.Black, FontStyle.Normal)
    "Permanent Marker" -> Triple(FontFamily.Cursive, FontWeight.Bold, FontStyle.Normal)
    else -> Triple(FontFamily.SansSerif, FontWeight.Medium, FontStyle.Normal)   // Fredoka and anything else
}

fun LayerResponse.toLayerView() = LayerView(
    key = id, printAreaId = printAreaId, type = layerType, text = textContent, fontName = fontName, colorHex = colorHex,
    imageUrl = imageUrl, assetName = assetName, assetUrl = assetUrl, x = x, y = y, width = width, height = height,
    rotation = rotation, zIndex = zIndex,
)
