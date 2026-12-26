package com.saiyanstrong.presentation.screens.coach

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.CoachLink
import com.saiyanstrong.presentation.components.COACH_PURCHASE_READY
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DeleteButton
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import java.text.DateFormat
import java.util.Date

@Composable
fun CoachSettingsScreen(
    onBack: () -> Unit,
    onViewDashboard: () -> Unit = {},
    viewModel: CoachSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var linkPendingRevoke by remember { mutableStateOf<CoachLink?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    if (uiState.showConsentDialog) {
        ConsentDialog(
            code = uiState.redeemCodeInput,
            onConfirm = viewModel::onConfirmRedeem,
            onDismiss = viewModel::onDismissConsent
        )
    }

    linkPendingRevoke?.let { link ->
        ConfirmDialog(
            title = "REVOKE COACH ACCESS?",
            message = "${link.coachDisplayName ?: link.coachEmail ?: "This coach"} will immediately lose access to your training history.",
            confirmLabel = "Revoke",
            onConfirm = { viewModel.onRevokeLink(link.linkId) },
            onDismiss = { linkPendingRevoke = null }
        )
    }

    CoachSettingsContent(
        uiState, snackbarHostState, onBack, onViewDashboard,
        onShareCode = { code ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Join me as an athlete on ZUDON! Enter this coach invite code in Settings → Coach Mode: $code")
            }
            context.startActivity(Intent.createChooser(intent, "Share invite code"))
        },
        onGenerateCode = viewModel::onGenerateInviteCode,
        onBuy = { period ->
            viewModel.checkoutUrl(period)?.let { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        },
        onRedeemCodeChange = viewModel::onRedeemCodeInputChange,
        onRedeem = viewModel::onRequestRedeem,
        onRevoke = { linkPendingRevoke = it }
    )
}

@Composable
private fun CoachSettingsContent(
    uiState: CoachSettingsUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onViewDashboard: () -> Unit,
    onShareCode: (String) -> Unit,
    onGenerateCode: () -> Unit,
    /** "monthly" or "annual" */
    onBuy: (String) -> Unit,
    onRedeemCodeChange: (String) -> Unit,
    onRedeem: () -> Unit,
    onRevoke: (CoachLink) -> Unit,
) {
    Scaffold(snackbarHost = { CoachSnackbars(snackbarHostState) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = "Coach mode", onBack = onBack)

            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(SaiyanSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Section)
            ) {
                if (uiState.isCoach) {
                    MangaButton("View coach dashboard", onViewDashboard, Modifier.fillMaxWidth())
                    InviteSection(uiState, onShareCode, onGenerateCode)
                } else if (COACH_PURCHASE_READY && !uiState.isLoadingStatus) {
                    BecomeCoachSection(onBuy)
                }
                RedeemSection(uiState, onRedeemCodeChange, onRedeem)
                LinkedCoachesSection(uiState, onRevoke)
            }
        }
    }
}

@Composable
private fun CoachSection(title: String, hint: String? = null, content: @Composable () -> Unit) {
    val colors = LocalManga.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text(title, style = SaiyanType.Title, color = colors.ink)
            hint?.let { Text(it, style = SaiyanType.Small, color = colors.muted) }
        }
        content()
    }
}

@Composable
private fun InviteSection(uiState: CoachSettingsUiState, onShareCode: (String) -> Unit, onGenerateCode: () -> Unit) = CoachSection(
    "Invite an athlete",
    "Generate a code and share it with an athlete. Once they redeem it and consent, " +
        "you'll be able to see their training history from the Coach Dashboard."
) {
    val colors = LocalManga.current
    uiState.generatedCode?.let { code ->
        Row(
            Modifier.fillMaxWidth().cutBox("invite code", colors.panel, colors.ink).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            FitText(code, SaiyanType.Title, colors.ink, Modifier.weight(1f))
            SmallButton("Share", { onShareCode(code) })
        }
    }
    SecondaryButton(
        if (uiState.isGeneratingCode) "Generating…" else if (uiState.generatedCode != null) "Generate new code" else "Generate code",
        onGenerateCode, Modifier.fillMaxWidth(), enabled = !uiState.isGeneratingCode, seed = "generate code"
    )
}

