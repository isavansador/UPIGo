package com.upigo.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Institutional IPN Guinda Brand Constants (used for Credential card header in both modes)
val GuindaBrand = Color(0xFF6C1D45)
val GuindaBrandAccent = Color(0xFF8A2B5B)
val GuindaDeep = Color(0xFF3B0A22)
val GuindaVivid = Color(0xFF9E3368)
val PolytechnicGold = Color(0xFFD4A238)
val PolytechnicGoldLight = Color(0xFFF6CE71)
val UpiicsaEmerald = Color(0xFF1E7A5C)
val UpiicsaEmeraldLight = Color(0xFF38B28B)

// Light Scheme Tokens
val GuindaPrimary = Color(0xFF6C1D45)
val OnGuindaPrimary = Color(0xFFFFFFFF)
val GuindaPrimaryContainer = Color(0xFFFFD8E4)
val OnGuindaPrimaryContainer = Color(0xFF3E0022)

val GuindaSecondary = Color(0xFF8A2B5B)
val OnGuindaSecondary = Color(0xFFFFFFFF)
val GuindaSecondaryContainer = Color(0xFFF6D9E5)
val OnGuindaSecondaryContainer = Color(0xFF380C24)

val AcademicTertiary = Color(0xFF7D5700)
val OnAcademicTertiary = Color(0xFFFFFFFF)
val AcademicTertiaryContainer = Color(0xFFFFDEA8)
val OnAcademicTertiaryContainer = Color(0xFF271900)

val BackgroundLight = Color(0xFFFCF8F9)
val OnBackgroundLight = Color(0xFF1F1A1C)
val SurfaceLight = Color(0xFFFCF8F9)
val SurfaceVariantLight = Color(0xFFF2E6EA)
val OnSurfaceVariantLight = Color(0xFF514347)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF7F2F4)
val SurfaceContainerLight = Color(0xFFF1ECEE)
val SurfaceContainerHighLight = Color(0xFFEBE6E8)
val SurfaceContainerHighestLight = Color(0xFFE5E0E2)
val OutlineLight = Color(0xFF837377)
val OutlineVariantLight = Color(0xFFD5C2C7)

val ErrorLight = Color(0xFFBA1A1A)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFFDAD6)
val OnErrorContainerLight = Color(0xFF410002)

// Dark Scheme Tokens (contrasted for legibility)
val GuindaPrimaryDark = Color(0xFFFFB0CD)
val OnGuindaPrimaryDark = Color(0xFF590D33)
val GuindaPrimaryContainerDark = Color(0xFF6C1D45)
val OnGuindaPrimaryContainerDark = Color(0xFFFFD8E4)

val GuindaSecondaryDark = Color(0xFFE5BACB)
val OnGuindaSecondaryDark = Color(0xFF442634)
val GuindaSecondaryContainerDark = Color(0xFF8A2B5B)
val OnGuindaSecondaryContainerDark = Color(0xFFFFD8E4)

val AcademicTertiaryDark = Color(0xFFF4BF48)
val OnAcademicTertiaryDark = Color(0xFF422C00)
val AcademicTertiaryContainerDark = Color(0xFF5F4100)
val OnAcademicTertiaryContainerDark = Color(0xFFFFDEA8)

val BackgroundDark = Color(0xFF161214)
val OnBackgroundDark = Color(0xFFEBE0E2)
val SurfaceDark = Color(0xFF161214)
val SurfaceVariantDark = Color(0xFF4F4347)
val OnSurfaceVariantDark = Color(0xFFD4C2C6)
val SurfaceContainerLowestDark = Color(0xFF110D0E)
val SurfaceContainerLowDark = Color(0xFF1F1A1C)
val SurfaceContainerDark = Color(0xFF231E20)
val SurfaceContainerHighDark = Color(0xFF2E282A)
val SurfaceContainerHighestDark = Color(0xFF393235)
val OutlineDark = Color(0xFF9D8D91)
val OutlineVariantDark = Color(0xFF4F4347)

val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD6)

@Immutable
data class UpigoSemanticColors(
    val pendingOrange: Color,
    val onPendingOrange: Color,
    val pendingOrangeContainer: Color,
    val onPendingOrangeContainer: Color,
    val syncedGreen: Color,
    val onSyncedGreen: Color,
    val syncedGreenContainer: Color,
    val onSyncedGreenContainer: Color,
    val warningAmber: Color,
    val warningAmberContainer: Color,
    val onWarningAmberContainer: Color
)

val LightUpigoSemanticColors = UpigoSemanticColors(
    pendingOrange = Color(0xFFE65100),
    onPendingOrange = Color(0xFFFFFFFF),
    pendingOrangeContainer = Color(0xFFFFE0B2),
    onPendingOrangeContainer = Color(0xFF4E1A00),
    syncedGreen = Color(0xFF2E7D32),
    onSyncedGreen = Color(0xFFFFFFFF),
    syncedGreenContainer = Color(0xFFC8E6C9),
    onSyncedGreenContainer = Color(0xFF0A3810),
    warningAmber = Color(0xFFB26A00),
    warningAmberContainer = Color(0xFFFFECB3),
    onWarningAmberContainer = Color(0xFF3E2600)
)

val DarkUpigoSemanticColors = UpigoSemanticColors(
    pendingOrange = Color(0xFFFFB74D),
    onPendingOrange = Color(0xFF3E1D00),
    pendingOrangeContainer = Color(0xFF5C2B00),
    onPendingOrangeContainer = Color(0xFFFFE0B2),
    syncedGreen = Color(0xFF81C784),
    onSyncedGreen = Color(0xFF003910),
    syncedGreenContainer = Color(0xFF1B5E20),
    onSyncedGreenContainer = Color(0xFFC8E6C9),
    warningAmber = Color(0xFFFFCA28),
    warningAmberContainer = Color(0xFF4A3800),
    onWarningAmberContainer = Color(0xFFFFECB3)
)
