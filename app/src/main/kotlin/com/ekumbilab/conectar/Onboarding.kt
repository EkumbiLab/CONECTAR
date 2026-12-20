package com.ekumbilab.conectar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ekumbilab.conectar.notify.NotifyPrefs

object OnboardingPrefs {
    private fun prefs(c: Context) = c.getSharedPreferences("conectar", Context.MODE_PRIVATE)
    fun isDone(c: Context) = prefs(c).getBoolean("onboarding_feito", false)
    fun markDone(c: Context) = prefs(c).edit().putBoolean("onboarding_feito", true).apply()
}

private const val PAGES = 5

/** Primeira utilização: explica o Conectar e pede as permissões uma de cada vez, com o porquê. */
@Composable
fun OnboardingScreen(refreshTick: Int, onFinish: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    val finish = {
        OnboardingPrefs.markDone(context)
        onFinish()
    }

    Scaffold { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
        ) {
            LinearProgressIndicator(progress = { (page + 1f) / PAGES }, modifier = Modifier.fillMaxWidth())
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (page) {
                    0 -> WelcomePage()
                    1 -> LanguagePage()
                    2 -> KeyboardPage(refreshTick)
                    3 -> NotificationsPage(refreshTick)
                    else -> DonePage()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (page < PAGES - 1) {
                    TextButton(onClick = finish) { Text(stringResource(R.string.ob_saltar)) }
                }
                Spacer(Modifier.weight(1f))
                if (page > 0) {
                    OutlinedButton(onClick = { page-- }) { Text(stringResource(R.string.ob_voltar)) }
                    Spacer(Modifier.padding(4.dp))
                }
                Button(onClick = { if (page < PAGES - 1) page++ else finish() }) {
                    Text(stringResource(if (page < PAGES - 1) R.string.ob_seguinte else R.string.ob_comecar))
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth())

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun WelcomePage() {
    Text("💬 🌍 💬", fontSize = 48.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Title(stringResource(R.string.ob1_titulo))
    Body(stringResource(R.string.ob1_texto))
    Body(stringResource(R.string.ob1_pontos))
}

@Composable
private fun LanguagePage() {
    val context = LocalContext.current
    val prefs = remember { NotifyPrefs(context) }
    var lang by remember { mutableStateOf(prefs.myLanguage) }
    Title(stringResource(R.string.ob2_titulo))
    Body(stringResource(R.string.ob2_texto))
    LanguagePicker(current = lang) {
        prefs.myLanguage = it.code
        lang = it.code
    }
}

@Composable
private fun KeyboardPage(refreshTick: Int) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    LaunchedEffect(refreshTick) { enabled = KeyboardStatus.isEnabled(context) }
    Title(stringResource(R.string.ob3_titulo))
    Body(stringResource(R.string.ob3_texto))
    Body(stringResource(R.string.ob3_aviso))
    if (enabled) {
        Body(stringResource(R.string.teclado_passo1_ok))
        OutlinedButton(
            onClick = { context.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.teclado_escolher)) }
    } else {
        Button(
            onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.teclado_ativar)) }
    }
}

@Composable
private fun NotificationsPage(refreshTick: Int) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(false) }
    var canPost by remember { mutableStateOf(false) }
    LaunchedEffect(refreshTick) {
        access = NotifyStatus.hasListenerAccess(context)
        canPost = NotifyStatus.canPostNotifications(context)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canPost = it }

    Title(stringResource(R.string.ob4_titulo))
    Body(stringResource(R.string.ob4_texto))
    Body(stringResource(R.string.nt_privacidade))
    if (access) {
        Body(stringResource(R.string.nt_passo1_ok))
    } else {
        Button(
            onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.nt_dar_acesso)) }
    }
    if (canPost) {
        Body(stringResource(R.string.nt_passo2_ok))
    } else if (Build.VERSION.SDK_INT >= 33) {
        Button(
            onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.nt_permitir)) }
    }
}

@Composable
private fun DonePage() {
    Text("🎉", fontSize = 56.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Title(stringResource(R.string.ob5_titulo))
    Body(stringResource(R.string.ob5_texto))
}
