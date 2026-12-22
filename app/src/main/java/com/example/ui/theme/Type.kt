package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSans = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val InterFontFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
  Font(R.font.inter, FontWeight.Bold),
)

val UrduFontFamily = FontFamily(
  Font(R.font.noto_naskh_arabic, FontWeight.Normal),
  Font(R.font.noto_naskh_arabic, FontWeight.Medium),
  Font(R.font.noto_naskh_arabic, FontWeight.SemiBold),
  Font(R.font.noto_naskh_arabic, FontWeight.Bold),
)

val AquaFlowTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Bold,
    fontSize = 36.sp,
    lineHeight = 42.sp,
    letterSpacing = (-0.75).sp,
  ),
  displayMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.5).sp,
  ),
  headlineLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.4).sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.2).sp,
  ),
  titleLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    lineHeight = 22.sp,
    letterSpacing = 0.sp,
  ),
  titleSmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 21.sp,
    letterSpacing = 0.1.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.15.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
  ),
  labelMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.4.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.5.sp,
  ),
)

val AquaFlowUrduTypography = Typography(
  displayLarge = AquaFlowTypography.displayLarge.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 48.sp,
    letterSpacing = 0.sp,
  ),
  displayMedium = AquaFlowTypography.displayMedium.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 42.sp,
    letterSpacing = 0.sp,
  ),
  headlineLarge = AquaFlowTypography.headlineLarge.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 38.sp,
    letterSpacing = 0.sp,
  ),
  headlineMedium = AquaFlowTypography.headlineMedium.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 34.sp,
    letterSpacing = 0.sp,
  ),
  titleLarge = AquaFlowTypography.titleLarge.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 29.sp,
    letterSpacing = 0.sp,
  ),
  titleMedium = AquaFlowTypography.titleMedium.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 27.sp,
    letterSpacing = 0.sp,
  ),
  titleSmall = AquaFlowTypography.titleSmall.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 24.sp,
    letterSpacing = 0.sp,
  ),
  bodyLarge = AquaFlowTypography.bodyLarge.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 29.sp,
    letterSpacing = 0.sp,
  ),
  bodyMedium = AquaFlowTypography.bodyMedium.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 26.sp,
    letterSpacing = 0.sp,
  ),
  bodySmall = AquaFlowTypography.bodySmall.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 22.sp,
    letterSpacing = 0.sp,
  ),
  labelLarge = AquaFlowTypography.labelLarge.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 25.sp,
    letterSpacing = 0.sp,
  ),
  labelMedium = AquaFlowTypography.labelMedium.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 21.sp,
    letterSpacing = 0.sp,
  ),
  labelSmall = AquaFlowTypography.labelSmall.copy(
    fontFamily = UrduFontFamily,
    lineHeight = 19.sp,
    letterSpacing = 0.sp,
  ),
)
