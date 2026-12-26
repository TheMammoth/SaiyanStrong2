package com.saiyanstrong.domain.util

// What the questions say about videos. Pure.

/** "2 videos, 1 not analysed yet"; null = there are none. [videos] = all of them, [toAnalyse] = how many aren't analysed. */
fun videosText(videos: Int, toAnalyse: Int): String? = when {
    videos <= 0 -> null
    toAnalyse <= 0 -> videoCount(videos)
    toAnalyse >= videos -> "${videoCount(videos)}, not analysed yet"
    else -> "${videoCount(videos)}, $toAnalyse not analysed yet"
}

/** "2 videos to analyse" */
fun toAnalyseText(count: Int): String = "${videoCount(count)} to analyse"

/** In the list on Home; [size] = "80 MB" */
fun oldClipsQuestion(count: Int, size: String): String =
    if (count == 1) "1 video is older than 14 days ($size). Delete it?" else "$count videos are older than 14 days ($size). Delete them?"

fun videoCount(count: Int): String = if (count == 1) "1 video" else "$count videos"
