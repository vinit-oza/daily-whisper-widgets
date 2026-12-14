package com.echo.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.echo.app.R

/** Noto Sans Devanagari (SIL OFL). One variable font file, three weights. */
val DevanagariFamily = FontFamily(
    Font(R.font.noto_sans_devanagari, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.noto_sans_devanagari, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.noto_sans_devanagari, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

/** Clean system sans for English. */
val LatinFamily = FontFamily.SansSerif

private fun base(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = TextStyle(
    fontFamily = LatinFamily,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.em,
    color = EchoColors.White,
)

val EchoTypography = Typography(
    displaySmall = base(34, 44, FontWeight.Light, -0.01f),
    headlineMedium = base(28, 36, FontWeight.Light),
    titleLarge = base(22, 28, FontWeight.Medium),
    titleMedium = base(17, 24, FontWeight.Medium),
    bodyLarge = base(17, 26),
    bodyMedium = base(15, 22),
    labelLarge = base(15, 20, FontWeight.Medium, 0.01f),
    labelMedium = base(13, 18, FontWeight.Medium, 0.02f),
    labelSmall = base(11, 16, FontWeight.Medium, 0.04f),
)

/** Large reading text for a quote. Pass DevanagariFamily for Hindi. */
fun quoteStyle(family: FontFamily = LatinFamily) = TextStyle(
    fontFamily = family,
    fontSize = 26.sp,
    lineHeight = 38.sp,
    fontWeight = FontWeight.Light,
    color = EchoColors.White,
)

/** Small, lighter text for the poet's name. */
fun poetStyle(family: FontFamily = LatinFamily) = TextStyle(
    fontFamily = family,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.04.em,
    color = EchoColors.White70,
)
