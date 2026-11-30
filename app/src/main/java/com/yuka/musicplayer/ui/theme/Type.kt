package com.yuka.musicplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.R

val TerminalFont = FontFamily(Font(R.font.fantasquesans_regular))
val PlusJakartaSansFont = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold)
)
val RobotoMonoFont = FontFamily(
    Font(R.font.roboto_mono_medium, FontWeight.Medium),
    Font(R.font.roboto_mono_semibold, FontWeight.SemiBold)
)

val ModernSansFont: FontFamily = PlusJakartaSansFont
val OtoDisplayFont: FontFamily = PlusJakartaSansFont
val OtoBodyFont: FontFamily = PlusJakartaSansFont
val OtoMonoFont: FontFamily = RobotoMonoFont

@Suppress("DEPRECATION")
val OtoPlatformTextStyle = PlatformTextStyle(includeFontPadding = false)

val OtoLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

val OtoDefaultTextStyle = TextStyle(
    fontFamily = OtoBodyFont,
    platformStyle = OtoPlatformTextStyle,
    lineHeightStyle = OtoLineHeightStyle,
    lineHeight = TextUnit.Unspecified
)

fun otoInputTextStyle(
    color: Color,
    fontSize: TextUnit,
    fontFamily: FontFamily = OtoBodyFont,
    fontWeight: FontWeight = FontWeight.Normal
): TextStyle = TextStyle(
    color = color,
    fontSize = fontSize,
    fontFamily = fontFamily,
    fontWeight = fontWeight,
    platformStyle = OtoPlatformTextStyle,
    lineHeightStyle = OtoLineHeightStyle
)

val ModernTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.25).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    displayMedium = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    displaySmall = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.15).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    headlineLarge = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.15).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    headlineMedium = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.1).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    headlineSmall = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    titleLarge = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.01).sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    titleMedium = TextStyle(
        fontFamily = OtoDisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    titleSmall = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    bodyLarge = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    bodyMedium = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    bodySmall = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    labelLarge = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    labelMedium = TextStyle(
        fontFamily = OtoBodyFont,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    ),
    labelSmall = TextStyle(
        fontFamily = OtoMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum",
        platformStyle = OtoPlatformTextStyle,
        lineHeightStyle = OtoLineHeightStyle
    )
)
