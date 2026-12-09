@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.admin

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.*
import com.simpsonsstore.shared.ui.*
import com.simpsonsstore.shared.util.Load
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import com.simpsonsstore.shared.util.parseMoney
import com.simpsonsstore.shared.util.rememberLoader
import com.simpsonsstore.shared.util.round2
import kotlinx.coroutines.launch

private const val NEW = -1L

/**
 * Products, variants (size/colour/stock) and print areas.
 * Employees can view everything and change stock; admins can change everything.
 */
@Composable
fun ProductsPage(state: AdminState) {
    var selected by remember { mutableStateOf<Long?>(null) }
    val list = rememberLoader { state.api.adminProducts(0, 200) }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(340.dp).fillMaxHeight()) {
            if (state.isAdmin) {
                Button(onClick = { selected = NEW }, modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text("+ New product") }
            }
            LoadView(list) { page ->
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(page.items, key = { it.id }) { p ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (p.id == selected) MaterialTheme.colorScheme.primaryContainer else Color.White),
                            modifier = Modifier.fillMaxWidth().clickable { selected = p.id },
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(p.name, fontWeight = FontWeight.Bold)
                                Text("${p.categoryName} · from ${formatMoney(p.basePrice)}" + if (p.customizable) " · ✏️" else "", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val id = selected
            if (id == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Select a product") }
            } else {
                ProductEditor(state, id, onListChanged = { list.reload() }, onCreated = { selected = it })
            }
        }
    }
}

@Composable
private fun ProductEditor(state: AdminState, id: Long, onListChanged: () -> Unit, onCreated: (Long) -> Unit) {
    val categories = rememberLoader { state.api.adminCategories() }
    val product = rememberLoader(id) { if (id == NEW) null else state.api.adminProduct(id) }

    LoadView(categories) { cats ->
        LoadView(product) { detail ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                ProductForm(state, detail, cats, onSaved = {
                    product.state = Load.Ready(it)
                    onListChanged()
                    if (detail == null) onCreated(it.id)
                })
                if (detail != null) {
                    VariantsSection(state, detail) { product.state = Load.Ready(it) }
                    PrintAreasSection(state, detail) { product.state = Load.Ready(it) }
                }
            }
        }
    }
}

