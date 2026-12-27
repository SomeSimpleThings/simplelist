package com.somethingsimple.simplelist.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val light = lightColorScheme(
    primary = Color(0xFF5941C4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E0FF),
    onPrimaryContainer = Color(0xFF39268C),
    surface = Color(0xFFF9F8FF),
    surfaceContainer = Color(0xFFEFECFB),
    surfaceContainerLow = Color(0xFFF3F0FC),
    surfaceContainerHigh = Color(0xFFE9E6F3),
    onSurface = Color(0xFF211F2D),
    onSurfaceVariant = Color(0xFF585567),
)

private val dark = darkColorScheme(
    primary = Color(0xFFC9BBFF),
    onPrimary = Color(0xFF2D147E),
    primaryContainer = Color(0xFF452DA2),
    onPrimaryContainer = Color(0xFFE9E2FF),
    surface = Color(0xFF15141C),
    surfaceContainer = Color(0xFF25232F),
    surfaceContainerLow = Color(0xFF201E29),
    surfaceContainerHigh = Color(0xFF302D3A),
    onSurface = Color(0xFFF3EFFF),
    onSurfaceVariant = Color(0xFFCBC5DB),
)

private val base = Typography()
private val type = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SimpleListTheme(
    dynamic: Boolean = true,
    darkMode: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkMode) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkMode) dark else light
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        typography = type,
        shapes = Shapes(
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
        content = content,
    )
}

object LayoutTokens {
    val gutter = 20.dp
    val gap = 12.dp
    val column = 300.dp
    val maxWidth = 1120.dp
}
