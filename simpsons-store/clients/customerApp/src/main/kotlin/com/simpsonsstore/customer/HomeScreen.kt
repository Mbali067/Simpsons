@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simpsonsstore.shared.model.ProductSummary
import com.simpsonsstore.shared.ui.GarmentMockup
import com.simpsonsstore.shared.ui.LoadView
import com.simpsonsstore.shared.ui.Simpsons
import com.simpsonsstore.shared.ui.garmentKindOf
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(state: AppState) {
    var query by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    val categories = rememberLoader { state.api.categories() }
    val products = rememberLoader(query, categoryId) {
        delay(250)   // wait for the customer to stop typing
        state.api.products(categoryId, query, 0, 60)
    }

    Column(Modifier.fillMaxSize()) {
        HomeHeader(state)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search clothes…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        )
        LoadView(categories, Modifier.fillMaxWidth()) { list ->
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = categoryId == null, onClick = { categoryId = null }, label = { Text("All") }) }
                items(list, key = { it.id }) { c ->
                    FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.name) })
                }
            }
        }
        LoadView(products) { page ->
            if (page.items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nothing here yet 🍩") }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(page.items, key = { it.id }) { p -> ProductCard(p) { state.push(Screen.Product(p.id)) } }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(state: AppState) {
    var menu by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.primary, shadowElevation = 4.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Springfield Threads",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { state.push(Screen.Cart) }) {
                Text("🛒 ${state.cart.sumOf { it.quantity }}", color = MaterialTheme.colorScheme.onPrimary)
            }
            if (state.user == null) {
                TextButton(onClick = { state.push(Screen.Login) }) { Text("Sign in", color = MaterialTheme.colorScheme.onPrimary) }
            } else {
                Box {
                    TextButton(onClick = { menu = true }) { Text("👤", color = MaterialTheme.colorScheme.onPrimary) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(state.user?.fullName.orEmpty()) }, onClick = { }, enabled = false)
                        DropdownMenuItem(text = { Text("My designs") }, onClick = { menu = false; state.push(Screen.MyDesigns) })
                        DropdownMenuItem(text = { Text("My orders") }, onClick = { menu = false; state.push(Screen.Orders) })
                        DropdownMenuItem(text = { Text("Sign out") }, onClick = { menu = false; state.signOut() })
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCard(p: ProductSummary, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            GarmentMockup(garmentKindOf(p.name, p.categoryName), Simpsons.Yellow, Modifier.fillMaxWidth())
            Text(p.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("From ${formatMoney(p.basePrice)}", color = MaterialTheme.colorScheme.outline)
            if (p.customizable) Text("✏️ Customisable", color = Simpsons.Blue, style = MaterialTheme.typography.labelMedium)
        }
    }
}
