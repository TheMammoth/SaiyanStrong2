package com.saiyanstrong.data.mapper

import com.saiyanstrong.domain.model.WarmupSettings
import kotlinx.serialization.json.Json

/** A choice this version doesn't know becomes "automatic". */
private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

/** Exercise id → its warm-up, as it is kept in the app settings and in the backup. */
internal fun Map<Int, WarmupSettings>.toJson(): String = json.encodeToString(this)

internal fun warmupSettingsOf(text: String?): Map<Int, WarmupSettings> =
    text?.let { runCatching { json.decodeFromString<Map<Int, WarmupSettings>>(it) }.getOrNull() }.orEmpty()
