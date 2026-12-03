package com.fernandoyz.lottie.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.fernandoyz.lottie.R

// Bundled variable fonts (no download, works offline). Fraunces gives headlines and big numbers
// a soft serif voice; Nunito keeps body and labels rounded and easy to read.

@OptIn(ExperimentalTextApi::class)
private fun fraunces(weight: FontWeight) = Font(
    R.font.fraunces,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        // SOFT rounds the serifs; WONK stays off for calmer letterforms.
        FontVariation.Setting("SOFT", 100f),
        FontVariation.Setting("WONK", 0f),
    ),
)

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: FontWeight) = Font(
    R.font.nunito,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val DisplayFamily = FontFamily(
    fraunces(FontWeight.Normal),
    fraunces(FontWeight.Medium),
    fraunces(FontWeight.SemiBold),
)

val BodyFamily = FontFamily(
    nunito(FontWeight.Normal),
    nunito(FontWeight.Medium),
    nunito(FontWeight.SemiBold),
    nunito(FontWeight.Bold),
)

private val Base = Typography()

private fun TextStyle.display(weight: FontWeight = FontWeight.Medium) = copy(fontFamily = DisplayFamily, fontWeight = weight)
private fun TextStyle.body(weight: FontWeight? = null) = copy(fontFamily = BodyFamily, fontWeight = weight ?: fontWeight)

// Material sizes and line heights are kept, so large-font layouts behave as before.
val Typography = Typography(
    displayLarge = Base.displayLarge.display(),
    displayMedium = Base.displayMedium.display(),
    displaySmall = Base.displaySmall.display(),
    headlineLarge = Base.headlineLarge.display(),
    headlineMedium = Base.headlineMedium.display(),
    headlineSmall = Base.headlineSmall.display(),
    titleLarge = Base.titleLarge.display(FontWeight.SemiBold),
    titleMedium = Base.titleMedium.body(FontWeight.Bold),
    titleSmall = Base.titleSmall.body(FontWeight.Bold),
    bodyLarge = Base.bodyLarge.body(),
    bodyMedium = Base.bodyMedium.body(),
    bodySmall = Base.bodySmall.body(),
    labelLarge = Base.labelLarge.body(FontWeight.SemiBold),
    labelMedium = Base.labelMedium.body(FontWeight.SemiBold),
    labelSmall = Base.labelSmall.body(FontWeight.SemiBold),
)
