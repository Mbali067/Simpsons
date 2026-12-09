@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.simpsonsstore.shared.util.attempt
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.launch

private fun statusLabel(status: String) = when (status) {
    "PENDING" -> "⏳ Waiting for confirmation"
    "PAID" -> "✅ Paid"
    "IN_PRODUCTION" -> "🧵 Being made"
    "SHIPPED" -> "🚚 On its way"
    "DELIVERED" -> "📦 Delivered"
    "CANCELLED" -> "❌ Cancelled"
    else -> status
}

@Composable
fun OrdersScreen(state: AppState) {
    val orders = rememberLoader { state.api.orders() }
    ScreenScaffold("My orders", onBack = { state.pop() }) {
        LoadView(orders) { list ->
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No orders yet") }
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(list, key = { it.id }) { o ->
                        Card(
                            onClick = { state.push(Screen.OrderDetail(o.id)) },
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Order #${o.id}", fontWeight = FontWeight.Bold)
                                    Text(formatMoney(o.total), fontWeight = FontWeight.Bold)
                                }
                                Text(statusLabel(o.status))
                                Text(
                                    "${o.items.sumOf { it.quantity }} item(s) · ${o.createdAt.take(10)}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderDetailScreen(state: AppState, id: Long) {
    val loader = rememberLoader(id) { state.api.order(id) }
    var busy by remember { mutableStateOf(false) }

    ScreenScaffold("Order #$id", onBack = { state.pop() }) {
        LoadView(loader) { order ->
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(statusLabel(order.status), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Placed ${order.createdAt.take(10)}", style = MaterialTheme.typography.bodySmall)

                order.items.forEach { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.quantity} × ${item.productName}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(formatMoney(item.lineTotal))
                            }
                            Text("${item.colorName} · ${item.sizeLabel}", style = MaterialTheme.typography.bodySmall)
                            item.design?.let { DesignThumb(state, it) }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total", fontWeight = FontWeight.Bold)
                    Text(formatMoney(order.total), fontWeight = FontWeight.Bold)
                }
                HorizontalDivider()
                Text("Delivering to", fontWeight = FontWeight.Bold)
                Text("${order.shippingName}\n${order.shippingAddress}\n${order.shippingPhone}")

                if (order.status == "PENDING") {
                    OutlinedButton(
                        onClick = {
                            busy = true
                            state.scope.launch {
                                attempt { state.api.cancelOrder(order.id) }
                                    .onSuccess { loader.state = Load.Ready(it); state.toast("Order cancelled") }
                                    .onFailure { state.toast(it.message ?: "Couldn't cancel") }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Cancel order", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

/** Small preview of a custom design, using the product's print areas to place the layers. */
@Composable
private fun DesignThumb(state: AppState, design: DesignResponse) {
    val product = rememberLoader(design.productId) { state.api.product(design.productId) }
    Text("✏️ ${design.name}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodyMedium)
    val loaded = product.state
    if (loaded is Load.Ready) {
        val p = loaded.value
        val area = p.printAreas.firstOrNull { it.id == design.layers.firstOrNull()?.printAreaId }
        val colorHex = p.variants.firstOrNull { it.id == design.variantId }?.colorHex
        DesignCanvas(
            kind = garmentKindOf(p.name, p.categoryName),
            garmentColor = hexColor(colorHex, Color.LightGray),
            area = area,
            layers = design.layers.map { it.toLayerView() },
            baseUrl = state.api.serverUrl,
            modifier = Modifier.width(180.dp),
        )
    }
}
