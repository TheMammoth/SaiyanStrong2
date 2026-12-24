package com.saiyanstrong.presentation.screens.onboarding

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.ScouterGauge
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 4

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val gateState by viewModel.gateState.collectAsStateWithLifecycle()

    LaunchedEffect(gateState) {
        if (gateState is OnboardingGateState.SkipToHome) onFinished()
    }

    Box(Modifier.fillMaxSize().background(MatteBlack)) {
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

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            if (pagerState.currentPage < PAGE_COUNT - 1) {
                TextButton(onClick = onFinished) {
                    Text("Skip", color = TextMuted, fontSize = 13.sp)
                }
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> LogSetsPage()
                1 -> EarnPowerPage(isCurrentPage = pagerState.currentPage == 1)
                2 -> EvolvePage()
                else -> FinalPage(
                    isSigningIn = isSigningIn,
                    signInError = signInError,
                    signedIn = signedIn,
                    onSignIn = { viewModel.onSignInClick(context) },
                    onBegin = onFinished
                )
            }
        }

        PageIndicator(
            pageCount = PAGE_COUNT,
            currentPage = pagerState.currentPage,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )

        if (pagerState.currentPage < PAGE_COUNT - 1) {
            SaiyanButton(
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 20.dp)
            ) {
                Text(
                    "Next",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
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
                        if (index == currentPage) NeonGreen else TextMuted,
                        CircleShape
                    )
            )
        }
    }
}

// ── Page 1 — LOG YOUR SETS ────────────────────────────────────────────────

@Composable
private fun LogSetsPage() {
    OnboardingPageScaffold(
        eyebrow = "Step 1 of 4",
        title = "LOG YOUR SETS",
        body = "Every set, every rep, every kg — tracked in seconds."
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Armor, ArmorShapeSmall)
                .border(1.dp, Hairline, ArmorShapeSmall)
                .padding(16.dp)
        ) {
            Text(
                "Bench press (barbell)",
                color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                MockHeaderCell("Set")
                MockHeaderCell("Previous")
                MockHeaderCell("kg")
                MockHeaderCell("Reps")
                MockHeaderCell("")
            }
            MockSetRow(set = "1", prev = "80×8", kg = "82.5", reps = "8", done = true)
            MockSetRow(set = "2", prev = "80×8", kg = "82.5", reps = "7", done = true)
            MockSetRow(set = "3", prev = "—", kg = "82.5", reps = "", done = false)
        }
    }
}

@Composable
private fun MockCell(text: String, color: Color) {
    Text(text, color = color, fontSize = 13.sp,
        modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
}

@Composable
private fun MockHeaderCell(text: String) {
    Text(
        text, color = TextMuted, fontSize = 13.sp, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center
    )
}

@Composable
private fun MockSetRow(set: String, prev: String, kg: String, reps: String, done: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (done) TextHigh else Color.Transparent, RoundedCornerShape(4.dp))
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // A logged row is solid ink.
        val main = if (done) LocalManga.current.onInk else TextHigh
        val second = if (done) LocalManga.current.onInk else TextMuted
        MockCell(set, second)
        MockCell(prev, second)
        MockCell(kg, main)
        MockCell(reps, main)
        Text(
            if (done) "✓" else "",
            color = main, fontSize = 13.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.width(48.dp), textAlign = TextAlign.Center
        )
    }
}

// ── Page 2 — EARN POWER ───────────────────────────────────────────────────

@Composable
private fun EarnPowerPage(isCurrentPage: Boolean) {
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            progress = 0f
            delay(350)
            progress = 0.68f
        }
    }

    OnboardingPageScaffold(
        eyebrow = "Step 2 of 4",
        title = "EARN POWER",
        body = "Every kg of volume you lift feeds your Power Level. Heavier sets, more reps, bigger score."
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ScouterGauge(
                powerCurrent = (35_000 * progress).toInt(),
                stageLabel = SaiyanStage.SSJ1.label,
                progressToNext = progress
            )
        }
    }
}

// ── Page 3 — EVOLVE ───────────────────────────────────────────────────────

@Composable
private fun EvolvePage() {
    OnboardingPageScaffold(
        eyebrow = "Step 3 of 4",
        title = "GET DRAWN IN",
        body = "Cross each threshold and you reach the next stage."
    ) {
        Column(Modifier.fillMaxWidth()) {
            SaiyanStage.entries.forEach { stage ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .background(Armor, ArmorShapeSmall)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stage.label.uppercase(),
                        color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black
                    )
                    Text(
                        "%,d".format(stage.threshold),
                        color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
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
    OnboardingPageScaffold(
        eyebrow = "Step 4 of 4",
        title = "TIME TO TRAIN",
        body = "Your first workout is one tap away."
    ) {
        Column(Modifier.fillMaxWidth()) {
            SaiyanButton(onClick = onBegin, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "▶  Begin training",
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            if (signedIn) {
                Text(
                    "✓ Signed in — backups enabled",
                    color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
            } else {
                TextButton(
                    onClick = onSignIn,
                    enabled = !isSigningIn,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isSigningIn) "SIGNING IN…" else "Back up your power — sign in with Google",
                        color = if (isSigningIn) TextMuted else PowerAmber,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (signInError != null) {
                    Text(
                        signInError, color = DangerRed, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// ── Shared page scaffold ──────────────────────────────────────────────────

@Composable
private fun OnboardingPageScaffold(
    eyebrow: String,
    title: String,
    body: String,
    content: @Composable () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(eyebrow, style = SaiyanType.Small, color = TextMuted)
        Spacer(Modifier.height(6.dp))
        Text(
            title, color = LocalSaiyanAccent.current, style = SaiyanType.Display,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            body, color = TextMuted, style = SaiyanType.Body,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(28.dp))
        content()
    }
}
