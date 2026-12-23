package com.saiyanstrong.util.barpath

import org.opencv.android.OpenCVLoader

/**
 * One-time OpenCV native-runtime init. The Maven Central AAR
 * self-contains its native libraries (since 4.9.0), so [OpenCVLoader.initLocal] loads them with no
 * OpenCV Manager app. Guarded and idempotent — every native call is gated on
 * [ensureInitialized] returning true, so a device where init fails degrades to "couldn't track"
 * rather than crashing.
 */
object OpenCvInitializer {

    @Volatile
    private var initialized: Boolean? = null

    /** Loads the OpenCV native libs once; caches the result. False if the device can't load them. */
    @Synchronized
    fun ensureInitialized(): Boolean {
        initialized?.let { return it }
        val ok = try {
            OpenCVLoader.initLocal()
        } catch (t: Throwable) {
            false
        }
        initialized = ok
        return ok
    }
}
