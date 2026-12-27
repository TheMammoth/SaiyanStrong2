package com.zudon.app.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicenceFilesTest {
    private val inApp = File("src/main/assets/licences")

    @Test fun `every licence in the app is on the page`() =
        assertEquals(LicenceFile.entries.map { it.fileName }.toSet(), inApp.list()!!.toSet())

    @Test fun `the app has every licence of the docs, word for word`() = File("../docs/licences").listFiles()!!.forEach { file ->
        assertTrue(file.name, File(inApp, file.name).exists())
        assertEquals(file.name, file.readText(), File(inApp, file.name).readText())
    }
}
