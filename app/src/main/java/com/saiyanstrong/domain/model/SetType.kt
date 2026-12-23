package com.saiyanstrong.domain.model

/** What a logged set was for. Stored by name in `set_logs.set_type`; old sets are WORK. */
enum class SetType(val shortLabel: String, val label: String) {
    WARMUP("WU", "Warm-up"),
    WORK("WORK", "Work"),
    TOP_SET("TOP", "Top set"),
    BACKOFF("BO", "Back-off"),
    DROP("DROP", "Drop set");

    companion object {
        fun fromName(name: String?): SetType = entries.firstOrNull { it.name == name } ?: WORK
    }
}
