package com.saiyanstrong.presentation.theme

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Status bar and navigation bar in the edition of the screen. [night] = the screen itself is dark;
 * [darkNavigationBar] = a black bar sits at the bottom, whatever the edition.
 */
@Composable
@Suppress("DEPRECATION") // Android 15 draws the bars see-through and ignores the two colours.
fun SystemBars(night: Boolean, darkNavigationBar: Boolean = night) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val paper = (if (night) MangaNight else MangaDay).paper.toArgb()
        window.decorView.setBackgroundColor(paper)
        window.statusBarColor = paper
        window.navigationBarColor = (if (darkNavigationBar) MangaNight else MangaDay).paper.toArgb()
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !darkNavigationBar
        }
    }
}
