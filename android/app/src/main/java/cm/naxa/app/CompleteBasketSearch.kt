package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

internal data class CompleteBasketPharmacy(val id: String, val name: String, val total: Long)

internal fun basketRequiredStock(lines: List<NativeCartLine>): Map<String,Int> {
    if (lines.isEmpty() || lines.any { !it.isValid() }) return emptyMap()
    val totals = lines.groupBy { it.productId }.mapValues { (_, group) -> group.sumOf { it.quantity } }
    // Never send a value the server would clamp and then present as a complete basket.
    return totals.takeIf { it.values.all { q -> q in 1..10 } }.orEmpty()
}

internal fun completeBasketResults(rows: List<JSONObject>, required: Map<String,Int>): List<CompleteBasketPharmacy> =
    if (required.isEmpty()) emptyList() else rows.mapNotNull { row ->
        val id = row.valueOfField("pharmacie_id")
        val name = row.valueOfField("nom")
        val total = row.optLong("total_prix",-1)
        if (!isNaxaUuid(id) || name.isBlank() || total < 0 ||
            row.optInt("trouves",-1)!=required.size || row.optInt("demandes",-1)!=required.size) return@mapNotNull null
        val items = row.optJSONArray("items")?.marketRecords() ?: return@mapNotNull null
        if (items.size!=required.size || items.map { it.valueOfField("produit_id") }.toSet()!=required.keys ||
            items.any { item ->
                val qty = required.getValue(item.valueOfField("produit_id"))
                item.optInt("quantite_demandee",-1)!=qty || item.optInt("quantite",-1)<qty
            }) return@mapNotNull null
        CompleteBasketPharmacy(id,name,total)
    }.distinctBy { it.id }

@Composable
internal fun CompleteBasketSearch(lines: List<NativeCartLine>,
    search: suspend (List<NativeCartLine>,Double,Double) -> List<CompleteBasketPharmacy>) {
    val scope = rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CompleteBasketPharmacy>?>(null) }
    val places = mapOf("Yaoundé" to (3.8667 to 11.5167),"Douala" to (4.0511 to 9.7679))
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={show=!show}) { Text(if(show) "Masquer la recherche" else "Trouver une pharmacie pour tout le panier") }
        if (show) {
            if (basketRequiredStock(lines).isEmpty()) {
                Text("La recherche couvre au maximum 10 unités par médicament. Le panier n’a pas été modifié.")
                return@Column
            }
            OptionPicker(places.keys.associateWith { it },city) {
                if(!pending) { city=it;results=null;error=false }
            }
            Button(enabled=city in places && !pending,onClick={
                val (lat,lng)=places.getValue(city)
                pending=true;error=false;results=null
                scope.launch {
                    try { results=search(lines,lat,lng) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error=true }
                    finally { pending=false }
                }
            }) { Text("Vérifier la disponibilité") }
            if (pending) Text("Vérification en cours…")
            if (error) Text("Impossible de vérifier les stocks. Réessayez.")
            results?.let { matches ->
                if (matches.isEmpty()) Text("Aucune pharmacie ne couvre tout ce panier près de la ville choisie.")
                matches.forEach { Text("${it.name} · ${it.total} FCFA") }
                if(matches.isNotEmpty()) Text("Résultat de recherche, pas une réservation. Le panier n’a pas été modifié.")
            }
        }
    }
}
