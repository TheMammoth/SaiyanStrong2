package com.zudon.app.data.repository

import android.content.Context
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeAnimation
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.SideManDrawing
import com.zudon.app.domain.model.TurnedMen
import com.zudon.app.domain.repository.BiomechanicsRepository
import com.zudon.app.domain.util.ManFigure
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val ARCHETYPES_ASSET = "biomechanics/archetypes.json"
private const val KEYFRAMES_SQUAT_ASSET = "biomechanics/keyframes_squat.json"
private const val KEYFRAMES_DEADLIFT_ASSET = "biomechanics/keyframes_deadlift.json"
private const val KEYFRAMES_OHP_ASSET = "biomechanics/keyframes_ohp.json"
private const val KEYFRAMES_BENCH_ASSET = "biomechanics/keyframes_bench.json"
private const val SIDE_MAN_ASSET = "biomechanics/side_man.json"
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
    private var animations: List<ArchetypeAnimation>? = null
    private var manFigure: ManFigure? = null
    private var turnedMen: TurnedMen? = null

    override suspend fun getAnimation(archetype: Archetype, lift: LiftType): ArchetypeAnimation =
        withContext(Dispatchers.IO) {
            loadAnimations().firstOrNull { it.archetype == archetype && it.lift == lift }
                ?: error("No biomechanics keyframe content for $archetype / $lift")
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

    private suspend fun loadAnimations(): List<ArchetypeAnimation> = mutex.withLock {
        animations?.let { return it }
        val squat = readAnimationsAsset(KEYFRAMES_SQUAT_ASSET)
        // Each lift's asset is read defensively — a not-yet-authored lift (a missing file) just
        // means "no content for that lift yet," not an error.
        val deadlift = runCatching { readAnimationsAsset(KEYFRAMES_DEADLIFT_ASSET) }.getOrDefault(emptyList())
        val overheadPress = runCatching { readAnimationsAsset(KEYFRAMES_OHP_ASSET) }.getOrDefault(emptyList())
        val bench = runCatching { readAnimationsAsset(KEYFRAMES_BENCH_ASSET) }.getOrDefault(emptyList())
        (squat + deadlift + overheadPress + bench).also { animations = it }
    }

    private fun readAnimationsAsset(assetPath: String): List<ArchetypeAnimation> {
        val text = context.assets.open(assetPath).bufferedReader().use { it.readText() }
        return json.decodeFromString(text)
    }
}
