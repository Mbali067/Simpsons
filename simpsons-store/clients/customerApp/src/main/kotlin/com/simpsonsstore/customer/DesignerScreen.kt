@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.*
import com.simpsonsstore.shared.ui.*
import com.simpsonsstore.shared.util.attempt
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private var uidCounter = 1L
private fun nextUid() = uidCounter++

/** One layer while the customer is editing. Position and size are fractions (0..1) of the print area. */
private data class LayerState(
    val uid: Long,
    val printAreaId: Long,
    val type: String,                 // TEXT | GRAPHIC | IMAGE
    val assetId: Long? = null,
    val assetName: String? = null,
    val assetUrl: String? = null,
    val text: String? = null,
    val font: String? = null,
    val color: String? = null,
    val imageUrl: String? = null,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val rotation: Double = 0.0,
    val z: Int = 0,
)

private fun LayerState.toView() = LayerView(
    key = uid, printAreaId = printAreaId, type = type, text = text, fontName = font, colorHex = color,
    imageUrl = imageUrl, assetName = assetName, assetUrl = assetUrl, x = x, y = y, width = w, height = h,
    rotation = rotation, zIndex = z,
)

private fun LayerState.toRequest() = LayerRequest(
    printAreaId = printAreaId, layerType = type, assetId = assetId, textContent = text?.trim(), fontName = font,
    colorHex = color, imageUrl = imageUrl, x = x, y = y, width = w, height = h, rotation = rotation, zIndex = z,
)

private fun LayerResponse.toState() = LayerState(
    nextUid(), printAreaId, layerType, assetId, assetName, assetUrl, textContent, fontName, colorHex, imageUrl,
    x, y, width, height, rotation, zIndex,
)

/** Scales a layer around its top-left corner, keeping its proportions and keeping it inside the print area. */
private fun resize(l: LayerState, newWidth: Double): LayerState {
    val ratio = l.h / l.w
    var w = newWidth.coerceIn(0.05, 1.0)
    var h = w * ratio
    if (h > 1.0) {
        h = 1.0
        w = h / ratio
    }
    return l.copy(w = w, h = h, x = l.x.coerceIn(0.0, 1.0 - w), y = l.y.coerceIn(0.0, 1.0 - h))
}

private val TEXT_COLORS = listOf("#3B2A1A", "#000000", "#FFFFFF", "#FED90F", "#1F75FE", "#F9703E", "#E53935", "#43A047", "#8E24AA", "#F4A6C8")

@Composable
fun DesignerScreen(state: AppState, productId: Long, variantId: Long?, designId: Long?) {
    val data = rememberLoader(productId, designId) {
        val product = state.api.product(productId)
        val design = designId?.let { state.api.design(it) }
        product to design
    }
    val assets = rememberLoader { state.api.designAssets(null) }

    ScreenScaffold("Design studio", onBack = { state.pop() }) {
        LoadView(data) { (product, existing) ->
            LoadView(assets) { all -> DesignerContent(state, product, existing, all, variantId) }
        }
    }
}

