package com.zudon.app.domain.util

import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.math.abs

/** What has to fit into a picture of a man, in cm. */
data class PressView(
    /** From his feet to over the plates, in the highest of both ends of the rep. */
    val highCm: Double,
    /** From the middle to the toe that is further out. */
    val toeCm: Double,
    /** Width of the drawn picture. */
    val spanCm: Double
) {
    /** Room for both, equally big. */
    fun with(other: PressView) = PressView(maxOf(highCm, other.highCm), maxOf(toeCm, other.toeCm), maxOf(spanCm, other.spanCm))

    /** Px for a cm, so he never leaves the picture. */
    fun scale(width: Float, height: Float): Float =
        minOf(minOf(width, height) / spanCm, height * HIGH_SHARE / highCm, width * TOE_SHARE / toeCm).toFloat()

    companion object {
        /** The feet stand this share of the height over the bottom edge. */
        const val FLOOR_SHARE = 0.065f
        private const val HIGH_SHARE = 0.925
        private const val TOE_SHARE = 0.47
    }
}

/**
 * One man with his own [lengths] doing a press. His joints are worked out when he's made; the points of a picture when it's
 * asked for the first time, and then they are kept. Make him and ask for pictures away from the main thread.
 */
class PressMan(val figure: PressFigure, val lengths: PressLengths) {
    private val poses = Array(PressFigure.FRAMES) { PressPoser.pose(figure, it, lengths) }
    private val pictures = AtomicReferenceArray<PressPicture?>(PressFigure.FRAMES)

    /** Null = not worked out yet. */
    fun readyPicture(frame: Int): PressPicture? = pictures.get(frame)

    fun picture(frame: Int): PressPicture =
        pictures.get(frame) ?: PressPoints.of(figure, frame, poses[frame]).also { pictures.set(frame, it) }

    /** All pictures, so that none has to be waited for. */
    fun prepare() = repeat(PressFigure.FRAMES) { picture(it) }

    /** The middle of the bar, and the floor under it. */
    fun barAt(frame: Int): FlatPoint = figure.camera.placeOf(poses[frame].joints.bar)

    fun floorAt(frame: Int): FlatPoint = figure.camera.placeOf(Vec(0.0, figure.floor, poses[frame].joints.bar.z))

    /** The near end of the bar through the whole rep. */
    val way: List<FlatPoint> = poses.map { it.joints.bar.let { bar -> figure.camera.placeOf(Vec(NEAR_END, bar.y, bar.z)) } }

    /** Straight up from the lowest point of [way], as high as it goes. */
    val straightUp: Pair<FlatPoint, FlatPoint> = poses.map { it.joints.bar }.let { bars ->
        val low = bars.minBy { it.y }
        figure.camera.placeOf(Vec(NEAR_END, low.y, low.z)) to figure.camera.placeOf(Vec(NEAR_END, bars.maxOf { it.y }, low.z))
    }

    /** The lowest toe at the first picture: he stands with it on the bottom of the picture. */
    val feetY: Float = lowestToe(poses.first())

    val view: PressView = listOf(poses.first(), poses.last()).let { ends ->
        PressView(
            highCm = ends.maxOf { pose ->
                val bar = pose.joints.bar
                val top = listOf(PLATE_OUT, -PLATE_OUT).maxOf { figure.camera.placeOf(Vec(it, bar.y + PLATE_UP, bar.z)).y }
                (top - lowestToe(pose) + OVER_PLATE_CM).toDouble()
            },
            toeCm = ends.maxOf { pose -> toesOf(pose).maxOf { abs(it.x) } }.toDouble(), spanCm = figure.camera.spanCm
        )
    }

    private fun toesOf(pose: PressPose) = listOf(pose.joints.left.toe, pose.joints.right.toe).map(figure.camera::placeOf)

    private fun lowestToe(pose: PressPose): Float = toesOf(pose).minOf { it.y }

    /** How far the bar moves up in the drawing, in metres of the drawn man. */
    private val travel: Double = abs(poses.first().joints.bar.y - poses.last().joints.bar.y)

    /** cm of a body of his height for a metre of the drawn man. */
    private val realCm = lengths.heightCm / PressPoser.DRAWN_HEIGHT

    /** The app's normal distance for his height, times how much further the bar moves than the bar of a balanced man. */
    val wayCm: Double = travel / travelOf(figure, PressLengths(heightCm = lengths.heightCm)) *
        lengths.heightCm * if (figure.isBench) BENCH_SHARE else PRESS_SHARE

    val gripCm: Double = lengths.gripCm ?: (2 * poses.first().grip * realCm)

    /** Forward or back from the shoulders to the bar. */
    fun barToShoulderCm(frame: Int): Double = poses[frame].joints.let { abs(it.bar.z - it.left.shoulder.z) * realCm }

    internal fun jointsAt(frame: Int): PressJoints = poses[frame].joints

    private companion object {
        /** Where the near end of the bar is, and a plate: to the side and over the bar. In metres. */
        const val NEAR_END = -1.1
        const val PLATE_OUT = 0.78
        const val PLATE_UP = 0.24
        const val OVER_PLATE_CM = 5f
        /** The app's normal distance as a share of the height. */
        const val BENCH_SHARE = 0.20
        const val PRESS_SHARE = 0.332

        fun travelOf(figure: PressFigure, lengths: PressLengths): Double = abs(
            PressPoser.pose(figure, 0, lengths).joints.bar.y - PressPoser.pose(figure, PressFigure.FRAMES - 1, lengths).joints.bar.y
        )
    }
}
