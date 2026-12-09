@file:OptIn(ExperimentalMaterial3Api::class)

package com.simpsonsstore.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.simpsonsstore.shared.api.ApiClient
import com.simpsonsstore.shared.ui.SimpsonsTheme

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Springfield Threads: Staff",
        state = rememberWindowState(width = 1320.dp, height = 820.dp),
    ) {
        SimpsonsTheme {
            val scope = rememberCoroutineScope()
            // Override with:  SIMPSONS_API=https://api.example.com  (environment variable)
            val baseUrl = System.getenv("SIMPSONS_API") ?: "http://localhost:8080"
            val state = remember { AdminState(ApiClient(baseUrl), PrefsTokenStore(), scope) }
            AdminApp(state)
        }
    }
}

@Composable
fun AdminApp(state: AdminState) {
    Scaffold(snackbarHost = { SnackbarHost(state.snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.background)) {
            if (state.user == null) {
                LoginScreen(state)
            } else {
                Row(Modifier.fillMaxSize()) {
                    Sidebar(state)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when (state.page) {
                            Page.ORDERS -> OrdersPage(state)
                            Page.PRODUCTS -> ProductsPage(state)
                            Page.CATEGORIES -> CategoriesPage(state)
                            Page.ASSETS -> AssetsPage(state)
                            Page.USERS -> UsersPage(state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sidebar(state: AdminState) {
    Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(230.dp).fillMaxHeight()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Springfield Threads", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimary)
            Text("Staff", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(Modifier.height(16.dp))
            Page.entries.filter { !it.adminOnly || state.isAdmin }.forEach { p ->
                val selected = state.page == p
                Surface(
                    onClick = { state.page = p },
                    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(p.label, Modifier.padding(12.dp), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(state.user?.fullName.orEmpty(), fontWeight = FontWeight.Medium)
            Text(state.user?.role.orEmpty().lowercase(), style = MaterialTheme.typography.labelMedium)
            OutlinedButton(onClick = { state.signOut() }, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        }
    }
}

@Composable
private fun LoginScreen(state: AdminState) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(Modifier.width(420.dp)) {
            Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Staff sign in", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Field("Email", email, { email = it }, Modifier.fillMaxWidth())
                Field("Password", password, { password = it }, Modifier.fillMaxWidth(), password = true, onEnter = {
                    if (!busy && email.isNotBlank() && password.isNotBlank()) state.login(email, password, { busy = it }, { error = it })
                })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { error = null; state.login(email, password, { busy = it }, { error = it }) },
                    enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "Signing in…" else "Sign in") }
            }
        }
    }
}
