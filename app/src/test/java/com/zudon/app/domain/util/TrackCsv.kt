package com.zudon.app.domain.util

import com.zudon.app.domain.model.BarPathSample
import java.io.File

/** Reads a track that the app exported (`frameCsv`), with the raw places. [path] below docs/. */
internal fun trackFromCsv(path: String): List<BarPathSample> {
    val rows = File("../docs/$path").readLines().filter { it.isNotBlank() }.map { it.split(',') }
    val column = rows.first().withIndex().associate { (i, name) -> name to i }
    return rows.drop(1).map { row ->
        fun text(name: String) = row[column.getValue(name)]
        fun number(name: String) = text(name).toDoubleOrNull()
        BarPathSample(
            timestampMs = text("t").toLong(), xPx = number("xImg")!!, yPx = number("yImg")!!,
            stableXPx = number("xRef"), stableYPx = number("yRef"), interpolated = text("lost") == "true",
            homographyAccepted = text("homographyAccepted").toBooleanStrictOrNull(),
            confidence = number("confidence"), edgeScore = number("edgeScore"), byEdge = text("method") == "edge",
            otherXPx = number("xOther"), otherYPx = number("yOther"),
        )
    }
}
