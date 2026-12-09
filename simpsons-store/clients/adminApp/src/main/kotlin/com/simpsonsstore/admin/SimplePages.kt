@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.admin

import androidx.compose.foundation.layout.*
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
import com.simpsonsstore.shared.util.formatMoney
import com.simpsonsstore.shared.util.parseMoney
import com.simpsonsstore.shared.util.rememberLoader
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Categories
// ---------------------------------------------------------------------------------------------

@Composable
fun CategoriesPage(state: AdminState) {
    val list = rememberLoader { state.api.adminCategories() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Categories", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        LoadView(list, Modifier.fillMaxWidth()) { cats ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cats.forEach { c -> key(c.id) { CategoryRow(state, c, list::reload) } }
                    if (state.isAdmin) {
                        HorizontalDivider()
                        Text("Add a category", fontWeight = FontWeight.Bold)
                        CategoryRow(state, null, list::reload)
                    }
                }
            }
        }
        if (!state.isAdmin) Text("Only admins can change categories.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CategoryRow(state: AdminState, category: CategoryResponse?, onChanged: () -> Unit) {
    val canEdit = state.isAdmin
    var name by remember(category) { mutableStateOf(category?.name.orEmpty()) }
    var slug by remember(category) { mutableStateOf(category?.slug.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    val slugOk = Regex("^[a-z0-9]+(-[a-z0-9]+)*$").matches(slug)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Field("Name", name, { name = it }, Modifier.width(240.dp), enabled = canEdit)
        Field("Slug (a-z, 0-9, dashes)", slug, { slug = it.lowercase() }, Modifier.width(240.dp), enabled = canEdit)
        if (canEdit) {
            Button(
                enabled = !busy && name.isNotBlank() && slugOk,
                onClick = {
                    busy = true
                    val req = CategoryRequest(name.trim(), slug)
                    state.scope.launch {
                        state.guard { if (category == null) state.api.createCategory(req) else state.api.updateCategory(category.id, req) }
                            ?.let {
                                state.toast("Saved")
                                if (category == null) { name = ""; slug = "" }
                                onChanged()
                            }
                        busy = false
                    }
                },
            ) { Text(if (category == null) "Add" else "Save") }
            if (category != null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        state.scope.launch {
                            // The server refuses (409) if products still use this category.
                            state.guard { state.api.deleteCategory(category.id) }?.let { state.toast("Deleted"); onChanged() }
                            busy = false
                        }
                    },
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Designer graphics and fonts
// ---------------------------------------------------------------------------------------------

@Composable
fun AssetsPage(state: AdminState) {
    val list = rememberLoader { state.api.adminAssets() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Graphics & fonts", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Graphics are what customers can drop onto a design (price is added per use). Fonts are the typefaces for text. " +
                "Items are switched off rather than deleted so past orders keep working.",
            style = MaterialTheme.typography.bodySmall,
        )
        LoadView(list, Modifier.fillMaxWidth()) { assets ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    assets.forEach { a -> key(a.id) { AssetRow(state, a, list::reload) } }
                    if (state.isAdmin) {
                        HorizontalDivider()
                        Text("Add a graphic or font", fontWeight = FontWeight.Bold)
                        AssetRow(state, null, list::reload)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetRow(state: AdminState, asset: DesignAssetResponse?, onChanged: () -> Unit) {
    val canEdit = state.isAdmin
    var name by remember(asset) { mutableStateOf(asset?.name.orEmpty()) }
    var type by remember(asset) { mutableStateOf(asset?.type ?: "GRAPHIC") }
    var url by remember(asset) { mutableStateOf(asset?.url.orEmpty()) }
    var price by remember(asset) { mutableStateOf(asset?.let { "%.2f".format(it.price) } ?: "0") }
    var active by remember(asset) { mutableStateOf(asset?.active ?: true) }
    var busy by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(assetEmoji(name).takeIf { type == "GRAPHIC" } ?: "Aa", Modifier.width(32.dp))
        Field("Name", name, { name = it }, Modifier.width(190.dp), enabled = canEdit)
        FilterChip(selected = type == "GRAPHIC", onClick = { if (canEdit && asset == null) type = "GRAPHIC" }, label = { Text("Graphic") })
        FilterChip(selected = type == "FONT", onClick = { if (canEdit && asset == null) type = "FONT" }, label = { Text("Font") })
        Field("Price", price, { price = it }, Modifier.width(90.dp), enabled = canEdit)
        if (type == "GRAPHIC") {
            Field("Image URL", url, { url = it }, Modifier.width(260.dp), enabled = canEdit)
            OutlinedButton(enabled = canEdit, onClick = {
                try {
                    pickImage()?.let { (bytes, mime) ->
                        state.scope.launch { state.guard { state.api.staffUploadImage(bytes, mime) }?.let { url = it.url } }
                    }
                } catch (e: IllegalArgumentException) {
                    state.toast(e.message ?: "Can't use that file")
                }
            }) { Text("Upload…") }
        }
        Flag("Active", active, { active = it }, canEdit)
        if (canEdit) {
            Button(
                enabled = !busy && name.isNotBlank() && parseMoney(price) != null,
                onClick = {
                    busy = true
                    val req = DesignAssetRequest(name.trim(), type, url.trim().ifBlank { null }.takeIf { type == "GRAPHIC" }, parseMoney(price)!!, active)
                    state.scope.launch {
                        state.guard { if (asset == null) state.api.createAsset(req) else state.api.updateAsset(asset.id, req) }
                            ?.let {
                                state.toast("Saved")
                                if (asset == null) { name = ""; url = "" }
                                onChanged()
                            }
                        busy = false
                    }
                },
            ) { Text(if (asset == null) "Add" else "Save") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Staff and users (admins only)
// ---------------------------------------------------------------------------------------------

@Composable
fun UsersPage(state: AdminState) {
    val list = rememberLoader { state.api.users() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Staff & users", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        LoadView(list, Modifier.fillMaxWidth()) { users ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    users.forEach { u -> key(u.id) { UserRow(state, u, list::reload) } }
                }
            }
        }
        NewStaffForm(state, list::reload)
    }
}

private val ROLES = listOf("CUSTOMER", "EMPLOYEE", "ADMIN")

@Composable
private fun UserRow(state: AdminState, user: UserResponse, onChanged: () -> Unit) {
    val me = state.user?.id == user.id
    var busy by remember { mutableStateOf(false) }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(300.dp)) {
            Text(user.fullName + if (me) " (you)" else "", fontWeight = FontWeight.Medium)
            Text(user.email, style = MaterialTheme.typography.bodySmall)
        }
        ROLES.forEach { r ->
            FilterChip(
                selected = user.role == r,
                enabled = !me && !busy,
                onClick = {
                    if (user.role != r) {
                        busy = true
                        state.scope.launch {
                            state.guard { state.api.updateUser(user.id, UpdateUserRequest(role = r)) }?.let { state.toast("Role updated"); onChanged() }
                            busy = false
                        }
                    }
                },
                label = { Text(r.lowercase()) },
            )
        }
        Flag("Enabled", user.enabled, { on ->
            busy = true
            state.scope.launch {
                state.guard { state.api.updateUser(user.id, UpdateUserRequest(enabled = on)) }?.let { onChanged() }
                busy = false
            }
        }, enabled = !me && !busy)
    }
}

@Composable
private fun NewStaffForm(state: AdminState, onChanged: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("EMPLOYEE") }
    var busy by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Add a staff member")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Field("Full name", name, { name = it }, Modifier.width(200.dp))
                Field("Email", email, { email = it }, Modifier.width(260.dp))
                Field("Password (8+)", password, { password = it }, Modifier.width(200.dp), password = true)
                FilterChip(selected = role == "EMPLOYEE", onClick = { role = "EMPLOYEE" }, label = { Text("employee") })
                FilterChip(selected = role == "ADMIN", onClick = { role = "ADMIN" }, label = { Text("admin") })
                Button(
                    enabled = !busy && name.isNotBlank() && email.contains('@') && password.length >= 8,
                    onClick = {
                        busy = true
                        state.scope.launch {
                            state.guard { state.api.createStaff(CreateStaffRequest(email.trim(), password, name.trim(), role)) }?.let {
                                state.toast("Staff member added")
                                name = ""; email = ""; password = ""
                                onChanged()
                            }
                            busy = false
                        }
                    },
                ) { Text("Add") }
            }
            Text(
                "Employees can process orders and update stock. Admins can also edit the catalogue and manage accounts.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
