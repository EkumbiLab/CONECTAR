package com.ekumbilab.conectar.billing

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ekumbilab.conectar.R
import com.ekumbilab.conectar.translate.QuotaTranslator

/** Faixa no topo enquanto o teste total estiver ligado. */
@Composable
fun TestModeBanner() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(R.string.pl_modo_teste),
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun PlanCard(planState: PlanState, billing: BillingManager, quota: QuotaTranslator, refreshTick: Int) {
    val context = LocalContext.current
    val offers by billing.offers.collectAsState()
    val status by billing.status.collectAsState()
    val purchased by planState.hasPurchase.collectAsState()
    // Relê o contador ao voltar ao app.
    val remaining = remember(refreshTick, purchased) { quota.remainingToday() }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.pl_titulo), style = MaterialTheme.typography.titleMedium)

            val planLine = when {
                purchased -> stringResource(R.string.pl_atual_pro)
                planState.isTestMode -> stringResource(R.string.pl_atual_teste)
                else -> stringResource(R.string.pl_atual_gratis, remaining ?: QuotaTranslator.FREE_DAILY_LIMIT)
            }
            Text(planLine, style = MaterialTheme.typography.bodyLarge)

            Text(stringResource(R.string.pl_beneficios), style = MaterialTheme.typography.bodyMedium)

            if (!purchased) {
                val monthly = offers.firstOrNull { it.basePlanId == BillingManager.BASE_MENSAL }
                val yearly = offers.firstOrNull { it.basePlanId == BillingManager.BASE_ANUAL }
                Button(
                    onClick = { monthly?.let { billing.buy(context as Activity, it) } },
                    enabled = monthly != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.pl_mensal, monthly?.price ?: "US$ 1,99")) }
                OutlinedButton(
                    onClick = { yearly?.let { billing.buy(context as Activity, it) } },
                    enabled = yearly != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.pl_anual, yearly?.price ?: "US$ 14,99")) }
                if (offers.isEmpty()) {
                    Text(stringResource(R.string.pl_sem_loja), style = MaterialTheme.typography.bodySmall)
                }
            }

            when (status) {
                BillingManager.Status.COMPRA_PENDENTE -> Text(stringResource(R.string.pl_pendente))
                BillingManager.Status.ERRO_COMPRA -> Text(stringResource(R.string.pl_erro), color = MaterialTheme.colorScheme.error)
                else -> Unit
            }

            TextButton(onClick = { billing.refresh() }) { Text(stringResource(R.string.pl_restaurar)) }
            if (purchased) {
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(billing.manageUrl(context.packageName))))
                }) { Text(stringResource(R.string.pl_gerir)) }
            }
            Text(stringResource(R.string.pl_honesto), style = MaterialTheme.typography.bodySmall)
        }
    }
}