@Composable
private fun ProductForm(state: AdminState, detail: ProductDetail?, cats: List<CategoryResponse>, onSaved: (ProductDetail) -> Unit) {
    val canEdit = state.isAdmin
    var name by remember(detail) { mutableStateOf(detail?.name.orEmpty()) }
    var description by remember(detail) { mutableStateOf(detail?.description.orEmpty()) }
    var price by remember(detail) { mutableStateOf(detail?.basePrice?.let { "%.2f".format(it) } ?: "") }
    var imageUrl by remember(detail) { mutableStateOf(detail?.imageUrl.orEmpty()) }
    var categoryId by remember(detail) { mutableStateOf(detail?.categoryId ?: cats.firstOrNull()?.id) }
    var customizable by remember(detail) { mutableStateOf(detail?.customizable ?: true) }
    var active by remember(detail) { mutableStateOf(detail?.active ?: true) }
    var busy by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(if (detail == null) "New product" else "Product #${detail.id}")
            Field("Name", name, { name = it }, Modifier.fillMaxWidth(), enabled = canEdit)
            Field("Description", description, { description = it }, Modifier.fillMaxWidth(), enabled = canEdit, singleLine = false)
            Field("Base price (R)", price, { price = it }, Modifier.width(220.dp), enabled = canEdit)
            Text("Category", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(cats, key = { it.id }) { c ->
                    FilterChip(selected = categoryId == c.id, onClick = { if (canEdit) categoryId = c.id }, label = { Text(c.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field("Image URL", imageUrl, { imageUrl = it }, Modifier.weight(1f), enabled = canEdit)
                OutlinedButton(enabled = canEdit, onClick = {
                    try {
                        pickImage()?.let { (bytes, mime) ->
                            state.scope.launch { state.guard { state.api.staffUploadImage(bytes, mime) }?.let { imageUrl = it.url } }
                        }
                    } catch (e: IllegalArgumentException) {
                        state.toast(e.message ?: "Can't use that file")
                    }
                }) { Text("Upload…") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Flag("Customers can design on it", customizable, { customizable = it }, canEdit)
                Flag("Visible in the shop", active, { active = it }, canEdit)
            }
            if (canEdit) {
                Button(
                    enabled = !busy && name.isNotBlank() && parseMoney(price) != null && categoryId != null,
                    onClick = {
                        busy = true
                        val req = ProductRequest(
                            categoryId = categoryId!!, name = name.trim(), description = description.trim().ifBlank { null },
                            basePrice = parseMoney(price)!!, imageUrl = imageUrl.trim().ifBlank { null },
                            customizable = customizable, active = active,
                        )
                        state.scope.launch {
                            state.guard { if (detail == null) state.api.createProduct(req) else state.api.updateProduct(detail.id, req) }
                                ?.let { onSaved(it); state.toast("Product saved") }
                            busy = false
                        }
                    },
                ) { Text("Save product") }
            } else {
                Text("Only admins can edit product details. You can change stock below.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun VariantsSection(state: AdminState, d: ProductDetail, onUpdated: (ProductDetail) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Sizes, colours & stock (${d.variants.size})")
            d.variants.forEach { v -> key(v.id) { VariantRow(state, d, v, onUpdated) } }
            if (state.isAdmin) {
                HorizontalDivider()
                AddVariantForm(state, d, onUpdated)
            }
        }
    }
}

@Composable
private fun VariantRow(state: AdminState, d: ProductDetail, v: VariantResponse, onUpdated: (ProductDetail) -> Unit) {
    val canEdit = state.isAdmin
    var stock by remember(v) { mutableStateOf((v.stockQty ?: 0).toString()) }
    var adj by remember(v) { mutableStateOf("%.2f".format(round2(v.price - d.basePrice))) }
    var active by remember(v) { mutableStateOf(v.active) }
    var busy by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Swatch(hexColor(v.colorHex), selected = false, onClick = {}, size = 24)
        Text("${v.colorName} · ${v.sizeLabel}", Modifier.width(210.dp), fontWeight = FontWeight.Medium)
        Text(v.sku, Modifier.width(150.dp), style = MaterialTheme.typography.bodySmall)
        Field("Stock", stock, { stock = it.filter(Char::isDigit).take(7) }, Modifier.width(110.dp))
        Field("Price +/−", adj, { adj = it }, Modifier.width(120.dp), enabled = canEdit)
        Flag("On sale", active, { active = it }, canEdit)
        Button(
            enabled = !busy && stock.isNotBlank() && (adj.replace(',', '.').toDoubleOrNull() != null),
            onClick = {
                busy = true
                state.scope.launch {
                    val qty = stock.toInt()
                    val result = state.guard {
                        if (canEdit) {
                            state.api.updateVariant(
                                d.id, v.id,
                                VariantRequest(v.sku, v.sizeLabel, v.colorName, v.colorHex, qty, round2(adj.replace(',', '.').toDouble()), active),
                            )
                        } else {
                            state.api.setStock(d.id, v.id, qty)
                        }
                    }
                    result?.let { onUpdated(it); state.toast("Saved") }
                    busy = false
                }
            },
        ) { Text("Save") }
    }
}

@Composable
private fun AddVariantForm(state: AdminState, d: ProductDetail, onUpdated: (ProductDetail) -> Unit) {
    var sku by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("") }
    var colorName by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf("#FED90F") }
    var stock by remember { mutableStateOf("0") }
    var adj by remember { mutableStateOf("0") }
    var busy by remember { mutableStateOf(false) }
    val hexOk = Regex("^#[0-9A-Fa-f]{6}$").matches(colorHex)

    Text("Add a size/colour", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field("SKU", sku, { sku = it }, Modifier.width(170.dp))
        Field("Size", size, { size = it }, Modifier.width(90.dp))
        Field("Colour name", colorName, { colorName = it }, Modifier.width(150.dp))
        Field("Hex", colorHex, { colorHex = it }, Modifier.width(110.dp))
        Swatch(hexColor(colorHex), selected = false, onClick = {}, size = 24)
        Field("Stock", stock, { stock = it.filter(Char::isDigit).take(7) }, Modifier.width(90.dp))
        Field("Price +/−", adj, { adj = it }, Modifier.width(100.dp))
        Button(
            enabled = !busy && sku.isNotBlank() && size.isNotBlank() && colorName.isNotBlank() && hexOk && stock.isNotBlank() && adj.replace(',', '.').toDoubleOrNull() != null,
            onClick = {
                busy = true
                state.scope.launch {
                    state.guard {
                        state.api.addVariant(
                            d.id,
                            VariantRequest(sku.trim(), size.trim(), colorName.trim(), colorHex.uppercase(), stock.toInt(), round2(adj.replace(',', '.').toDouble())),
                        )
                    }?.let { onUpdated(it); sku = ""; state.toast("Variant added") }
                    busy = false
                }
            },
        ) { Text("Add") }
    }
}

@Composable
private fun PrintAreasSection(state: AdminState, d: ProductDetail, onUpdated: (ProductDetail) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Print areas (where customers can place designs)")
            Text(
                "Positions are percentages (0–100) of the garment picture: left, top, width, height.",
                style = MaterialTheme.typography.bodySmall,
            )
            d.printAreas.forEach { a -> key(a.id) { PrintAreaRow(state, d, a, onUpdated) } }
            if (state.isAdmin) {
                HorizontalDivider()
                PrintAreaRow(state, d, null, onUpdated)
            }
        }
    }
}

