package com.ekumbilab.conectar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ekumbilab.conectar.memory.ContactEntity
import com.ekumbilab.conectar.memory.ContactMemory
import com.ekumbilab.conectar.notify.NotifyPrefs
import com.ekumbilab.conectar.translate.Language
import com.ekumbilab.conectar.translate.Languages
import kotlinx.coroutines.launch

object NotifyStatus {
    fun hasListenerAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun canPostNotifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun appName(pkg: String): String = when (pkg) {
        "com.whatsapp" -> "WhatsApp"
        "com.whatsapp.w4b" -> "WhatsApp Business"
        "com.facebook.orca" -> "Messenger"
        "org.telegram.messenger" -> "Telegram"
        else -> pkg
    }
}

@Composable
fun NotifySetupCard(refreshTick: Int) {
    val context = LocalContext.current
    val prefs = remember { NotifyPrefs(context) }
    var access by remember { mutableStateOf(false) }
    var canPost by remember { mutableStateOf(false) }
    var myLang by remember { mutableStateOf(prefs.myLanguage) }
    LaunchedEffect(refreshTick) {
        access = NotifyStatus.hasListenerAccess(context)
        canPost = NotifyStatus.canPostNotifications(context)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canPost = it
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.nt_titulo), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.nt_explicacao), style = MaterialTheme.typography.bodyMedium)

            Text(stringResource(if (access) R.string.nt_passo1_ok else R.string.nt_passo1))
            if (!access) {
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.nt_dar_acesso)) }
            }

            Text(stringResource(if (canPost) R.string.nt_passo2_ok else R.string.nt_passo2))
            if (!canPost && Build.VERSION.SDK_INT >= 33) {
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.nt_permitir)) }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.nt_minha_lingua), modifier = Modifier.weight(1f))
                LanguagePicker(current = myLang) {
                    prefs.myLanguage = it.code
                    myLang = it.code
                }
            }
            Text(stringResource(R.string.nt_privacidade), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ContactsCard(memory: ContactMemory) {
    val contacts by memory.contacts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.ct_titulo), style = MaterialTheme.typography.titleMedium)
            if (contacts.isEmpty()) {
                Text(stringResource(R.string.ct_vazio), style = MaterialTheme.typography.bodyMedium)
            }
            contacts.forEach { c: ContactEntity ->
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.displayName, style = MaterialTheme.typography.bodyLarge)
                        val mode = stringResource(if (c.languageManual) R.string.ct_manual else R.string.ct_auto)
                        Text("${NotifyStatus.appName(c.app)} · $mode", style = MaterialTheme.typography.bodySmall)
                    }
                    LanguagePicker(current = c.language) { lang ->
                        scope.launch { memory.setLanguage(c.id, lang.code) }
                    }
                }
                TextButton(onClick = { scope.launch { memory.forget(c.id) } }) {
                    Text(stringResource(R.string.ct_esquecer))
                }
            }
        }
    }
}

@Composable
fun LanguagePicker(current: String?, onPick: (Language) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = current?.let { Languages.find(it)?.name ?: it } ?: stringResource(R.string.ct_desconhecida)
    Box {
        TextButton(onClick = { open = true }) { Text("$label ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Languages.all.forEach { lang ->
                DropdownMenuItem(text = { Text(lang.name) }, onClick = { open = false; onPick(lang) })
            }
        }
    }
}
