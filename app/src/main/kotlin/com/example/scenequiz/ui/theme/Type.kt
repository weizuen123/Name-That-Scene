package com.example.scenequiz.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** Condensed bold for titles and scores, poster style. Built into Android, no font file needed. */
val Marquee = FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))

/** Title text in the marquee font. Callers pass upper-case text. */
fun marquee(size: TextUnit) =
  TextStyle(fontFamily = Marquee, fontWeight = FontWeight.Bold, fontSize = size, letterSpacing = 1.sp)

val Typography =
  Typography(
    bodyLarge =
      TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
      )
  )
