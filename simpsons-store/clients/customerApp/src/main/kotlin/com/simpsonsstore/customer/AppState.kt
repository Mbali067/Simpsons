package com.simpsonsstore.customer

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.simpsonsstore.shared.api.ApiClient
import com.simpsonsstore.shared.api.ApiException
import com.simpsonsstore.shared.model.*
import com.simpsonsstore.shared.util.TokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Login : Screen
    data object Register : Screen
    data class Product(val id: Long) : Screen
    data class Designer(val productId: Long, val variantId: Long?, val designId: Long?) : Screen
    data object Cart : Screen
    data object Checkout : Screen
    data object Orders : Screen
    data object MyDesigns : Screen
    data class OrderDetail(val id: Long) : Screen
}

data class CartLine(
    val product: ProductDetail,
    val variant: VariantResponse,
    val quantity: Int,
    val design: DesignResponse? = null,
) {
    val unitPrice: Double get() = design?.price ?: variant.price
}

/** Keeps the token in SharedPreferences so the customer stays signed in between launches. */
class PrefsTokenStore(context: Context) : TokenStore {
    private val prefs = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    override var token: String?
        get() = prefs.getString("token", null)
        set(value) {
            prefs.edit().apply { if (value == null) remove("token") else putString("token", value) }.apply()
        }
}

class AppState(
    val api: ApiClient,
    private val tokens: TokenStore,
    val scope: CoroutineScope,
) {
    var user by mutableStateOf<UserResponse?>(null)
        private set

    val stack = mutableStateListOf<Screen>(Screen.Home)
    val cart = mutableStateListOf<CartLine>()
    val snackbar = SnackbarHostState()

    /** Where to go after a successful sign-in (set when a screen asks the customer to sign in first). */
    private var afterLogin: (() -> Unit)? = null

    init {
        api.token = tokens.token
        api.onUnauthorized = {
            if (user != null) {
                signOut()
                toast("Please sign in again")
            }
        }
        if (tokens.token != null) {
            scope.launch {
                try {
                    user = api.me()
                } catch (e: ApiException) {
                    if (e.status == 401 || e.status == 403) signOut()
                }
            }
        }
    }

    fun push(screen: Screen) {
        stack.add(screen)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun goHome() {
        stack.clear()
        stack.add(Screen.Home)
    }

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    /** Runs [action] now if signed in, otherwise opens the login screen and runs it after sign-in. */
    fun requireLogin(action: () -> Unit) {
        if (user != null) {
            action()
        } else {
            afterLogin = action
            push(Screen.Login)
        }
    }

    fun signedIn(auth: AuthResponse) {
        tokens.token = auth.token
        api.token = auth.token
        user = auth.user
        // Close the login/register screens, then continue with what the customer was doing.
        while (stack.size > 1 && (stack.last() == Screen.Login || stack.last() == Screen.Register)) pop()
        val next = afterLogin
        afterLogin = null
        next?.invoke()
    }

    fun signOut() {
        tokens.token = null
        api.token = null
        user = null
        afterLogin = null
    }
}
