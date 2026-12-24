package com.saiyanstrong.domain.model

/** What goes into a posted video (remembered). [showLabel] = the line with the lift and weight, and PR. */
data class PostVideoOptions(
    val wholeClip: Boolean = true,
    val showNumbers: Boolean = true,
    val showLabel: Boolean = true,
)