@Composable
private fun DesignerContent(
    state: AppState,
    product: ProductDetail,
    existing: DesignResponse?,
    allAssets: List<DesignAssetResponse>,
    initialVariantId: Long?,
) {
    if (product.variants.isEmpty() || product.printAreas.isEmpty()) {
        Text("This product can't be customised yet.", Modifier.padding(24.dp))
        return
    }

    val fonts = remember(allAssets) { allAssets.filter { it.type == "FONT" } }
    val graphics = remember(allAssets) { allAssets.filter { it.type == "GRAPHIC" } }

    var variant by remember {
        mutableStateOf(product.variants.firstOrNull { it.id == (existing?.variantId ?: initialVariantId) } ?: product.variants.first())
    }
    val layers = remember { mutableStateListOf<LayerState>().apply { existing?.layers?.forEach { add(it.toState()) } } }
    var areaId by remember { mutableStateOf(existing?.layers?.firstOrNull()?.printAreaId ?: product.printAreas.first().id) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var name by remember { mutableStateOf(existing?.name ?: "My design") }
    var savedId by remember { mutableStateOf(existing?.id) }
    var quote by remember { mutableStateOf<QuoteResponse?>(null) }
    var quoteError by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showGraphics by remember { mutableStateOf(false) }
    var showBreakdown by remember { mutableStateOf(false) }

    val area = product.printAreas.firstOrNull { it.id == areaId } ?: product.printAreas.first()
    val context = LocalContext.current

    fun update(uid: Long, f: (LayerState) -> LayerState) {
        val i = layers.indexOfFirst { it.uid == uid }
        if (i >= 0) layers[i] = f(layers[i])
    }

    fun addLayer(base: LayerState) {
        if (layers.size >= 30) {
            state.toast("A design can have at most 30 layers")
            return
        }
        val l = base.copy(z = (layers.maxOfOrNull { it.z } ?: -1) + 1)
        layers.add(l)
        selected = l.uid
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            state.scope.launch {
                attempt {
                    val (bytes, mime) = withContext(Dispatchers.IO) { readAndShrink(context, uri) }
                    state.api.uploadImage(bytes, mime)
                }.onSuccess {
                    addLayer(LayerState(nextUid(), area.id, "IMAGE", imageUrl = it.url, x = 0.25, y = 0.25, w = 0.5, h = 0.5))
                }.onFailure {
                    state.toast(it.message ?: "Upload failed")
                }
                busy = false
            }
        }
    }

    // Layers with empty text are ignored until the customer types something.
    val validLayers = layers.filter { it.type != "TEXT" || !it.text.isNullOrBlank() }
    val request = DesignRequest(product.id, variant.id, name.trim().ifBlank { "My design" }, null, validLayers.map { it.toRequest() })

    // Live price from the server, a moment after the customer stops changing things.
    LaunchedEffect(request) {
        delay(400)
        attempt { state.api.quoteDesign(request) }
            .onSuccess { quote = it; quoteError = null }
            .onFailure { quoteError = it.message }
    }

    fun save(addToCart: Boolean) {
        busy = true
        state.scope.launch {
            attempt {
                val id = savedId
                if (id == null) state.api.createDesign(request) else state.api.updateDesign(id, request)
            }.onSuccess { d ->
                savedId = d.id
                if (addToCart) {
                    state.cart.add(CartLine(product, variant, 1, d))
                    state.pop()
                    state.toast("Added to cart")
                } else {
                    state.toast("Design saved")
                }
            }.onFailure { state.toast(it.message ?: "Couldn't save the design") }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DesignCanvas(
                kind = garmentKindOf(product.name, product.categoryName),
                garmentColor = hexColor(variant.colorHex),
                area = area,
                layers = layers.map { it.toView() },
                baseUrl = state.api.serverUrl,
                modifier = Modifier.fillMaxWidth(),
                selectedKey = selected,
                onSelect = { selected = it as? Long },
                onMove = { key, dx, dy ->
                    update(key as Long) { l ->
                        l.copy(x = (l.x + dx).coerceIn(0.0, 1.0 - l.w), y = (l.y + dy).coerceIn(0.0, 1.0 - l.h))
                    }
                },
            )
            Text(
                "Drag a layer to move it. Tap empty space to deselect.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
            )

            // Where on the garment
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(product.printAreas, key = { it.id }) { a ->
                    val label = a.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() } +
                        if (a.extraPrice > 0) "  +${formatMoney(a.extraPrice)}" else ""
                    FilterChip(selected = a.id == area.id, onClick = { areaId = a.id; selected = null }, label = { Text(label) })
                }
            }

            // Add things
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        addLayer(
                            LayerState(
                                nextUid(), area.id, "TEXT", text = "Hello!", font = fonts.firstOrNull()?.name ?: "Fredoka",
                                color = "#3B2A1A", x = 0.1, y = 0.4, w = 0.8, h = 0.2,
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Aa Text") }
                Button(onClick = { showGraphics = true }, enabled = graphics.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("🎨 Graphic") }
                Button(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("📷 Photo") }
            }

            // Edit the selected layer
            val sel = layers.firstOrNull { it.uid == selected && it.printAreaId == area.id }
            if (sel != null) {
                LayerEditor(
                    sel = sel,
                    fonts = fonts,
                    onChange = { f -> update(sel.uid, f) },
                    onDelete = { layers.removeAll { it.uid == sel.uid }; selected = null },
                    onToFront = { update(sel.uid) { it.copy(z = (layers.maxOfOrNull { l -> l.z } ?: 0) + 1) } },
                    onToBack = {
                        for (i in layers.indices) layers[i] = layers[i].copy(z = layers[i].z + 1)
                        update(sel.uid) { it.copy(z = 0) }
                    },
                )
            }

            HorizontalDivider()

            // Garment colour and size
            Text("Garment colour: ${variant.colorName}", fontWeight = FontWeight.Medium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(product.variants.distinctBy { it.colorHex }, key = { it.colorHex }) { c ->
                    Swatch(hexColor(c.colorHex), selected = c.colorHex == variant.colorHex, onClick = {
                        variant = product.variants.firstOrNull { it.colorHex == c.colorHex && it.sizeLabel == variant.sizeLabel }
                            ?: product.variants.first { it.colorHex == c.colorHex }
                    })
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(product.variants.filter { it.colorHex == variant.colorHex }, key = { it.id }) { s ->
                    FilterChip(selected = s.id == variant.id, onClick = { variant = s }, enabled = s.inStock, label = { Text(s.sizeLabel) })
                }
            }

            OutlinedTextField(
                value = name, onValueChange = { name = it.take(100) }, label = { Text("Design name") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }

        // Price + actions
        Surface(shadowElevation = 8.dp, color = Color.White) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showBreakdown) {
                    quote?.breakdown?.forEach { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(line.label, style = MaterialTheme.typography.bodySmall)
                            Text(formatMoney(line.amount), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                quoteError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { showBreakdown = !showBreakdown }) {
                        Text(formatMoney(quote?.unitPrice ?: variant.price), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (showBreakdown) "Hide price details" else "Price details", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    OutlinedButton(onClick = { save(false) }, enabled = !busy && validLayers.isNotEmpty()) { Text("Save") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { save(true) }, enabled = !busy && validLayers.isNotEmpty() && variant.inStock) { Text("Add to cart") }
                }
            }
        }
    }

    if (showGraphics) {
        AlertDialog(
            onDismissRequest = { showGraphics = false },
            confirmButton = { TextButton(onClick = { showGraphics = false }) { Text("Close") } },
            title = { Text("Pick a graphic") },
            text = {
                LazyColumn {
                    items(graphics, key = { it.id }) { g ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                showGraphics = false
                                addLayer(
                                    LayerState(
                                        nextUid(), area.id, "GRAPHIC", assetId = g.id, assetName = g.name, assetUrl = g.url,
                                        x = 0.3, y = 0.3, w = 0.4, h = 0.4,
                                    )
                                )
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(assetEmoji(g.name), style = MaterialTheme.typography.headlineSmall)
                            Text(g.name, Modifier.weight(1f))
                            Text(if (g.price > 0) "+${formatMoney(g.price)}" else "Free", color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun LayerEditor(
    sel: LayerState,
    fonts: List<DesignAssetResponse>,
    onChange: ((LayerState) -> LayerState) -> Unit,
    onDelete: () -> Unit,
    onToFront: () -> Unit,
    onToBack: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when (sel.type) { "TEXT" -> "Text"; "GRAPHIC" -> sel.assetName ?: "Graphic"; else -> "Your photo" },
                fontWeight = FontWeight.Bold,
            )

            if (sel.type == "TEXT") {
                OutlinedTextField(
                    value = sel.text.orEmpty(),
                    onValueChange = { v -> onChange { it.copy(text = v.take(100)) } },
                    label = { Text("Your text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(fonts, key = { it.id }) { f ->
                        FilterChip(selected = sel.font == f.name, onClick = { onChange { it.copy(font = f.name) } }, label = { Text(f.name) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TEXT_COLORS, key = { it }) { c ->
                        Swatch(hexColor(c), selected = sel.color.equals(c, ignoreCase = true), onClick = { onChange { it.copy(color = c) } }, size = 30)
                    }
                }
            }

            Text("Size", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = sel.w.toFloat(),
                onValueChange = { v -> onChange { resize(it, v.toDouble()) } },
                valueRange = 0.05f..1f,
            )
            Text("Rotation", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = sel.rotation.toFloat(),
                onValueChange = { v -> onChange { it.copy(rotation = v.toDouble()) } },
                valueRange = -180f..180f,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToFront) { Text("Bring forward") }
                OutlinedButton(onClick = onToBack) { Text("Send back") }
                TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
