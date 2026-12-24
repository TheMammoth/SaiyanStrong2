package com.saiyanstrong.domain.model

enum class AppLook { DAY, NIGHT, PHONE }

/** Settings → Look. */
data class Appearance(
    val look: AppLook = AppLook.PHONE,
    val movingPanels: Boolean = true,
    val soundWords: Boolean = true,
)
