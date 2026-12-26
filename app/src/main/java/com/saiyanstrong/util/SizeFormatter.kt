package com.saiyanstrong.util

import java.util.Locale

/** The one place that turns the size of a file into text: "48 MB", "1.2 GB". */
object SizeFormatter {
    fun format(bytes: Long): String {
        val megabytes = bytes / 1_000_000.0
        return if (megabytes >= 999.5) "%.1f GB".format(Locale.US, megabytes / 1000) else "%.0f MB".format(Locale.US, megabytes)
    }
}
