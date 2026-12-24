package com.saiyanstrong.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.saiyanstrong.R

/** Titles and numbers. One file for every weight, or Android fakes a bold one. */
val DelaGothic = FontFamily(
    Font(R.font.dela_gothic_one, FontWeight.Normal),
    Font(R.font.dela_gothic_one, FontWeight.Bold),
    Font(R.font.dela_gothic_one, FontWeight.Black),
)

/** All other text. */
val ZenKaku = FontFamily(
    Font(R.font.zen_kaku_medium, FontWeight.Medium),
    Font(R.font.zen_kaku_bold, FontWeight.Bold),
    Font(R.font.zen_kaku_black, FontWeight.Black),
)

/** The sizes the app uses. Nothing smaller than 14 sp. */
object SaiyanType {
    val BigNumber = TextStyle(fontFamily = DelaGothic, fontWeight = FontWeight.Normal, fontSize = 56.sp, lineHeight = 62.sp)
    val Display = TextStyle(fontFamily = DelaGothic, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 36.sp)
    val Title = TextStyle(fontFamily = DelaGothic, fontWeight = FontWeight.Normal, fontSize = 20.sp, lineHeight = 26.sp)
    val Heading = TextStyle(fontFamily = ZenKaku, fontWeight = FontWeight.Black, fontSize = 16.sp, lineHeight = 22.sp)
    val Body = TextStyle(fontFamily = ZenKaku, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 21.sp)
    val Small = TextStyle(fontFamily = ZenKaku, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 19.sp)
    val Number = TextStyle(fontFamily = DelaGothic, fontWeight = FontWeight.Normal, fontSize = 20.sp, lineHeight = 26.sp)
    /** For numbers that change while you look (timers, inputs): digits of one width, so they don't jump. */
    val MovingNumber = Number.copy(fontFeatureSettings = "tnum")
}

val SaiyanTypography = Typography(
    displayLarge = SaiyanType.Display,
    displayMedium = SaiyanType.Display,
    displaySmall = SaiyanType.Display,
    headlineLarge = SaiyanType.Display,
    headlineMedium = SaiyanType.Title,
    headlineSmall = SaiyanType.Title,
    titleLarge = SaiyanType.Title,
    titleMedium = SaiyanType.Heading,
    titleSmall = SaiyanType.Heading,
    bodyLarge = SaiyanType.Body,
    bodyMedium = SaiyanType.Body,
    bodySmall = SaiyanType.Small,
    labelLarge = SaiyanType.Body,
    labelMedium = SaiyanType.Small,
    labelSmall = SaiyanType.Small,
)
