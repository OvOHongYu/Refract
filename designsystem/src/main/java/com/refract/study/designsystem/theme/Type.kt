package com.refract.study.designsystem.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

val LabCondensed: FontFamily = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))

data class RefractTypography(
    val display: TextStyle,
    val displayBlack: TextStyle,
    val displayGhost: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val body: TextStyle,
    val bodyLarge: TextStyle,
    val bodySmall: TextStyle,
    val label: TextStyle,
    val mono: TextStyle,
    val monoSmall: TextStyle,
    val clock: TextStyle,
    val clockThin: TextStyle,
    val italicLatin: TextStyle,
)

val RefractType = RefractTypography(
    display = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp,
    ),
    displayBlack = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Black,
        fontSize = 44.sp,
        lineHeight = 45.sp,
        letterSpacing = (-0.8).sp,
    ),
    displayGhost = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Black,
        fontSize = 96.sp,
        lineHeight = 96.sp,
        letterSpacing = (-2).sp,
    ),
    title = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
    ),
    heading = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.sp,
    ),
    body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    label = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp,
    ),
    mono = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    monoSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.7.sp,
    ),
    clock = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Bold,
        fontSize = 116.sp,
        lineHeight = 114.sp,
        letterSpacing = (-2).sp,
        fontFeatureSettings = "tnum",
    ),
    clockThin = TextStyle(
        fontFamily = LabCondensed,
        fontWeight = FontWeight.Normal,
        fontSize = 116.sp,
        lineHeight = 114.sp,
        letterSpacing = (-2).sp,
        fontFeatureSettings = "tnum",
    ),
    italicLatin = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.4.sp,
    ),
)

object RefractText {
    val underline = TextDecoration.Underline
}

fun refractMaterialTypography(): Typography = Typography(
    displayLarge = RefractType.displayBlack,
    displayMedium = RefractType.display,
    headlineLarge = RefractType.heading,
    titleLarge = RefractType.heading,
    titleMedium = RefractType.title,
    bodyLarge = RefractType.bodyLarge,
    bodyMedium = RefractType.body,
    bodySmall = RefractType.bodySmall,
    labelLarge = RefractType.body.copy(fontWeight = FontWeight.Bold),
    labelSmall = RefractType.label,
)
