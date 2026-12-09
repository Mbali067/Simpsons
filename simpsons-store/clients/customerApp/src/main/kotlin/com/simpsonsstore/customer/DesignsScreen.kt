@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.DesignResponse
import com.simpsonsstore.shared.ui.*
import com.simpsonsstore.shared.util.Load
import com.simpsonsstore.shared.util.attempt
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.hexColor
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.launch

/** The customer's saved designs: reopen one in the studio to keep editing, or delete it. */
@Composable
fun MyDesignsScreen(state: AppState) {
    val designs = rememberLoader { state.api.designs() }
    var busyId by remember { mutableStateOf<Long?>(null) }

    ScreenScaffold("My designs", onBack = { state.pop() }) {
        LoadView(designs) { list ->
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No saved designs yet.\nOpen a customisable product and tap “Design your own”.")
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(list, key = { it.id }) { d ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                DesignPreview(state, d)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(d.name, fontWeight = FontWeight.Bold)
                                    Text("${d.productName} · ${d.layers.size} layer(s)", style = MaterialTheme.typography.bodySmall)
                                    Text(formatMoney(d.price), fontWeight = FontWeight.Medium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            onClick = { state.push(Screen.Designer(d.productId, d.variantId, d.id)) },
                                            enabled = busyId == null,
                                        ) { Text("Edit") }
                                        TextButton(
                                            enabled = busyId == null,
                                            onClick = {
                                                busyId = d.id
                                                state.scope.launch {
                                                    attempt { state.api.deleteDesign(d.id) }
                                                        .onSuccess { designs.reload(); state.toast("Design deleted") }
                                                        .onFailure { state.toast(it.message ?: "Couldn't delete the design") }
                                                    busyId = null
                                                }
                                            },
                                        ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Small picture of the design on its garment (loads the product to know where the print areas are). */
@Composable
private fun DesignPreview(state: AppState, design: DesignResponse) {
    val product = rememberLoader(design.productId) { state.api.product(design.productId) }
    val loaded = product.state
    if (loaded is Load.Ready) {
        val p = loaded.value
        val area = p.printAreas.firstOrNull { it.id == design.layers.firstOrNull()?.printAreaId } ?: p.printAreas.firstOrNull()
        val colorHex = p.variants.firstOrNull { it.id == design.variantId }?.colorHex
        DesignCanvas(
            kind = garmentKindOf(p.name, p.categoryName),
            garmentColor = hexColor(colorHex, Color.LightGray),
            area = area,
            layers = design.layers.map { it.toLayerView() },
            baseUrl = state.api.serverUrl,
            modifier = Modifier.width(96.dp),
        )
    } else {
        Box(Modifier.width(96.dp).height(96.dp), contentAlignment = Alignment.Center) { Text("…") }
    }
}
