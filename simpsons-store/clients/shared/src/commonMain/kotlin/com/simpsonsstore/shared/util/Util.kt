package com.simpsonsstore.shared.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import kotlin.math.roundToLong

/** "R249.00". The currency symbol is South African Rand; change it here if needed. */
fun formatMoney(value: Double): String {
    val cents = (value * 100).roundToLong()
    val a = abs(cents)
    return (if (cents < 0) "-R" else "R") + (a / 100) + "." + (a % 100).toString().padStart(2, '0')
}

fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0

/** Accepts "249", "249.5" or "249,50". Returns null for anything else. */
fun parseMoney(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }?.let { round2(it) }

/** "#FED90F" -> Color. Falls back to [fallback] for anything malformed. */
fun hexColor(hex: String?, fallback: Color = Color.Gray): Color = try {
    Color(hex!!.removePrefix("#").toLong(16) or 0xFF000000L)
} catch (e: Exception) {
    fallback
}

/** Where the app keeps the login token between launches. Each app provides its own implementation. */
interface TokenStore {
    var token: String?
}

// ---------- loading helper for screens ----------

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Failed(val message: String) : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
}

class Loader<T> {
    var state: Load<T> by mutableStateOf<Load<T>>(Load.Loading)
    internal var version by mutableIntStateOf(0)
    fun reload() {
        version++
    }
}

/** Runs [block] when the screen appears and whenever [keys] change; call `reload()` to run it again. */
@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend () -> T): Loader<T> {
    val loader = remember(*keys) { Loader<T>() }
    LaunchedEffect(loader, loader.version) {
        loader.state = Load.Loading
        loader.state = try {
            Load.Ready(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed(e.message ?: "Something went wrong")
        }
    }
    return loader
}

/** Like runCatching, but never swallows coroutine cancellation. */
suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
