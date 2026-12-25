package com.saiyanstrong.util.barpath

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import com.saiyanstrong.domain.util.BackLens

/** The lens of the back camera [cameraId]; null when it isn't on the back or gives no focal length or sensor size. */
internal fun CameraManager.readBackLens(cameraId: String): BackLens? = runCatching {
    val characteristics = getCameraCharacteristics(cameraId)
    val focalMm = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
    val sensor = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
    val isOnBack = characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
    if (!isOnBack || focalMm == null || sensor == null) null else BackLens(cameraId, focalMm.toDouble(), sensor.width.toDouble())
}.getOrNull()
