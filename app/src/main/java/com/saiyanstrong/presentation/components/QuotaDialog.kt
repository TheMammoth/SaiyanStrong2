package com.saiyanstrong.presentation.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** Stays false until coach mode can be bought: then "Become a coach" and "Upgrade" come back. Coaches and codes work either way. */
const val COACH_PURCHASE_READY = false

/** All free video analyses of this month are used. [more] = what the user can still do. */
@Composable
fun QuotaDialog(limit: Int, onUpgrade: () -> Unit, onDismiss: () -> Unit, more: String = "") {
    val used = "You've used all $limit free bar speed analyses this month."
    if (COACH_PURCHASE_READY) ConfirmDialog(
        title = "Free limit reached",
        message = "$used Coach unlocks unlimited analyses. $more".trim(),
        confirmLabel = "Upgrade",
        onConfirm = onUpgrade,
        onDismiss = onDismiss
    )
    else MangaDialog("Free limit reached", onDismiss, buttons = { SmallButton("OK", onDismiss, Modifier.weight(1f), solid = true) }) {
        Text("$used You get new ones on the 1st. $more".trim(), style = SaiyanType.Body, color = LocalManga.current.ink)
    }
}
