package com.offtamil.telegrammediagallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
internal fun CredentialEntry(
    type: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "Unlock credential",
) {
    when (type) {
        AppPasswordStore.TYPE_PATTERN -> PatternCredentialPad(value, onValueChange)
        else -> OutlinedTextField(
            value = value,
            onValueChange = { next ->
                val filtered = if (type == AppPasswordStore.TYPE_PIN) next.filter(Char::isDigit) else next
                onValueChange(if (type == AppPasswordStore.TYPE_PIN) filtered.take(8) else filtered)
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (type == AppPasswordStore.TYPE_PIN) "PIN" else label) },
            singleLine = true,
            visualTransformation = if (type == AppPasswordStore.TYPE_PASSWORD) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (type == AppPasswordStore.TYPE_PIN) KeyboardType.NumberPassword else KeyboardType.Password),
        )
    }
}

@Composable
internal fun PatternCredentialPad(value: String, onValueChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Draw your pattern by tapping at least 4 dots", style = MaterialTheme.typography.bodySmall)
        repeat(3) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { col ->
                    val dot = row * 3 + col + 1
                    val selected = dot.toString() in value.map { it.toString() }
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(42.dp).background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape
                        ).clickable {
                            if (dot.toString() !in value.map { it.toString() }) onValueChange(value + dot)
                        },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(dot.toString(), color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = { onValueChange("") }) { Text("Clear") }
            Text("Selected: ${value.length}/9", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun SetCredentialDialog(
    onDismiss: () -> Unit,
    onSave: (type: String, credential: String) -> Unit,
) {
    var type by remember { mutableStateOf(AppPasswordStore.TYPE_PASSWORD) }
    var first by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(0) }
    var pinLength by remember { mutableStateOf(6) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (stage == 0) "Choose app lock" else "Confirm app lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stage == 0) {
                    listOf(AppPasswordStore.TYPE_PASSWORD to "Full password", AppPasswordStore.TYPE_PIN to "PIN", AppPasswordStore.TYPE_PATTERN to "Pattern").forEach { (key, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = type == key, onClick = { type = key; first = ""; confirm = ""; error = "" })
                            Text(label)
                        }
                    }
                    if (type == AppPasswordStore.TYPE_PIN) {
                        Text("Choose a 4, 6 or 8 digit PIN.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(4, 6, 8).forEach { length ->
                                TextButton(onClick = { pinLength = length; first = ""; confirm = ""; error = "" }) { Text(if (pinLength == length) "✓ $length digits" else "$length digits") }
                            }
                        }
                    }
                }
                if (type == AppPasswordStore.TYPE_PATTERN) PatternCredentialPad(if (stage == 0) first else confirm) { if (stage == 0) first = it else confirm = it }
                else CredentialEntry(type, if (stage == 0) first else confirm, { if (stage == 0) first = it else confirm = it }, if (stage == 0) "New password" else "Confirm password")
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (stage == 0) {
                    val valid = when (type) {
                        AppPasswordStore.TYPE_PIN -> first.length == pinLength
                        AppPasswordStore.TYPE_PATTERN -> first.length >= 4 && first.toSet().size == first.length
                        else -> first.length >= 8
                    }
                    if (!valid) error = when (type) {
                        AppPasswordStore.TYPE_PIN -> "PIN must contain exactly $pinLength digits."
                        AppPasswordStore.TYPE_PATTERN -> "Pattern must connect at least 4 different dots."
                        else -> "Password must be at least 8 characters."
                    } else { stage = 1; error = "" }
                } else if (first != confirm) error = "The entries do not match."
                else onSave(type, first)
            }) { Text(if (stage == 0) "Continue" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = { if (stage == 1) { stage = 0; confirm = ""; error = "" } else onDismiss() }) { Text(if (stage == 1) "Back" else "Cancel") }
        }
    )
}
