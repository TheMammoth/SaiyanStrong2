package com.saiyanstrong.util.barpath

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import com.saiyanstrong.domain.util.BackLens

/** The lenses behind the back camera [cameraId]: the ones inside it when it combines several, else the camera itself. */
internal fun CameraManager.readBackLenses(cameraId: String): List<BackLens> = runCatching {
    val characteristics = getCameraCharacteristics(cameraId)
    if (characteristics.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) return@runCatching emptyList()
    val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) characteristics.physicalCameraIds else emptySet()
    physicalIds.mapNotNull { readLens(cameraId, it) }.ifEmpty { listOfNotNull(readLens(cameraId, null)) }
}.getOrDefault(emptyList())

/** One lens; null when the phone gives no focal length or sensor size for it. */
internal fun CameraManager.readLens(cameraId: String, physicalId: String?): BackLens? = runCatching {
    val characteristics = getCameraCharacteristics(physicalId ?: cameraId)
    val focalMm = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
    val sensor = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
    if (focalMm == null || sensor == null) null
    else BackLens(cameraId, physicalId, focalMm.toDouble(), sensor.width.toDouble())
}.getOrNull()
