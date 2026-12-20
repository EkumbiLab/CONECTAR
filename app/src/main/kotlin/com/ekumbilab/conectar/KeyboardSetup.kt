package com.ekumbilab.conectar

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

object KeyboardStatus {
    private const val SERVICE = "com.ekumbilab.conectar.keyboard.ConectarKeyboardService"

    fun isEnabled(context: Context): Boolean {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return false
        return imm.enabledInputMethodList.any {
            it.packageName == context.packageName && it.serviceName == SERVICE
        }
    }

    fun isSelected(context: Context): Boolean {
        val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        return current?.startsWith(context.packageName + "/") == true
    }
}

/** Passo a passo para ativar o teclado; [refreshTick] muda quando o utilizador volta ao app. */
@Composable
fun KeyboardSetupCard(refreshTick: Int) {
    val context = LocalContext.current
    val enabled = remember(refreshTick) { KeyboardStatus.isEnabled(context) }
    val selected = remember(refreshTick) { KeyboardStatus.isSelected(context) }
    var testText by remember { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.teclado_titulo), style = MaterialTheme.typography.titleMedium)

            val step1 = if (enabled) R.string.teclado_passo1_ok else R.string.teclado_passo1
            Text(stringResource(step1))
            if (!enabled) {
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.teclado_ativar)) }
            }

            val step2 = if (selected) R.string.teclado_passo2_ok else R.string.teclado_passo2
            Text(stringResource(step2))
            if (enabled) {
                OutlinedButton(
                    onClick = { context.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.teclado_escolher)) }
            }

            Text(stringResource(R.string.teclado_passo3))
            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                label = { Text(stringResource(R.string.teclado_campo_teste)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            Text(stringResource(R.string.teclado_privacidade), style = MaterialTheme.typography.bodySmall)
        }
    }
}
