package com.saiyanstrong.presentation.screens.onboarding

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.R
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.PowerPanel
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.StageDrawings
import com.saiyanstrong.presentation.components.StageLine
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 5

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val gateState by viewModel.gateState.collectAsStateWithLifecycle()

    LaunchedEffect(gateState) {
        if (gateState is OnboardingGateState.SkipToHome) onFinished()
    }

    Box(Modifier.fillMaxSize().background(LocalManga.current.paper)) {
        if (gateState is OnboardingGateState.ShowOnboarding) {
            OnboardingPager(
                viewModel = viewModel,
                onFinished = {
                    viewModel.onFinished()
                    onFinished()
                }
            )
        }
    }
}

@Composable
private fun OnboardingPager(viewModel: OnboardingViewModel, onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val isSigningIn by viewModel.isSigningIn.collectAsStateWithLifecycle()
    val signInError by viewModel.signInError.collectAsStateWithLifecycle()
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val isLastPage = pagerState.currentPage == PAGE_COUNT - 1
    val skip = @Composable {
        if (!isLastPage) {
            TextButton(onClick = onFinished) {
                Text("Skip", style = SaiyanType.Body, color = LocalManga.current.muted)
            }
        }
    }
    val pages = @Composable { modifier: Modifier ->
        HorizontalPager(state = pagerState, modifier = modifier) { page ->
            when (page) {
                0 -> ZudonPage()
                1 -> LogSetsPage()
                2 -> EarnPowerPage(isCurrentPage = pagerState.currentPage == 2)
                3 -> EvolvePage()
                else -> FinalPage(
                    isSigningIn = isSigningIn,
                    signInError = signInError,
                    signedIn = signedIn,
                    onSignIn = { viewModel.onSignInClick(context) },
                    onBegin = onFinished
                )
            }
        }
    }
    val next = @Composable { modifier: Modifier ->
        if (!isLastPage) {
            MangaButton("Next", onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }, modifier = modifier)
        }
    }
    OnboardingLayout(skip, pages, next, indicator = { PageIndicator(PAGE_COUNT, pagerState.currentPage, it) })
}

/** With the phone on its side the buttons stand next to the page: under each other they would leave no room for a picture. */
@Composable
private fun OnboardingLayout(
    skip: @Composable () -> Unit,
    pages: @Composable (Modifier) -> Unit,
    next: @Composable (Modifier) -> Unit,
    indicator: @Composable (Modifier) -> Unit
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    if (maxWidth > maxHeight) {
        Row(Modifier.fillMaxSize()) {
            pages(Modifier.weight(1f).fillMaxHeight())
            Column(
                Modifier.width(180.dp).fillMaxHeight().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box { skip() }
                Column {
                    indicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    next(Modifier.fillMaxWidth())
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) { skip() }
            pages(Modifier.weight(1f))
            indicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
            next(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 20.dp))
        }
    }
}

@Composable
private fun PageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        repeat(pageCount) { index ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (index == currentPage) 10.dp else 7.dp)
                    .background(
                        if (index == currentPage) LocalManga.current.ink else LocalManga.current.muted,
                        CircleShape
                    )
            )
        }
    }
}

// ── The name ──────────────────────────────────────────────────────────────

/** The picture is as wide as the page. When the height isn't enough it gets smaller, so nothing of it is ever cut off. */
@Composable
private fun ZudonPage() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(
            painterResource(R.drawable.zudon_start), contentDescription = "ZUDON. A heavy bar hits the floor.",
            modifier = Modifier.weight(1f, fill = false).aspectRatio(ZUDON_PICTURE_RATIO)
        )
        Text(
            "The sound of heavy weight.", style = SaiyanType.Heading, color = LocalManga.current.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

private const val ZUDON_PICTURE_RATIO = 1080f / 1260f

// ── Page 1 — LOG YOUR SETS ────────────────────────────────────────────────

@Composable
private fun LogSetsPage() {
    val colors = LocalManga.current
    OnboardingPageScaffold(
        eyebrow = "Step 1 of 4",
        title = "Log your sets",
        body = "Every set, every rep, every kg — tracked in seconds."
    ) {
        MangaPanel("log your sets") {
            Text("Bench press (barbell)", style = SaiyanType.Heading, color = colors.ink)
            Spacer(Modifier.height(10.dp))
            MockRow(listOf("Set", "Previous", "kg", "Reps", ""), List(5) { colors.muted })
            MockSetRow(set = "1", prev = "80×8", kg = "82.5", reps = "8", done = true)
            MockSetRow(set = "2", prev = "80×8", kg = "82.5", reps = "7", done = true)
            MockSetRow(set = "3", prev = "—", kg = "82.5", reps = "", done = false)
        }
    }
}

private val MOCK_WIDTHS = listOf(0.7f, 1.6f, 1f, 1f, 0.6f)

@Composable
private fun MockRow(cells: List<String>, colors: List<Color>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { index, text ->
            Text(
                text, style = SaiyanType.Small, color = colors[index], textAlign = TextAlign.Center, maxLines = 1,
                modifier = Modifier.weight(MOCK_WIDTHS[index])
            )
        }
    }
}

