package com.saiyanstrong.presentation.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

/** A one-line text field in the app's style; [keyboardType] picks the keyboard. */
@Composable
fun ArmorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) {
    val accent = LocalSaiyanAccent.current
    OutlinedTextField(
        value = value, onValueChange = onValueChange, singleLine = singleLine, textStyle = SaiyanType.Body, shape = ChipShape,
        label = { Text(label, style = SaiyanType.Small) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent, unfocusedBorderColor = Hairline, focusedTextColor = TextHigh, unfocusedTextColor = TextHigh,
            focusedContainerColor = ArmorRaised, unfocusedContainerColor = ArmorRaised, cursorColor = accent,
            focusedLabelColor = accent, unfocusedLabelColor = TextMuted
        ),
        modifier = modifier
    )
}

/** Reads a typed number; a comma works as the decimal point. */
fun String.toNumberOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
