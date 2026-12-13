package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.Instant
import java.time.temporal.ChronoUnit

internal data class TillSession(val id: String, val start: Instant, val end: Instant?, val hundredths: Long)

internal fun readTillSession(row: JSONObject, user: String, pharmacy: String, now: Instant): TillSession {
    require(isNaxaUuid(user) && isNaxaUuid(pharmacy))
    require(row.getString("ouvert_par") == user && row.getJSONObject("caisses").getString("pharmacie_id") == pharmacy)
    val id=row.getString("id")
    require(isNaxaUuid(id) && row.has("cloture_at"))
    val start=Instant.parse(row.getString("ouvert_at"))
    val end=if(row.isNull("cloture_at")) null else Instant.parse(row.getString("cloture_at"))
    val millis=ChronoUnit.MILLIS.between(start,end ?: now)
    require(millis>=0)
    return TillSession(id,start,end,Math.round(millis/36000.0))
}

internal suspend fun NativeOperations.tillSessions(days: Int): List<TillSession> {
    require(pilotageAllowed(profile) && profile.effectiveRole=="caisse" && days in listOf(1,7,30,90,180,365))
    val pharmacy=requireNotNull(profile.activePharmacyId)
    val user=profile.userId
    require(isNaxaUuid(user) && isNaxaUuid(pharmacy))
    val now=Instant.now()
    val since=now.minus(days.toLong(),ChronoUnit.DAYS)
    val result=linkedMapOf<String,TillSession>()
    do {
        val rows=lookup("caisses_sessions","id,ouvert_par,ouvert_at,cloture_at,caisses!inner(pharmacie_id)",
            "ouvert_par" to "eq.$user","caisses.pharmacie_id" to "eq.$pharmacy",
            "ouvert_at" to "gte.$since","ouvert_at" to "lte.$now",
            "order" to "ouvert_at.desc,id.desc","limit" to "250","offset" to result.size.toString())
        rows.forEach {
            val session=readTillSession(it,user,pharmacy,now)
            require(session.start>=since && session.start<=now && result.put(session.id,session)==null)
        }
    } while(rows.size==250)
    return result.values.toList()
}

internal fun tillMetrics(rows:List<TillSession>)=listOf(
    PilotMetric("Sessions de caisse",rows.size),
    PilotMetric("Clôturées",rows.count { it.end!=null }),
    PilotMetric("Ouvertes",rows.count { it.end==null }),
    PilotMetric("Durée des sessions (h)",rows.sumOf { it.hundredths }.toBigDecimal().movePointLeft(2))
)

internal fun LazyListScope.tillDetails(rows:List<TillSession>) {
    item { Text("Ouverture des tiroirs",style=MaterialTheme.typography.titleLarge)
        Text("Les sessions ouvertes ont une durée provisoire. Ces durées ne mesurent pas la présence du personnel.") }
    if(rows.isEmpty()) item { Text("Aucune session commencée sur la période.") }
    items(rows,key={it.id}) {
        FinanceRow(workDate(it.start.toString()),PilotMetric("",it.hundredths.toBigDecimal().movePointLeft(2)).display()+" h",
            it.end?.let { end -> "Clôturée le "+workDate(end.toString()) } ?: "En cours")
    }
}

internal fun accountGroupLabel(row:JSONObject):String {
    val role=row.valueOfField("role")
    val function=row.valueOfField("fonction_interne")
    val label=when {
        role=="admin" -> "Administrateur"
        role=="client" -> "Client"
        role=="promoteur" -> "Promoteur"
        function=="responsable" -> "Responsable"
        role=="caisse" || function=="caisse" -> "Caisse"
        function in listOf("magasinier","gestionnaire_stock") -> "Gestionnaire de stock"
        else -> function.takeUnless { it.isBlank() || it=="(aucune)" } ?: role
    }
    return label.replace('_',' ').replaceFirstChar { it.uppercase() } + when(row.opt("actif")) {
        true -> " · Actif"
        false -> " · Inactif"
        else -> " · État inconnu"
    }
}

private val accountViews=listOf("Fonctions","Pharmacies","Promoteurs","Partenaires")

internal fun accountRows(data: JSONObject, index:Int, query:String):List<JSONObject> {
    val rows=when(index) {
        0 -> data.optJSONArray("comptes_globaux")
        1 -> data.optJSONArray("par_pharmacie")
        2 -> data.optJSONArray("par_promoteur")
        3 -> data.optJSONObject("partenaires_globaux")?.optJSONArray("par_type_statut")
        else -> null
    }
    return rows?.marketRecords().orEmpty().filter { row ->
        val searchable=when(index) {
            0 -> accountGroupLabel(row)
            3 -> row.pilotValue("type").replace('_',' ')+" "+row.pilotValue("statut")
            else -> row.pilotValue("nom")+" "+row.optJSONArray(if(index==1)"promoteurs" else "pharmacies")
                ?.marketRecords().orEmpty().joinToString(" ") { it.pilotValue("nom") }
        }
        searchable.contains(query.trim(),true)
    }
}

@Composable internal fun NetworkDetail(data:JSONObject) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val rows=remember(data,index,query){accountRows(data,index,query)}
    val unavailable=remember(data) {
        data.optJSONObject("sources")?.let { obj -> obj.keys().asSequence().filter { obj.opt(it)==false }
            .joinToString(", ") { it.replace('_',' ') } }.orEmpty()
    }
    Choices(accountViews,accountViews[index]) { index=accountViews.indexOf(it); query="" }
    OutlinedTextField(query,{query=it},singleLine=true,modifier=Modifier.fillMaxWidth(),label={Text("Rechercher")})
    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=24.dp)) {
        if(unavailable.isNotBlank()) item { Text("Sources indisponibles · $unavailable") }
        if(rows.isEmpty()) item { Text("Aucune donnée à afficher.") }
        items(rows) { row ->
            when(index) {
                0 -> FinanceRow(accountGroupLabel(row),row.pilotValue("total"))
                3 -> FinanceRow(row.pilotValue("type").replace('_',' '),row.pilotValue("total"),row.pilotValue("statut"))
                else -> key(row.pilotValue("id"),index) {
                    var open by remember { mutableStateOf(false) }
                    val links=row.optJSONArray(if(index==1)"promoteurs" else "pharmacies")?.marketRecords().orEmpty()
                    val metrics=row.optJSONObject("indicateurs") ?: JSONObject()
                    Card(onClick={open=!open},modifier=Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(row.pilotValue("nom"),style=MaterialTheme.typography.titleMedium)
                            Text(when(row.opt("actif")){true -> "Actif"; false -> "Inactif"; else -> "État inconnu"})
                            Text(links.joinToString(", ") { it.pilotValue("nom") }.ifBlank { "Aucun rattachement actif" })
                            Text(if(open)"Réduire" else "Voir l’activité",color=MaterialTheme.colorScheme.primary)
                            androidx.compose.animation.AnimatedVisibility(open) {
                                Column {
                                    if(index==2) FinanceRow("Pharmacies",row.pilotValue("pharmacies_total"))
                                    FinanceRow("Réservations",metrics.pilotValue("reservations"))
                                    FinanceRow("CA Marketplace (FCFA)",metrics.pilotValue("ca_marketplace_fcfa"))
                                    FinanceRow("CA comptoir (FCFA)",metrics.pilotValue("ca_pos_fcfa"))
                                    if(index==1) FinanceRow("Stocks faibles",metrics.pilotValue("stocks_bas"))
                                    row.optJSONArray("comptes")?.marketRecords()?.forEach { FinanceRow(accountGroupLabel(it),it.pilotValue("total")) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