/** An existing print area (edit/delete) or, when [area] is null, the "add new" row. */
@Composable
private fun PrintAreaRow(state: AdminState, d: ProductDetail, area: PrintAreaResponse?, onUpdated: (ProductDetail) -> Unit) {
    val canEdit = state.isAdmin
    fun pctText(v: Double?) = v?.let { (it * 100).toInt().toString() } ?: ""
    var name by remember(area) { mutableStateOf(area?.name.orEmpty()) }
    var x by remember(area) { mutableStateOf(pctText(area?.xPct)) }
    var y by remember(area) { mutableStateOf(pctText(area?.yPct)) }
    var w by remember(area) { mutableStateOf(pctText(area?.widthPct)) }
    var h by remember(area) { mutableStateOf(pctText(area?.heightPct)) }
    var extra by remember(area) { mutableStateOf(area?.let { "%.2f".format(it.extraPrice) } ?: "0") }
    var busy by remember { mutableStateOf(false) }

    fun pct(s: String) = s.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }?.div(100.0)
    val valid = name.isNotBlank() && pct(x) != null && pct(y) != null && pct(w) != null && pct(h) != null && parseMoney(extra) != null

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (area != null) {
            DesignCanvas(garmentKindOf(d.name, d.categoryName), Simpsons.Yellow, area, emptyList(), state.api.serverUrl, Modifier.width(110.dp), onSelect = {})
        }
        Field("Name", name, { name = it }, Modifier.width(150.dp), enabled = canEdit)
        Field("Left %", x, { x = it }, Modifier.width(80.dp), enabled = canEdit)
        Field("Top %", y, { y = it }, Modifier.width(80.dp), enabled = canEdit)
        Field("Width %", w, { w = it }, Modifier.width(85.dp), enabled = canEdit)
        Field("Height %", h, { h = it }, Modifier.width(85.dp), enabled = canEdit)
        Field("Extra price", extra, { extra = it }, Modifier.width(100.dp), enabled = canEdit)
        if (canEdit) {
            Button(
                enabled = !busy && valid,
                onClick = {
                    busy = true
                    val req = PrintAreaRequest(name.trim(), pct(x)!!, pct(y)!!, pct(w)!!, pct(h)!!, parseMoney(extra)!!)
                    state.scope.launch {
                        state.guard { if (area == null) state.api.addPrintArea(d.id, req) else state.api.updatePrintArea(d.id, area.id, req) }
                            ?.let { onUpdated(it); state.toast("Saved") }
                        busy = false
                    }
                },
            ) { Text(if (area == null) "Add" else "Save") }
            if (area != null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        state.scope.launch {
                            state.guard { state.api.deletePrintArea(d.id, area.id) }?.let { onUpdated(it); state.toast("Removed") }
                            busy = false
                        }
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
