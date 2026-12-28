@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
package dev.helix

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp

val numerals = FontFamily(Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold))
val bodyFace = FontFamily(listOf(400, 500, 600, 700).map { weight ->
    Font(R.font.inter, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
})
val helixTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = numerals, fontFeatureSettings = "tnum"),
        displayMedium = t.displayMedium.copy(fontFamily = numerals, fontFeatureSettings = "tnum"),
        displaySmall = t.displaySmall.copy(fontFamily = numerals, fontFeatureSettings = "tnum"),
        headlineLarge = t.headlineLarge.copy(fontFamily = bodyFace, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 1.6.sp),
        headlineMedium = t.headlineMedium.copy(fontFamily = numerals, fontFeatureSettings = "tnum"),
        headlineSmall = t.headlineSmall.copy(fontFamily = bodyFace, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.2.sp),
        titleLarge = t.titleLarge.copy(fontFamily = bodyFace, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 1.2.sp),
        titleMedium = t.titleMedium.copy(fontFamily = bodyFace, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp),
        titleSmall = t.titleSmall.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(fontFamily = bodyFace, fontSize = 15.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum"),
        bodyMedium = t.bodyMedium.copy(fontFamily = bodyFace, fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = t.bodySmall.copy(fontFamily = bodyFace, fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = t.labelLarge.copy(fontFamily = bodyFace, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp),
        labelMedium = t.labelMedium.copy(fontFamily = bodyFace, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp),
        labelSmall = t.labelSmall.copy(fontFamily = bodyFace, fontSize = 10.sp, letterSpacing = .6.sp)
    )
}