@Composable
private fun MockSetRow(set: String, prev: String, kg: String, reps: String, done: Boolean) {
    val colors = LocalManga.current
    // A logged row is solid ink.
    val main = if (done) colors.onInk else colors.ink
    val second = if (done) colors.onInk else colors.muted
    val fill = if (done) colors.ink else Color.Transparent
    MockRow(
        listOf(set, prev, kg, reps, if (done) "✓" else ""), listOf(second, second, main, main, main),
        Modifier.padding(top = 4.dp).cutBox("mock set $set", fill, fill).padding(vertical = 6.dp)
    )
}

// ── Page 2 — EARN POWER ───────────────────────────────────────────────────

@Composable
private fun EarnPowerPage(isCurrentPage: Boolean) {
    var target by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            target = 0f
            delay(350)
            target = 0.68f
        }
    }
    val progress by animateFloatAsState(target, tween(900), label = "power")
    val stage = SaiyanStage.SSJ1
    val nextThreshold = SaiyanStage.SSJ2.threshold
    val power = PowerLevel(stage.threshold + ((nextThreshold - stage.threshold) * progress).toInt(), stage, nextThreshold, progress)

    OnboardingPageScaffold(
        eyebrow = "Step 2 of 4",
        title = "Earn power",
        body = "Every kg of volume you lift feeds your Power Level. Heavier sets, more reps, bigger score."
    ) {
        PowerPanel(power, minHeight = 320.dp)
        Spacer(Modifier.height(12.dp))
        StageLine(power)
    }
}

// ── Page 3 — EVOLVE ───────────────────────────────────────────────────────

@Composable
private fun EvolvePage() {
    OnboardingPageScaffold(
        eyebrow = "Step 3 of 4",
        title = "Get drawn in",
        body = "Cross each threshold and you reach the next stage, with a new drawing style."
    ) { StageDrawings() }
}

// ── Page 4 — final CTA ────────────────────────────────────────────────────

@Composable
private fun FinalPage(
    isSigningIn: Boolean,
    signInError: String?,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    onBegin: () -> Unit
) {
    val colors = LocalManga.current
    OnboardingPageScaffold(
        eyebrow = "Step 4 of 4",
        title = "Time to train",
        body = "Your first workout is one tap away."
    ) {
        MangaButton("Begin training", onBegin, Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        if (signedIn) {
            Text(
                "✓ Signed in — backups enabled", style = SaiyanType.Body, color = colors.ink,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
            )
        } else {
            SecondaryButton(
                if (isSigningIn) "Signing in…" else "Back up your power — sign in with Google", onSignIn,
                Modifier.fillMaxWidth(), enabled = !isSigningIn, seed = "sign in"
            )
            if (signInError != null) {
                Text(
                    signInError, style = SaiyanType.Small, color = colors.redText,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ── Shared page scaffold ──────────────────────────────────────────────────

/** In the middle of the screen, and it scrolls when it's longer (big text, a small phone, a phone on its side). */
@Composable
private fun OnboardingPageScaffold(
    eyebrow: String,
    title: String,
    body: String,
    content: @Composable () -> Unit
) {
    val colors = LocalManga.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(eyebrow, style = SaiyanType.Small, color = colors.muted)
        Spacer(Modifier.height(6.dp))
        FitText(title.uppercase(), SaiyanType.Display, colors.ink, maxLines = 2, centered = true)
        Spacer(Modifier.height(10.dp))
        Text(
            body, style = SaiyanType.Body, color = colors.muted,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(20.dp))
        content()
    }
}

@PreviewLightDark
@Preview(name = "Big text on a small phone", fontScale = 1.5f, widthDp = 320, heightDp = 568)
@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Preview(name = "On its side, big text", fontScale = 1.5f, widthDp = 640, heightDp = 312)
@Composable
private fun ZudonPreview() = SaiyanTheme {
    Box(Modifier.background(LocalManga.current.paper)) {
        OnboardingLayout(
            skip = { TextButton({}) { Text("Skip", style = SaiyanType.Body, color = LocalManga.current.muted) } }, pages = { Box(it) { ZudonPage() } },
            next = { MangaButton("Next", {}, it) }, indicator = { PageIndicator(PAGE_COUNT, 0, it) }
        )
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun LogSetsPreview() = SaiyanTheme { Box(Modifier.background(LocalManga.current.paper)) { LogSetsPage() } }

@PreviewLightDark
@Composable
private fun EvolvePreview() = SaiyanTheme { Box(Modifier.background(LocalManga.current.paper)) { EvolvePage() } }

@PreviewLightDark
@Composable
private fun FinalPreview() = SaiyanTheme {
    Box(Modifier.background(LocalManga.current.paper)) {
        FinalPage(isSigningIn = false, signInError = "Sign-in failed", signedIn = false, onSignIn = {}, onBegin = {})
    }
}
