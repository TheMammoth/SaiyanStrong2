package com.saiyanstrong.presentation.screens.coach

import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.TextHigh
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.CoachLink
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.TextMuted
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

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(snackbarData = data, containerColor = SaiyanGray, contentColor = TextHigh, actionColor = NeonGreen)
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MatteBlack)
                
                .padding(padding)
        ) {
            ScreenHeader(title = "Coach mode", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (uiState.isCoach) {
                    SaiyanButton(
                        onClick = onViewDashboard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View coach dashboard", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }

                    CoachSectionHeader("Invite an athlete")
                    Text(
                        "Generate a code and share it with an athlete. Once they redeem it and consent, " +
                            "you'll be able to see their training history from the Coach Dashboard.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    uiState.generatedCode?.let { code ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Armor, ArmorShapeSmall)
                                .border(1.dp, Hairline, ArmorShapeSmall)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(code, color = NeonGreen, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text(
                                "Share", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Join me as an athlete on SaiyanStrong! Enter this coach invite code in Settings → Coach Mode: $code")
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share invite code"))
                                }
                            )
                        }
                    }
                    SaiyanButton(
                        onClick = viewModel::onGenerateInviteCode,
                        enabled = !uiState.isGeneratingCode,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (uiState.isGeneratingCode) "GENERATING…"
                            else if (uiState.generatedCode != null) "Generate new code" else "Generate code",
                            fontWeight = FontWeight.Black, fontSize = 13.sp
                        )
                    }
                } else if (!uiState.isLoadingStatus) {
                    CoachSectionHeader("Become a coach")
                    Text(
                        "Manage athletes, see their training history, and push them workout templates. " +
                            "Checkout happens on the web — the app never handles payment.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SaiyanButton(
                                onClick = {
                                    viewModel.checkoutUrl("monthly")?.let { url ->
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("€12 / month", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            SaiyanButton(
                                onClick = {
                                    viewModel.checkoutUrl("annual")?.let { url ->
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("€120 / year", fontWeight = FontWeight.Black, fontSize = 13.sp)
                            }
                        }
                    }
                }

                CoachSectionHeader("HAVE AN INVITE CODE?")
                Text(
                    "Entering a coach's code lets them see your training history until you revoke it.",
                    color = TextMuted, fontSize = 13.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(Armor, ArmorShapeSmall)
                            .border(1.dp, TextHigh.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        BasicTextField(
                            value = uiState.redeemCodeInput,
                            onValueChange = viewModel::onRedeemCodeInputChange,
                            singleLine = true,
                            textStyle = TextStyle(color = TextHigh, fontSize = 15.sp),
                            cursorBrush = SolidColor(NeonGreen),
                            decorationBox = { inner ->
                                if (uiState.redeemCodeInput.isEmpty()) {
                                    Text("Code", color = TextMuted, fontSize = 15.sp)
                                }
                                inner()
                            }
                        )
                    }
                    SaiyanButton(
                        onClick = viewModel::onRequestRedeem,
                        enabled = !uiState.isRedeeming && uiState.redeemCodeInput.isNotBlank()
                    ) {
                        Text(if (uiState.isRedeeming) "…" else "Redeem", fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }

                CoachSectionHeader("Linked coaches")
                when {
                    uiState.isLoadingLinkedCoaches -> Text("Loading…", color = TextMuted, fontSize = 13.sp)
                    uiState.linkedCoaches.isEmpty() -> Text(
                        "You haven't linked to a coach yet.",
                        color = TextMuted, fontSize = 13.sp
                    )
                    else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.linkedCoaches.forEach { link -> LinkedCoachRow(link) { linkPendingRevoke = link } }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkedCoachRow(link: CoachLink, onRevoke: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Armor, ArmorShapeSmall)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                link.coachDisplayName ?: link.coachEmail ?: "Coach",
                color = TextHigh, fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "Linked ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(link.linkedAtMs))}",
                color = TextMuted, fontSize = 13.sp
            )
        }
        Text(
            "Revoke", color = DangerRed, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onRevoke)
        )
    }
}

@Composable
private fun CoachSectionHeader(title: String) {
    Text(title, style = SaiyanType.Heading, color = TextHigh, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ConsentDialog(code: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SaiyanGray,
        titleContentColor = TextHigh,
        textContentColor = TextMuted,
        title = { Text("Share your training data?", fontWeight = FontWeight.Black, fontSize = 16.sp) },
        text = {
            Text(
                "Redeeming code \"$code\" will let that coach see your workout history, exercise records, " +
                    "charts, and Power Level — starting now, until you revoke it. You can revoke access " +
                    "anytime from Settings → Coach Mode → Linked Coaches.",
                fontSize = 13.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Link & share", color = PowerAmber, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    )
}
