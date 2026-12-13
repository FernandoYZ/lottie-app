package com.fernandoyz.lottie.ui.theme

import androidx.compose.ui.graphics.Color

// Light-only palette: warm neutrals as the base, rose only for actions and the menstrual phase,
// and one colour per cycle phase. Text colours keep WCAG 4.5:1 on the background and on white.

// Rose: actions, selection and the menstrual phase.
val Rose = Color(0xFFA83D64)
val OnRose = Color(0xFFFFFFFF)
val RosePastel = Color(0xFFFBE4EB)
val OnRosePastel = Color(0xFF6E1F3E)
val RoseLight = Color(0xFFFFB0C8)

// Dusty rose: the follicular phase. Too light for white text, so it carries dark text.
val DustyRose = Color(0xFFC27C92)
val OnDustyRose = Color(0xFF2B2326)
val DustyRosePastel = Color(0xFFF7E6EB)
val OnDustyRosePastel = Color(0xFF7A3A4E)

// Teal: the fertile window and ovulation; a different hue so it never reads as a period day.
val Teal = Color(0xFF26736C)
val OnTeal = Color(0xFFFFFFFF)
val TealPastel = Color(0xFFDDEFEC)
val OnTealPastel = Color(0xFF1F5A55)

// Plum: the luteal phase. Not a Material role, so phase colours use it directly.
val Plum = Color(0xFF7E5A8C)
val PlumPastel = Color(0xFFEFE6F2)
val OnPlumPastel = Color(0xFF4F3559)

// Warm neutrals: grouped background, white cards and their steps.
val Background = Color(0xFFF6F1EE)
val OnBackground = Color(0xFF2B2326)
val SurfaceWhite = Color(0xFFFFFFFF)
val SurfaceLow = Color(0xFFFBF8F6)
val Container = Color(0xFFF4EFEC)
val ContainerHigh = Color(0xFFEFE8E4)
val SurfaceDim = Color(0xFFE5DDD8)
val SecondaryText = Color(0xFF6B5F63)

val Outline = Color(0xFF857378)
val OutlineVariant = Color(0xFFE5DDD8)
val InverseSurface = Color(0xFF2B2326)
val InverseOnSurface = Color(0xFFFBF8F6)
