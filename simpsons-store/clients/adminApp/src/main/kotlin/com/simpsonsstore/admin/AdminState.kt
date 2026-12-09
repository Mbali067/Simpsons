package com.simpsonsstore.admin

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.simpsonsstore.shared.api.ApiClient
import com.simpsonsstore.shared.api.ApiException
import com.simpsonsstore.shared.model.UserResponse
import com.simpsonsstore.shared.util.TokenStore
import com.simpsonsstore.shared.util.attempt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.prefs.Preferences

enum class Page(val label: String, val adminOnly: Boolean = false) {
    ORDERS("📦  Orders"),
    PRODUCTS("👕  Products & stock"),
    CATEGORIES("🗂  Categories"),
    ASSETS("🎨  Graphics & fonts"),
    USERS("👥  Staff & users", adminOnly = true),
}

/** Remembers the staff login between launches (stored in the user's OS preferences). */
class PrefsTokenStore : TokenStore {
    private val prefs: Preferences = Preferences.userRoot().node("springfield-threads-admin")
    override var token: String?
        get() = prefs.get("token", null)
        set(value) {
            if (value == null) prefs.remove("token") else prefs.put("token", value)
            prefs.flush()
        }
}

class AdminState(
    val api: ApiClient,
    private val tokens: TokenStore,
    val scope: CoroutineScope,
) {
    var user by mutableStateOf<UserResponse?>(null)
        private set
    var page by mutableStateOf(Page.ORDERS)
    val snackbar = SnackbarHostState()

    val isAdmin: Boolean get() = user?.role == "ADMIN"

    init {
        api.token = tokens.token
        api.onUnauthorized = {
            if (user != null) {
                signOut()
                toast("Your session expired. Please sign in again.")
            }
        }
        if (tokens.token != null) {
            scope.launch {
                try {
                    user = api.staffMe()
                } catch (e: ApiException) {
                    if (e.status == 401 || e.status == 403) signOut()
                }
            }
        }
    }

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun login(email: String, password: String, busy: (Boolean) -> Unit, onError: (String) -> Unit) {
        busy(true)
        scope.launch {
            attempt { api.staffLogin(email.trim(), password) }
                .onSuccess {
                    tokens.token = it.token
                    api.token = it.token
                    user = it.user
                    page = Page.ORDERS
                }
                .onFailure { onError(it.message ?: "Sign-in failed") }
            busy(false)
        }
    }

    fun signOut() {
        tokens.token = null
        api.token = null
        user = null
    }

    /** Runs [block]; shows the error as a message if it fails. Returns the result or null. */
    suspend fun <T> guard(block: suspend () -> T): T? =
        attempt(block).onFailure { toast(it.message ?: "Something went wrong") }.getOrNull()
}
