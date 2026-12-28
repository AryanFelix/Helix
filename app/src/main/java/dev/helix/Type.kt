package dev.helix

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.*

val numerals = FontFamily(Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold))
val bodyFace = FontFamily(Font(R.font.manrope))
val helixTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = numerals),
        displayMedium = t.displayMedium.copy(fontFamily = numerals),
        displaySmall = t.displaySmall.copy(fontFamily = numerals),
        headlineLarge = t.headlineLarge.copy(fontFamily = numerals),
        headlineMedium = t.headlineMedium.copy(fontFamily = numerals),
        headlineSmall = t.headlineSmall.copy(fontFamily = numerals),
        titleLarge = t.titleLarge.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(fontFamily = bodyFace),
        bodyMedium = t.bodyMedium.copy(fontFamily = bodyFace),
        bodySmall = t.bodySmall.copy(fontFamily = bodyFace),
        labelLarge = t.labelLarge.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontFamily = bodyFace),
        labelSmall = t.labelSmall.copy(fontFamily = bodyFace)
    )
}
