package com.ekumbilab.conectar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ekumbilab.conectar.billing.PlanCard
import com.ekumbilab.conectar.billing.TestModeBanner
import com.ekumbilab.conectar.translate.DailyLimitException
import com.ekumbilab.conectar.translate.Engine
import com.ekumbilab.conectar.translate.LanguageNotSupportedOfflineException
import com.ekumbilab.conectar.translate.Languages
import com.ekumbilab.conectar.translate.TranslationRequest
import com.ekumbilab.conectar.translate.TranslationResult
import com.ekumbilab.conectar.translate.Translator
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** Muda quando o utilizador volta das definições, para atualizar o estado do teclado. */
    private var resumeTick by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick++
        (application as ConectarApp).billing.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ConectarApp
        setContent {
            MaterialTheme {
                var onboarded by remember { mutableStateOf(OnboardingPrefs.isDone(this)) }
                if (!onboarded) {
                    OnboardingScreen(resumeTick) { onboarded = true }
                    return@MaterialTheme
                }
                TranslateTestScreen(app.translator, resumeTick) {
                    if (app.planState.isTestMode) TestModeBanner()
                    PlanCard(app.planState, app.billing, app.quota, resumeTick)
                    NotifySetupCard(resumeTick)
                    ContactsCard(app.memory)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateTestScreen(
    translator: Translator,
    refreshTick: Int = 0,
    extraCards: @Composable () -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(Languages.all.first { it.code == "en" }) }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TranslationResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val errLimit = stringResource(R.string.erro_limite)
    val errOffline = stringResource(R.string.erro_sem_offline)
    val errGeneric = stringResource(R.string.erro_generico)

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            KeyboardSetupCard(refreshTick)
            extraCards()
            Text(stringResource(R.string.titulo_teste), style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.campo_mensagem)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )

            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(
                    value = target.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.campo_idioma)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    Languages.all.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang.name) },
                            onClick = { target = lang; expanded = false },
                        )
                    }
                }
            }

            Button(
                onClick = {
                    busy = true; error = null
                    scope.launch {
                        try {
                            result = translator.translate(TranslationRequest(text = text, targetLang = target.code))
                        } catch (e: DailyLimitException) {
                            error = errLimit
                        } catch (e: LanguageNotSupportedOfflineException) {
                            error = errOffline
                        } catch (e: Exception) {
                            error = errGeneric
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = text.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (busy) R.string.a_traduzir else R.string.botao_traduzir))
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            result?.let { r ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.translation, style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.retrotraducao, r.backTranslation),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val engine = stringResource(
                            if (r.engine == Engine.NUVEM) R.string.motor_nuvem else R.string.motor_offline
                        )
                        Text(
                            stringResource(R.string.detalhes, engine, r.ms),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}
