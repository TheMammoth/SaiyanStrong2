package com.zudon.app.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** A text field with a [label]; [keyboardType] picks the keyboard. */
@Composable
fun ArmorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) = MangaTextField(
    value, onValueChange, modifier, label = label, singleLine = singleLine,
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
)

/** The text field of the app: a hand-cut box with a red line while you type. The label sits inside the box. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    textStyle: TextStyle = ZudonType.Body,
    singleLine: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val colors = LocalManga.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val marked = focused || isError
    BasicTextField(
        value = value, onValueChange = onValueChange, singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.ink), cursorBrush = SolidColor(colors.redText),
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, interactionSource = source,
        modifier = modifier
            .defaultMinSize(TextFieldDefaults.MinWidth, TextFieldDefaults.MinHeight)
            .cutBox(label ?: placeholder.orEmpty(), colors.panel, if (marked) colors.redText else colors.ink, if (marked) 3.dp else 2.dp, ink = BoxInk.CLEAN),
        decorationBox = { inner ->
            TextFieldDefaults.DecorationBox(
                value = value, innerTextField = inner, enabled = true, singleLine = singleLine,
                visualTransformation = VisualTransformation.None, interactionSource = source, isError = isError,
                label = label?.let { { Text(it, style = ZudonType.Small) } },
                placeholder = placeholder?.let { { Text(it, style = textStyle) } },
                leadingIcon = leadingIcon,
                colors = TextFieldDefaults.colors(
                    focusedLabelColor = colors.redText, unfocusedLabelColor = colors.muted, errorLabelColor = colors.redText,
                    focusedPlaceholderColor = colors.muted, unfocusedPlaceholderColor = colors.muted,
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent
                ),
                container = {}
            )
        }
    )
}

/** Reads a typed number; a comma works as the decimal point. */
fun String.toNumberOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
