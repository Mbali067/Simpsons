@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.ProductDetail
import com.simpsonsstore.shared.ui.GarmentMockup
import com.simpsonsstore.shared.ui.LoadView
import com.simpsonsstore.shared.ui.Swatch
import com.simpsonsstore.shared.ui.garmentKindOf
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import com.simpsonsstore.shared.util.rememberLoader

@Composable
fun ProductScreen(state: AppState, productId: Long) {
    val loader = rememberLoader(productId) { state.api.product(productId) }
    ScreenScaffold("Product", onBack = { state.pop() }) {
        LoadView(loader) { product -> ProductContent(state, product) }
    }
}

@Composable
private fun ProductContent(state: AppState, product: ProductDetail) {
    if (product.variants.isEmpty()) {
        Text("This item isn't available right now.", Modifier.padding(24.dp))
        return
    }
    var colorHex by remember { mutableStateOf(product.variants.first().colorHex) }
    val colors = product.variants.distinctBy { it.colorHex }
    val sizes = product.variants.filter { it.colorHex == colorHex }
    var variantId by remember { mutableStateOf(sizes.first().id) }
    val variant = sizes.firstOrNull { it.id == variantId } ?: sizes.first()
    var qty by remember { mutableStateOf(1) }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GarmentMockup(garmentKindOf(product.name, product.categoryName), hexColor(variant.colorHex), Modifier.fillMaxWidth())
        Text(product.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        product.description?.let { Text(it) }
        Text(formatMoney(variant.price), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)

        Text("Colour: ${variant.colorName}", fontWeight = FontWeight.Medium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(colors, key = { it.colorHex }) { c ->
                Swatch(hexColor(c.colorHex), selected = c.colorHex == colorHex, onClick = {
                    colorHex = c.colorHex
                    variantId = product.variants.first { it.colorHex == c.colorHex }.id
                })
            }
        }

        Text("Size", fontWeight = FontWeight.Medium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sizes, key = { it.id }) { s ->
                FilterChip(
                    selected = s.id == variant.id,
                    onClick = { variantId = s.id },
                    enabled = s.inStock,
                    label = { Text(s.sizeLabel) },
                )
            }
        }

        if (!variant.inStock) Text("Sold out in this size/colour", color = MaterialTheme.colorScheme.error)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { if (qty > 1) qty-- }) { Text("−") }
            Text("$qty", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { if (qty < 20) qty++ }) { Text("+") }
        }

        Button(
            onClick = {
                state.cart.add(CartLine(product, variant, qty))
                state.toast("Added to cart")
            },
            enabled = variant.inStock,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Add to cart") }

        if (product.customizable) {
            Button(
                onClick = { state.requireLogin { state.push(Screen.Designer(product.id, variant.id, null)) } },
                enabled = variant.inStock,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("✏️  Design your own") }
        }
    }
}
