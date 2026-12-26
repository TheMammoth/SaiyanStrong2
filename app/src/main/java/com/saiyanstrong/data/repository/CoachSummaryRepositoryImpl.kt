package com.saiyanstrong.data.repository

import com.saiyanstrong.data.local.dao.CoachSummaryDao
import com.saiyanstrong.data.local.entity.CoachSummaryEntity
import com.saiyanstrong.data.remote.cloudCall
import com.saiyanstrong.domain.model.CoachSummaryRequest
import com.saiyanstrong.domain.model.VelocityAtHeight
import com.saiyanstrong.domain.repository.CoachSummaryRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Singleton
class CoachSummaryRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient,
    private val coachSummaryDao: CoachSummaryDao
) : CoachSummaryRepository {

    override suspend fun getSummary(request: CoachSummaryRequest): Result<String> = cloudCall {
        val payload = coachSummaryPayload(request)
        val hash = requestHash(payload)
        coachSummaryDao.getSummary(hash)?.let { return@cloudCall it }

        val response = supabaseClient.functions.invoke(function = FUNCTION_NAME, body = payload)
        val summary = Json.parseToJsonElement(response.bodyAsText()).jsonObject["summary"]
            ?.jsonPrimitive?.content?.trim()
        require(!summary.isNullOrEmpty()) { "empty summary" }
        coachSummaryDao.insert(CoachSummaryEntity(hash, summary, System.currentTimeMillis()))
        summary
    }

    companion object {
        const val FUNCTION_NAME = "vbt-summary"
    }
}

/**
 * The vbt-summary request body: numbers only — no video, no time series, no user data. Keys are in
 * a fixed order and values rounded, so the same rep always serializes (and hashes) identically.
 */
internal fun coachSummaryPayload(request: CoachSummaryRequest): JsonObject {
    val m = request.metrics
    return buildJsonObject {
        put("lift", request.lift)
        put("loadKg", round3(request.loadKg))
        put("rpe", request.rpe?.let { JsonPrimitive(round3(it.toDouble())) } ?: JsonNull)
        put("lifterFacesRight", request.lifterFacesRight)
        put("metrics", buildJsonObject {
            put("romCm", round3(m.romCm))
            put("fullLockoutCm", round3(m.fullLockoutCm))
            put("meanConcentricVelocityMs", round3(m.meanConcentricVelocityMs))
            put("concentricDurationMs", (m.concentricEndMs - m.liftOffMs).coerceAtLeast(0))
            put("peakVelocity", velocityJson(m.peakVelocity))
            put("stickingPoint", m.stickingPoint?.let(::velocityJson) ?: JsonNull)
            put("secondPeak", m.secondPeak?.let(::velocityJson) ?: JsonNull)
            put("driftMinCm", round3(m.driftMinCm))
            put("driftMaxCm", round3(m.driftMaxCm))
            put("eccentricDurationMs", m.eccentricDurationMs?.let { JsonPrimitive(it) } ?: JsonNull)
            put("peakEccentricVelocityMs", m.peakEccentricVelocityMs?.let { JsonPrimitive(round3(it)) } ?: JsonNull)
        })
    }
}

/** SHA-256 (hex) of the serialized payload — the cache key for one rep request. */
internal fun requestHash(payload: JsonObject): String =
    MessageDigest.getInstance("SHA-256").digest(payload.toString().toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun velocityJson(v: VelocityAtHeight) = buildJsonObject {
    put("velocityMs", round3(v.velocityMs))
    put("heightCm", round3(v.heightCm))
}

private fun round3(value: Double): Double = (value * 1000.0).roundToLong() / 1000.0
