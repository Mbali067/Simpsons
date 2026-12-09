@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.*
import com.simpsonsstore.shared.ui.*
import com.simpsonsstore.shared.util.attempt
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import kotlinx.coroutines.launch

@Composable
fun CartScreen(state: AppState) {
    ScreenScaffold("Your cart", onBack = { state.pop() }) {
        if (state.cart.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Your cart is empty 🛒") }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(state.cart) { index, line -> CartRow(state, index, line) }
            }
            Surface(shadowElevation = 8.dp, color = Color.White) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Total", style = MaterialTheme.typography.labelMedium)
                        Text(
                            formatMoney(state.cart.sumOf { it.unitPrice * it.quantity }),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        )
                    }
                    Button(onClick = { state.requireLogin { state.push(Screen.Checkout) } }) { Text("Checkout") }
                }
            }
        }
    }
}

@Composable
private fun CartRow(state: AppState, index: Int, line: CartLine) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val design = line.design
            val area = design?.let { d -> line.product.printAreas.firstOrNull { it.id == d.layers.firstOrNull()?.printAreaId } }
            DesignCanvas(
                kind = garmentKindOf(line.product.name, line.product.categoryName),
                garmentColor = hexColor(line.variant.colorHex),
                area = area,
                layers = design?.layers?.map { it.toLayerView() }.orEmpty(),
                baseUrl = state.api.serverUrl,
                modifier = Modifier.width(96.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(line.product.name, fontWeight = FontWeight.Bold)
                Text("${line.variant.colorName} · ${line.variant.sizeLabel}", style = MaterialTheme.typography.bodySmall)
                if (design != null) Text("✏️ ${design.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                Text(formatMoney(line.unitPrice * line.quantity), fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (line.quantity > 1) state.cart[index] = line.copy(quantity = line.quantity - 1) }) { Text("−") }
                    Text("${line.quantity}", Modifier.padding(horizontal = 12.dp))
                    OutlinedButton(onClick = { if (line.quantity < 20) state.cart[index] = line.copy(quantity = line.quantity + 1) }) { Text("+") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { state.cart.removeAt(index) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

private val PHONE = Regex("^[0-9+()\\-\\s]{7,30}$")

@Composable
fun CheckoutScreen(state: AppState) {
    var name by remember { mutableStateOf(state.user?.fullName.orEmpty()) }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val total = state.cart.sumOf { it.unitPrice * it.quantity }

    ScreenScaffold("Checkout", onBack = { state.pop() }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Delivery details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(name, { name = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(address, { address = it }, label = { Text("Delivery address") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                phone, { phone = it }, label = { Text("Phone number") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider()
            state.cart.forEach { l ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${l.quantity} × ${l.product.name}${if (l.design != null) " (custom)" else ""}", Modifier.weight(1f))
                    Text(formatMoney(l.unitPrice * l.quantity))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", fontWeight = FontWeight.Bold)
                Text(formatMoney(total), fontWeight = FontWeight.Bold)
            }
            Text(
                "Payment isn't online yet: we'll confirm your order and arrange payment with you.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    busy = true; error = null
                    val request = CreateOrderRequest(
                        name.trim(), address.trim(), phone.trim(),
                        state.cart.map { OrderItemRequest(it.variant.id, it.design?.id, it.quantity) },
                    )
                    state.scope.launch {
                        attempt { state.api.createOrder(request) }
                            .onSuccess {
                                state.cart.clear()
                                state.goHome()
                                state.push(Screen.OrderDetail(it.id))
                                state.toast("Order placed. Thank you!")
                            }
                            .onFailure { error = it.message }
                        busy = false
                    }
                },
                enabled = !busy && name.isNotBlank() && address.isNotBlank() && PHONE.matches(phone.trim()) && state.cart.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Place order")
            }
        }
    }
}
