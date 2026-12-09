package com.simpsonsstore.customer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.simpsonsstore.shared.api.ApiClient
import com.simpsonsstore.shared.ui.SimpsonsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SimpsonsTheme {
                val scope = rememberCoroutineScope()
                val state = remember { AppState(ApiClient(BuildConfig.API_BASE_URL), PrefsTokenStore(applicationContext), scope) }
                CustomerApp(state)
            }
        }
    }
}

@Composable
fun CustomerApp(state: AppState) {
    BackHandler(enabled = state.stack.size > 1) { state.pop() }

    Scaffold(snackbarHost = { SnackbarHost(state.snackbar) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val screen = state.stack.last()) {
                Screen.Home -> HomeScreen(state)
                Screen.Login -> LoginScreen(state)
                Screen.Register -> RegisterScreen(state)
                is Screen.Product -> ProductScreen(state, screen.id)
                is Screen.Designer -> DesignerScreen(state, screen.productId, screen.variantId, screen.designId)
                Screen.Cart -> CartScreen(state)
                Screen.Checkout -> CheckoutScreen(state)
                Screen.Orders -> OrdersScreen(state)
                Screen.MyDesigns -> MyDesignsScreen(state)
                is Screen.OrderDetail -> OrderDetailScreen(state, screen.id)
            }
        }
    }
}
