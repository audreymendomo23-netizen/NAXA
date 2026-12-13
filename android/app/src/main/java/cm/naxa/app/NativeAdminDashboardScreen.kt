package cm.naxa.app
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch


@Composable
internal fun NativeAdminDashboardScreen(
    repository: AdminDashboardRepository,
    deepLinkNotice: String?,
    onOpenNotifications: () -> Unit,
    onLogout: () -> Unit
) {
    var snapshot by remember { mutableStateOf<AdminDashboardSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        loading = true
        error = null
        try {
            snapshot = repository.load()
        } catch (exception: Exception) {
            error = exception.message ?: "Impossible de charger le tableau de bord."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Surface(modifier = Modifier.fillMaxSize(), color = NaxaBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Mon réseau",modifier=Modifier.weight(1f),style=MaterialTheme.typography.headlineLarge)
                IconButton(onClick=onOpenNotifications) { Icon(Icons.Rounded.Notifications,"Notifications") }
                IconButton({scope.launch { refresh() }},enabled=!loading) { Icon(Icons.Rounded.Refresh,"Actualiser") }
                IconButton(onClick=onLogout) { Icon(Icons.Rounded.Logout,"Se déconnecter") }
            }
            if (loading && snapshot!=null) LinearProgressIndicator(Modifier.fillMaxWidth())
            deepLinkNotice?.let { message ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NaxaAmber),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(14.dp),
                        color = NaxaOnAmber,
                        fontSize = 13.sp
                    )
                }
            }

            error?.let { message ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(message, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                        Button(
                            onClick = { scope.launch { refresh() } },
                            enabled = !loading,
                            colors = ButtonDefaults.buttonColors(containerColor = NaxaGreen)
                        ) {
                            Text("Réessayer")
                        }
                    }
                }
            }

            if (loading && snapshot == null) NaxaLoadingRows(label="Actualisation du réseau")
            snapshot?.let { data ->
                if (data.partial) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NaxaAmber),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "Indicateurs partiels : une ou plusieurs sources administratives sont indisponibles. Les totaux ne sont pas complets.",
                            modifier = Modifier.padding(14.dp),
                            color = NaxaOnAmber,
                            fontSize = 13.sp
                        )
                    }
                }

                val summary=data.summary
                if(error!=null) Text("Derniers chiffres reçus · Actualisation échouée",color=NaxaMuted)
                FinanceTotals("Pharmacies hors démonstration", summary.pharmaciesTotal?.toString() ?: "—",
                    "${summary.neighborhoodsCovered ?: "—"} quartiers déclarés")
                FinanceStockPulse(summary)
                Text("Alertes réseau · ${summary.alertsTotal ?: "—"}",style=MaterialTheme.typography.titleLarge)
                FinanceRow("Échéances promoteurs", summary.promoterAlerts?.toString() ?: "—","Impayés ou échéances dépassées")
                FinanceRow("Pharmacies indisponibles", summary.inactivePharmacies?.toString() ?: "—","Inactives ou masquées")
                Text(
                    text = "Dernières actions administratives",
                    color = NaxaInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                if (data.recentActivity.isEmpty()) {
                    Text(
                        "Aucune entrée récente disponible.",
                        color = NaxaInk.copy(alpha = 0.65f),
                        fontSize = 13.sp
                    )
                } else {
                    data.recentActivity.forEach { entry ->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Rounded.History,null,tint=NaxaGreen)
                            Column(Modifier.weight(1f)) {
                                Text(entry.action,style=MaterialTheme.typography.titleMedium)
                                Text("${entry.entityType} · ${entry.createdAt}",color=NaxaMuted,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
