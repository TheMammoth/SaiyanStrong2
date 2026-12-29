package com.zudon.app.data.repository

import android.content.Context
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.BuildTexts
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.PressDrawing
import com.zudon.app.domain.model.SideManDrawing
import com.zudon.app.domain.model.TurnedMen
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.util.ManFigure
import com.zudon.app.domain.util.PressFigure
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val ARCHETYPES_ASSET = "biomechanics/archetypes.json"
private const val TEXTS_ASSET = "biomechanics/build_texts.json"
private const val SIDE_MAN_ASSET = "biomechanics/side_man.json"
private const val OVERHEAD_PRESS_ASSET = "biomechanics/man_overhead_press.json"
private const val BENCH_PRESS_ASSET = "biomechanics/man_bench_press.json"
private const val TURNED_ASSET = "biomechanics/turned.json"

/**
 * Loads and parses the bundled JSON assets once, caches in memory — same
 * load-once-cache-forever shape as [ExerciseMediaRepositoryImpl], but from a local asset
 * (always present, bundled with the app) instead of a downloaded dataset, so there is no
 * network/cache-file fallback chain here.
 */
@Singleton
class BiomechanicsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : BiomechanicsRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    private var archetypeInfoList: List<ArchetypeInfo>? = null
    private var buildTexts: List<BuildTexts>? = null
    private var manFigure: ManFigure? = null
    private var turnedMen: TurnedMen? = null
    private val pressMutex = Mutex()
    private val pressFigures = mutableMapOf<LiftType, PressFigure>()

    override suspend fun getBuildTexts(archetype: Archetype, lift: LiftType): BuildTexts =
        withContext(Dispatchers.IO) {
            loadBuildTexts().firstOrNull { it.isFor(archetype, lift) } ?: error("No texts for $archetype / $lift")
        }

    override suspend fun getArchetypeInfoList(): List<ArchetypeInfo> = withContext(Dispatchers.IO) {
        loadArchetypeInfo()
    }

    override fun getSupportedArchetypes(): List<Archetype> = Archetype.entries

    override suspend fun getManFigure(): ManFigure? = withContext(Dispatchers.IO) {
        mutex.withLock {
            manFigure ?: runCatching {
                val text = context.assets.open(SIDE_MAN_ASSET).bufferedReader().use { it.readText() }
                ManFigure(json.decodeFromString<SideManDrawing>(text))
            }.getOrNull().also { manFigure = it }
        }
    }

    override suspend fun getPressFigure(lift: LiftType): PressFigure? {
        val asset = when (lift) {
            LiftType.OVERHEAD_PRESS -> OVERHEAD_PRESS_ASSET
            LiftType.BENCH -> BENCH_PRESS_ASSET
            LiftType.SQUAT, LiftType.DEADLIFT -> return null
        }
        // A lock of its own: nothing else has to wait for a big file.
        return withContext(Dispatchers.IO) {
            pressMutex.withLock {
                pressFigures[lift] ?: runCatching {
                    val text = context.assets.open(asset).bufferedReader().use { it.readText() }
                    PressFigure(lift, json.decodeFromString<PressDrawing>(text))
                }.getOrNull()?.also { pressFigures[lift] = it }
            }
        }
    }

    override suspend fun getTurnedMen(): TurnedMen? = withContext(Dispatchers.IO) {
        mutex.withLock {
            turnedMen ?: runCatching {
                json.decodeFromString<TurnedMen>(context.assets.open(TURNED_ASSET).bufferedReader().use { it.readText() })
            }.getOrNull().also { turnedMen = it }
        }
    }

    override suspend fun getTurnedPicture(file: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { context.assets.open("biomechanics/$file").use { it.readBytes() } }.getOrNull()
    }

    private suspend fun loadArchetypeInfo(): List<ArchetypeInfo> = mutex.withLock {
        archetypeInfoList?.let { return it }
        val text = context.assets.open(ARCHETYPES_ASSET).bufferedReader().use { it.readText() }
        json.decodeFromString<List<ArchetypeInfo>>(text).also { archetypeInfoList = it }
    }

    private suspend fun loadBuildTexts(): List<BuildTexts> = mutex.withLock {
        buildTexts?.let { return it }
        val text = context.assets.open(TEXTS_ASSET).bufferedReader().use { it.readText() }
        json.decodeFromString<List<BuildTexts>>(text).also { buildTexts = it }
    }
}