/** Both prices look the same: neither is the one to pick. */
@Composable
private fun BecomeCoachSection(onBuy: (String) -> Unit) = CoachSection(
    "Become a coach",
    "Manage athletes, see their training history, and push them workout templates. " +
        "Checkout happens on the web — the app never handles payment."
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallButton("€12 / month", { onBuy("monthly") }, Modifier.weight(1f).fillMaxHeight(), solid = true)
        SmallButton("€120 / year", { onBuy("annual") }, Modifier.weight(1f).fillMaxHeight(), solid = true)
    }
}

@Composable
private fun RedeemSection(uiState: CoachSettingsUiState, onCodeChange: (String) -> Unit, onRedeem: () -> Unit) = CoachSection(
    "Have an invite code?", "Entering a coach's code lets them see your training history until you revoke it."
) {
    val field = @Composable { modifier: Modifier ->
        MangaTextField(uiState.redeemCodeInput, onCodeChange, modifier, placeholder = "Code")
    }
    val button = @Composable { modifier: Modifier ->
        SecondaryButton(
            if (uiState.isRedeeming) "…" else "Redeem", onRedeem, modifier,
            enabled = !uiState.isRedeeming && uiState.redeemCodeInput.isNotBlank(), seed = "redeem"
        )
    }
    if (isBigText()) {
        field(Modifier.fillMaxWidth())
        button(Modifier.fillMaxWidth())
    } else {
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            field(Modifier.weight(1f))
            button(Modifier)
        }
    }
}

@Composable
private fun LinkedCoachesSection(uiState: CoachSettingsUiState, onRevoke: (CoachLink) -> Unit) = CoachSection("Linked coaches") {
    val colors = LocalManga.current
    when {
        uiState.isLoadingLinkedCoaches -> Text("Loading…", style = SaiyanType.Body, color = colors.muted)
        uiState.linkedCoaches.isEmpty() -> Text("You haven't linked to a coach yet.", style = SaiyanType.Body, color = colors.muted)
        else -> uiState.linkedCoaches.forEach { link -> LinkedCoachRow(link) { onRevoke(link) } }
    }
}

@Composable
private fun LinkedCoachRow(link: CoachLink, onRevoke: () -> Unit) {
    val colors = LocalManga.current
    val bigText = isBigText()
    Row(
        Modifier.fillMaxWidth().cutBox("coach ${link.linkId}", colors.panel, colors.ink).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(link.coachDisplayName ?: link.coachEmail ?: "Coach", style = SaiyanType.Heading, color = colors.ink)
            Text(
                "Linked ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(link.linkedAtMs))}",
                style = SaiyanType.Small, color = colors.muted
            )
            if (bigText) DeleteButton("Revoke", onRevoke, Modifier.padding(top = 8.dp))
        }
        if (!bigText) DeleteButton("Revoke", onRevoke)
    }
}

@Composable
private fun ConsentDialog(code: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = MangaDialog(
    "Share your training data?", onDismiss,
    buttons = {
        SmallButton("Cancel", onDismiss, Modifier.weight(1f))
        SmallButton("Link & share", onConfirm, Modifier.weight(1f), solid = true)
    }
) {
    Text(
        "Redeeming code \"$code\" will let that coach see your workout history, exercise records, " +
            "charts, and Power Level — starting now, until you revoke it. You can revoke access " +
            "anytime from Settings → Coach Mode → Linked Coaches.",
        style = SaiyanType.Body, color = LocalManga.current.ink
    )
}

@Composable
private fun PreviewPage(uiState: CoachSettingsUiState) = SaiyanTheme {
    CoachSettingsContent(uiState, SnackbarHostState(), {}, {}, {}, {}, {}, {}, {}, {})
}

@ScreenPreviews
@Composable
private fun CoachPreview() = PreviewPage(CoachSettingsUiState(isLoadingStatus = false, isCoach = true, generatedCode = "K7QX2M9P"))

@ScreenPreviews
@Composable
private fun NotACoachPreview() = PreviewPage(
    CoachSettingsUiState(
        isLoadingStatus = false, redeemCodeInput = "K7QX",
        linkedCoaches = listOf(CoachLink("1", "1", "a.very.long.address@example.com", null, 1_760_000_000_000))
    )
)
