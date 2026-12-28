package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/**
 * The top of a panel: a flat box with text on speed lines on the left, the lift on the right. With big text only the box.
 * [corner] = buttons at the top right, next to the lift and never on it. An [art] of null is still loading.
 */
@Composable
fun LiftPicture(
    art: LiftArt?, seed: String, modifier: Modifier = Modifier, corner: (@Composable () -> Unit)? = null, text: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalManga.current
    val box = Modifier.padding(12.dp).cutBox(seed, colors.panel, colors.ink).padding(horizontal = 14.dp, vertical = 12.dp)
    if (isBigText()) {
        Row(modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f).then(box), content = text)
            corner?.let { Box(Modifier.padding(top = 12.dp, end = 12.dp)) { it() } }
        }
        return
    }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.weight(1.3f).fillMaxHeight().heightIn(min = 130.dp), contentAlignment = Alignment.CenterStart) {
            SpeedLines(Modifier.matchParentSize())
            Column(box, content = text)
        }
        if (art != null) ExercisePicture(art, Modifier.weight(1f).fillMaxHeight()) else Spacer(Modifier.weight(1f))
        corner?.let { Box(Modifier.padding(top = 12.dp, end = 12.dp, bottom = 12.dp)) { it() } }
    }
}

/** A line you can tap: a dark tile, a name with one or two lines under it, and maybe an arrow. */
@Composable
fun LiftRow(
    seed: String,
    title: String,
    detail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    arrow: ImageVector? = null,
    onClickLabel: String? = null,
    /** A small line above the title. */
    over: String? = null,
    detailLines: Int = 2,
    /** A line under the detail that is never cut off. */
    under: (@Composable () -> Unit)? = null,
    /** A few short words at the right edge. */
    end: (@Composable () -> Unit)? = null,
    tile: @Composable (Modifier) -> Unit
) {
    val colors = LocalManga.current
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).cutBox(seed, colors.panel, colors.ink, clip = true, inkRoom = InkRoom.InList)
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tile(Modifier.width(64.dp).fillMaxHeight())
        Column(Modifier.weight(1f).heightIn(min = 64.dp).padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.Center) {
            over?.let { Text(it, style = ZudonType.Small, color = colors.ink) }
            Text(title, style = ZudonType.Heading, color = colors.ink)
            detail?.let { Text(it, style = ZudonType.Small, color = colors.muted, maxLines = detailLines, overflow = TextOverflow.Ellipsis) }
            under?.invoke()
        }
        end?.invoke()
        arrow?.let { Icon(it, contentDescription = null, tint = colors.ink, modifier = Modifier.padding(end = 14.dp)) }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun LiftPartsPreview() = ZudonTheme {
    Column(Modifier.padding(12.dp)) {
        MangaPanel("picture") {
            LiftPicture(LiftArt(null, HeroPose.DEADLIFT), "picture title", corner = { SmallButton("⋮", {}) }) {
                FitText("Romanian Deadlift (Barbell)", ZudonType.Title, LocalManga.current.ink, maxLines = 4)
                Text("Target 3 × 8 at RPE 8", style = ZudonType.Small, color = LocalManga.current.ink)
            }
        }
        LiftRow("row", "Front squat", "3 × 6 at 110 kg", {}, arrow = Icons.Default.KeyboardArrowDown) { ExercisePicture(LiftArt(null, HeroPose.SQUAT), it, dark = true) }
        LiftRow("row 2", "Repeat last workout", "Bench press, row, dips, curl", {}, arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight) {
            DarkPlate(it)
        }
    }
}
