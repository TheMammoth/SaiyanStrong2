package com.saiyanstrong.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

/** Big letters or a narrow phone: what stands side by side needs another layout. */
@Composable
@ReadOnlyComposable
fun isBigText(): Boolean = LocalDensity.current.fontScale > 1.3f || LocalConfiguration.current.screenWidthDp < 340

/** So big that only one tile fits in a row. */
@Composable
@ReadOnlyComposable
fun isVeryBigText(): Boolean = LocalDensity.current.fontScale > 1.6f
