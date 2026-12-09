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
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.launch

private val STATUSES = listOf("PENDING", "PAID", "IN_PRODUCTION", "SHIPPED", "DELIVERED", "CANCELLED")

/** Same flow the server enforces (the server has the final say). */
private val NEXT = mapOf(
    "PENDING" to listOf("PAID", "CANCELLED"),
    "PAID" to listOf("IN_PRODUCTION", "CANCELLED"),
    "IN_PRODUCTION" to listOf("SHIPPED", "CANCELLED"),
    "SHIPPED" to listOf("DELIVERED"),
)

private fun pretty(status: String) = status.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
fun OrdersPage(state: AdminState) {
    var status by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Long?>(null) }
    val list = rememberLoader(status) { state.api.adminOrders(status, 0, 100) }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(400.dp).fillMaxHeight()) {
            LazyRow(
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { FilterChip(selected = status == null, onClick = { status = null }, label = { Text("All") }) }
                items(STATUSES, key = { it }) { s ->
                    FilterChip(selected = status == s, onClick = { status = s }, label = { Text(pretty(s)) })
                }
            }
            LoadView(list) { page ->
                if (page.items.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No orders") }
                } else {
                    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(page.items, key = { it.id }) { o ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (o.id == selected) MaterialTheme.colorScheme.primaryContainer else Color.White
                                ),
                                modifier = Modifier.fillMaxWidth().clickable { selected = o.id },
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("#${o.id}  ${o.shippingName}", fontWeight = FontWeight.Bold)
                                        Text(formatMoney(o.total), fontWeight = FontWeight.Bold)
                                    }
                                    Text("${pretty(o.status)} · ${o.items.sumOf { it.quantity }} item(s) · ${o.createdAt.take(10)}", style = MaterialTheme.typography.bodySmall)
                                    if (o.items.any { it.design != null }) Text("✏️ Contains custom designs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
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
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Select an order") }
            } else {
                OrderDetail(state, id, onChanged = { list.reload() })
            }
        }
    }
}

@Composable
private fun OrderDetail(state: AdminState, id: Long, onChanged: () -> Unit) {
    val loader = rememberLoader(id) { state.api.adminOrder(id) }
    var busy by remember(id) { mutableStateOf(false) }

    LoadView(loader) { order ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Order #${order.id}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${pretty(order.status)} · placed ${order.createdAt.take(10)} · ${order.customerEmail.orEmpty()}")

            val next = NEXT[order.status].orEmpty()
            if (next.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    next.forEach { n ->
                        val cancel = n == "CANCELLED"
                        Button(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                state.scope.launch {
                                    state.guard { state.api.setOrderStatus(order.id, n) }?.let {
                                        loader.state = Load.Ready(it)
                                        onChanged()
                                    }
                                    busy = false
                                }
                            },
                            colors = if (cancel) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            else ButtonDefaults.buttonColors(),
                        ) { Text(if (cancel) "Cancel order" else "Mark ${pretty(n)}") }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Ship to", fontWeight = FontWeight.Bold)
                    Text("${order.shippingName}\n${order.shippingAddress}\n${order.shippingPhone}")
                }
            }

            order.items.forEach { item -> OrderItemCard(state, item) }

            Text("Total: ${formatMoney(order.total)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OrderItemCard(state: AdminState, item: OrderItemResponse) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${item.quantity} × ${item.productName}", fontWeight = FontWeight.Bold)
                Text(formatMoney(item.lineTotal), fontWeight = FontWeight.Bold)
            }
            Text("${item.sizeLabel} · ${item.colorName} · SKU ${item.sku}", style = MaterialTheme.typography.bodySmall)
            item.design?.let { DesignForProduction(state, item, it) }
        }
    }
}

/** What the print shop needs: each print area drawn on the garment, plus the exact layer details. */
@Composable
private fun DesignForProduction(state: AdminState, item: OrderItemResponse, design: DesignResponse) {
    val productLoader = rememberLoader(design.productId) { state.api.adminProduct(design.productId) }
    Text("✏️ Custom design: ${design.name}", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.secondary)

    val loaded = productLoader.state
    val product = (loaded as? Load.Ready)?.value

    design.layers.groupBy { it.printAreaId }.forEach { (areaId, layers) ->
        val area = product?.printAreas?.firstOrNull { it.id == areaId }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (product != null) {
                DesignCanvas(
                    kind = garmentKindOf(product.name, product.categoryName),
                    garmentColor = hexColor(product.variants.firstOrNull { it.sku == item.sku }?.colorHex, Color.LightGray),
                    area = area,
                    layers = layers.map { it.toLayerView() },
                    baseUrl = state.api.serverUrl,
                    modifier = Modifier.width(240.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(layers.first().printAreaName, fontWeight = FontWeight.Bold)
                layers.sortedBy { it.zIndex }.forEach { l ->
                    val what = when (l.layerType) {
                        "TEXT" -> "Text “${l.textContent}” · ${l.fontName} · ${l.colorHex}"
                        "GRAPHIC" -> "Graphic: ${l.assetName}"
                        else -> "Customer image: ${state.api.serverUrl}${l.imageUrl}"
                    }
                    Text(
                        "• $what\n   at ${pct(l.x)}, ${pct(l.y)} · size ${pct(l.width)} × ${pct(l.height)}" +
                            (if (l.rotation != 0.0) " · rotated ${l.rotation.toInt()}°" else ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

private fun pct(v: Double) = "${(v * 100).toInt()}%"
