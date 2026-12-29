package com.zudon.app.domain.util

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The bones that move the man's drawing. [fileName] = the name in side_man.json. */
enum class ManBone(val fileName: String) {
    THIGH("thigh"), SHIN("shin"), FOOT("foot"), BACK("back"), HEAD("head"), UPPER_ARM("upperArm"), FOREARM("forearm"), HAND("hand");

    companion object {
        fun of(fileName: String): ManBone = entries.first { it.fileName == fileName }
    }
}

/** The head in the drawing, as seen from the back: [ManBones.putHead] puts it on the back of a pose. */
class HeadRest(
    /** From the shoulder to the neck: along the back, and to the left of it. */
    val neckAlong: Double, val neckLeft: Double,
    /** From the neck to the top of the head. */
    val x: Double, val y: Double,
    /** How far the back leans in the drawing, clockwise from straight up. */
    val backRadians: Double
)

/**
 * Where the bones are in a pose: start, direction and length, by [ManBone.ordinal]. One for each picture and filled again for
 * every frame, so nothing new is made while he moves.
 */
class ManBones {
    val fromX = DoubleArray(ManBone.entries.size)
    val fromY = DoubleArray(ManBone.entries.size)
    val directionX = DoubleArray(ManBone.entries.size)
    val directionY = DoubleArray(ManBone.entries.size)
    val length = DoubleArray(ManBone.entries.size)

    /** All bones but the head. [kneeBack] and [ankleBack]: how far the other leg stands behind this one, in cm. */
    fun put(pose: ManPose, kneeBack: Double = 0.0, ankleBack: Double = 0.0) {
        val hipX = pose.hip.x
        val hipY = pose.hip.y
        val kneeX = pose.knee.x - kneeBack
        val ankleX = pose.ankle.x - ankleBack
        put(ManBone.THIGH, hipX, hipY, kneeX, pose.knee.y)
        put(ManBone.SHIN, kneeX, pose.knee.y, ankleX, pose.ankle.y)
        put(ManBone.FOOT, ankleX, pose.ankle.y, ankleX + FOOT * pose.footShare, pose.ankle.y)

        val backX = pose.shoulder.x - hipX
        val backY = pose.shoulder.y - hipY
        val back = hypot(backX, backY).coerceAtLeast(TINY)
        val forward = if (pose.isBarOnBack) SHOULDER_FORWARD_SQUAT else 0.0
        val shoulderX = hipX + backX * SHOULDER_SHARE + backY / back * forward
        val shoulderY = hipY + backY * SHOULDER_SHARE - backX / back * forward
        put(ManBone.BACK, hipX, hipY, shoulderX, shoulderY)

        val barX = pose.bar.x
        val barY = pose.bar.y
        val elbowX: Double
        val elbowY: Double
        val wristX: Double
        val wristY: Double
        if (pose.isBarOnBack) {
            elbowX = SideMan.elbowX(pose)
            elbowY = SideMan.elbowY(pose)
            wristX = elbowX + (barX - elbowX) * WRIST_SHARE
            wristY = elbowY + (barY - elbowY) * WRIST_SHARE
        } else {
            val armX = barX - shoulderX
            val armY = barY - shoulderY
            val arm = hypot(armX, armY).coerceAtLeast(TINY)
            elbowX = shoulderX + armX / 2 - armY / arm * ELBOW_BACK
            elbowY = shoulderY + armY / 2 + armX / arm * ELBOW_BACK
            wristX = barX - armX / arm * WRIST_TO_BAR
            wristY = barY - armY / arm * WRIST_TO_BAR
        }
        put(ManBone.UPPER_ARM, shoulderX, shoulderY, elbowX, elbowY)
        put(ManBone.FOREARM, elbowX, elbowY, wristX, wristY)
        val forearm = ManBone.FOREARM.ordinal
        put(ManBone.HAND, wristX, wristY, wristX + directionX[forearm] * HAND, wristY + directionY[forearm] * HAND)
    }

    /** After [put]: the neck goes with the back, the head turns only half as far. */
    fun putHead(rest: HeadRest) {
        val back = ManBone.BACK.ordinal
        val x = directionX[back]
        val y = directionY[back]
        val neckX = fromX[back] + x * (length[back] + rest.neckAlong) - y * rest.neckLeft
        val neckY = fromY[back] + y * (length[back] + rest.neckAlong) + x * rest.neckLeft
        val turn = (atan2(x, y) - rest.backRadians) * HEAD_TURN
        val cos = cos(turn)
        val sin = sin(turn)
        put(ManBone.HEAD, neckX, neckY, neckX + rest.x * cos + rest.y * sin, neckY - rest.x * sin + rest.y * cos)
    }

    private fun put(bone: ManBone, x: Double, y: Double, toX: Double, toY: Double) {
        val index = bone.ordinal
        val long = hypot(toX - x, toY - y).coerceAtLeast(TINY)
        fromX[index] = x
        fromY[index] = y
        directionX[index] = (toX - x) / long
        directionY[index] = (toY - y) / long
        length[index] = long
    }

    companion object {
        /** How far the leg on the other side stands behind. */
        const val FAR_KNEE_BACK = 4.0
        const val FAR_ANKLE_BACK = 5.0
        private const val TINY = 1e-6
        private const val FOOT = 10.0
        private const val HAND = 5.0
        private const val SHOULDER_SHARE = 0.95
        private const val SHOULDER_FORWARD_SQUAT = 4.5
        private const val WRIST_SHARE = 0.8
        private const val WRIST_TO_BAR = 7.0
        private const val ELBOW_BACK = 1.0
        private const val HEAD_TURN = 0.5
    }
}
