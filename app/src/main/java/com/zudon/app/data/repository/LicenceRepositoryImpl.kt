package com.zudon.app.data.repository

import android.content.Context
import com.zudon.app.domain.model.Licence
import com.zudon.app.domain.repository.LicenceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private const val FOLDER = "licences"

/** A file of assets/licences, the same as in docs/licences. */
internal enum class LicenceFile(val fileName: String, val title: String, val usedFor: String) {
    EXERCISES("MIT-TalktoFit3DExercises.txt", "TalktoFit 3D Exercises", "The movements, the body and the weights in the pictures of the exercises"),
    MACHINES("MIT-gym3d.txt", "gym3d", "The machines and benches in the pictures of the exercises"),
    BELL("MIT-BoxingClock.txt", "BoxingClock", "The bell at the end of the rest"),
    POTTA("OFL-PottaOne.txt", "Potta One", "The font of titles and numbers"),
    DELA("OFL-DelaGothicOne.txt", "Dela Gothic One", "The letters ZUDON in the opening of a recap"),
    ZEN("OFL-ZenKakuGothicNew.txt", "Zen Kaku Gothic New", "The font of all other text"),
    VIDEO_FONTS("OFL-Bangers-ChakraPetch.txt", "Bangers and Chakra Petch", "The fonts of the numbers on a video")
}

@Singleton
class LicenceRepositoryImpl @Inject constructor(@ApplicationContext private val context: Context) : LicenceRepository {
    override suspend fun getAll(): List<Licence> = withContext(Dispatchers.IO) {
        LicenceFile.entries.map { file ->
            Licence(file.title, file.usedFor, context.assets.open("$FOLDER/${file.fileName}").bufferedReader().use { it.readText() })
        }
    }
}
