package com.saiyanstrong.domain.model

/** What a logged set was for. Stored by name in `set_logs.set_type`; old sets are WORK. */
enum class SetType(val label: String) {
    WARMUP("Warm-up"),
    WORK("Work"),
    TOP_SET("Top set"),
    BACKOFF("Back-off"),
    DROP("Drop set");

    companion object {
        fun fromName(name: String?): SetType = entries.firstOrNull { it.name == name } ?: WORK
    }
}
