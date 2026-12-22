package com.saiyanstrong.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.saiyanstrong.R

/** Manga headline face — screen titles and big moments only (it is capitals-only by design). */
val Bangers = FontFamily(Font(R.font.bangers_regular, FontWeight.Normal))

/** Squared scouter-style face for everything else, numbers included. */
val ChakraPetch = FontFamily(
    Font(R.font.chakra_petch_regular, FontWeight.Normal),
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
)

/** The five sizes the app uses: 34 / 22 / 17 / 15 / 13 sp. Nothing smaller. */
object SaiyanType {
    val Display = TextStyle(fontFamily = Bangers, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = 1.sp)
    val Title = TextStyle(fontFamily = Bangers, fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = 1.sp)
    val Heading = TextStyle(fontFamily = ChakraPetch, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp)
    val Body = TextStyle(fontFamily = ChakraPetch, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
    val Small = TextStyle(fontFamily = ChakraPetch, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp)
    /** Numbers in tiles/readouts: tabular figures so digits don't jump as they change. */
    val Number = TextStyle(fontFamily = ChakraPetch, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp, fontFeatureSettings = "tnum")
}

val SaiyanTypography = Typography(
    displayLarge = SaiyanType.Display,
    displayMedium = SaiyanType.Display,
    displaySmall = SaiyanType.Display,
    headlineLarge = SaiyanType.Display,
    headlineMedium = SaiyanType.Title,
    headlineSmall = SaiyanType.Heading.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp),
    titleLarge = SaiyanType.Heading,
    titleMedium = SaiyanType.Heading,
    titleSmall = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = SaiyanType.Body,
    bodyMedium = SaiyanType.Body,
    bodySmall = SaiyanType.Small.copy(fontWeight = FontWeight.Normal),
    labelLarge = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = SaiyanType.Small,
    labelSmall = SaiyanType.Small,
)
