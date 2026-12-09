package com.simpsonsstore.shared.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Brand palette: Simpsons-style cartoon colours. */
object Simpsons {
    val Yellow = Color(0xFFFED90F)     // skin yellow, primary
    val Blue = Color(0xFF1F75FE)       // sky blue, secondary
    val Orange = Color(0xFFF9703E)     // accent
    val BlueGrey = Color(0xFF6B8BA4)   // neutral
    val Cream = Color(0xFFFFF8DC)      // background
    val Brown = Color(0xFF3B2A1A)      // text
    val Pink = Color(0xFFF4A6C8)       // frosting
}

@Composable
fun SimpsonsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Simpsons.Yellow,
            onPrimary = Simpsons.Brown,
            primaryContainer = Color(0xFFFFEE99),
            onPrimaryContainer = Simpsons.Brown,
            secondary = Simpsons.Blue,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD6E6FF),
            onSecondaryContainer = Simpsons.Brown,
            tertiary = Simpsons.Orange,
            onTertiary = Color.White,
            background = Simpsons.Cream,
            onBackground = Simpsons.Brown,
            surface = Color.White,
            onSurface = Simpsons.Brown,
            surfaceVariant = Color(0xFFF3EBD0),
            onSurfaceVariant = Simpsons.Brown,
            outline = Simpsons.BlueGrey,
            error = Color(0xFFC62828),
        ),
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
