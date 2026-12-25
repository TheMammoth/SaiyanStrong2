package com.saiyanstrong.data.mapper

import com.saiyanstrong.data.backup.BackupPayload
import com.saiyanstrong.domain.model.ChangedWarmup
import com.saiyanstrong.domain.model.WarmupJumps
import com.saiyanstrong.domain.model.WarmupSettings
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WarmupSettingsMapperTest {

    @Test
    fun `saved and read again`() {
        val all = mapOf(
            1 to WarmupSettings(setCount = 7, startKg = 60.0, jumps = WarmupJumps.EVEN, changed = mapOf(3 to ChangedWarmup(0.625, 2))),
            2 to WarmupSettings(restSec = 180)
        )
        assertEquals(all, warmupSettingsOf(all.toJson()))
    }

    @Test
    fun `nothing saved, a broken text, and choices of a later version`() {
        assertEquals(emptyMap<Int, WarmupSettings>(), warmupSettingsOf(null))
        assertEquals(emptyMap<Int, WarmupSettings>(), warmupSettingsOf("{\"1\":"))
        assertEquals(mapOf(1 to WarmupSettings(setCount = 5)), warmupSettingsOf("""{"1":{"setCount":5,"jumps":"HUGE","color":"red"}}"""))
    }

    @Test
    fun `an old backup has no warm-ups in it`() {
        val old = """{"sessions":[],"exerciseLogs":[],"setLogs":[],"templates":[],"templateExercises":[],"bodyWeightLogs":[],
            "exerciseRestTimerOverrides":[],"lifetimePowerEarned":0,"useFemaleDotsFormula":false,"defaultRestSeconds":90}"""
        assertNull(Json.decodeFromString<BackupPayload>(old).warmupSettings)
    }
}
