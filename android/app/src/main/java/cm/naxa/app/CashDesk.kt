package cm.naxa.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.key.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

internal data class CounterState(val session: JSONObject?, val draft: JSONObject?)

internal fun expressCandidate(rows: JSONArray, code: String): JSONObject? {
    if (rows.length() != 1 || code.isBlank()) return null
    val row = rows.optJSONObject(0) ?: return null
    return row.takeIf { it.optString("code_barre").trim() == code.trim() &&
        isNaxaUuid(it.optString("produit_id")) && it.optInt("quantite") > 0 &&
        it.optLong("prix", -1) >= 0 }
}
internal fun counterProductQuantity(draft: JSONObject, product: String): Int {
    val rows = draft.getJSONArray("vente_lignes")
    return (0 until rows.length()).map { rows.getJSONObject(it) }
        .filter { it.optString("produit_id") == product }.sumOf { it.getInt("quantite") }
}

private fun fcfa(value: Long) = NumberFormat.getIntegerInstance(Locale.FRANCE).format(value) + " FCFA"

@Composable
internal fun CashDesk(ops: NativeOperations, till: JSONObject) {
    val id = till.getString("id")
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var stage by remember(id) { mutableIntStateOf(0) }
    var express by remember(id) { mutableStateOf(false) }
    var paidExpressSale by remember(id) { mutableStateOf<String?>(null) }
    var scannerInput by remember(id) { mutableStateOf("") }
    var state by remember { mutableStateOf<CounterState?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var amount by remember { mutableStateOf("") }
    var adjustment by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var confirmationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun ask(label: String, action: () -> Unit) {
        confirm = label
        confirmationAction = action
    }
    fun perform(operation: (suspend () -> String?)? = null) {
        if (busy) return
        busy = true
        notice = null
        scope.launch {
            try {
                val result = operation?.invoke()
                matches = emptyList()
                amount = ""
                adjustment = ""
                state = null
                notice = result
                state = ops.counterState(id)
                if (state?.draft == null) stage=0
                if (result!=null) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                state = null
                notice = (notice ?: "Session ou opération non confirmée.") + " Revérifiez la caisse avant de poursuivre."
            } finally { busy = false }
        }
    }
    fun search(code: String? = null) {
        if (busy || (code == null && query.isBlank())) return
        busy = true
        matches = emptyList()
        scope.launch {
            try {
                val rows = JSONArray(ops.counterCall("caisse_rechercher_produit", JSONObject()
                    .put("p_pharmacie", ops.scopeId()).put("p_code_barre", code ?: JSONObject.NULL)
                    .put("p_recherche", if (code == null) query.trim() else JSONObject.NULL)))
                matches = List(rows.length()) { rows.getJSONObject(it) }
                notice = if (matches.isEmpty()) "Aucun produit disponible." else null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { notice = "Recherche indisponible." }
            finally { busy = false }
        }
    }
    fun scanExpress(rawCode: String) {
        val code = rawCode.trim()
        val before = state?.draft ?: return
        if (busy || !express || code.isBlank() || code.length > 512) return
        busy = true; matches = emptyList(); scannerInput = ""; notice = null
        var mutationAttempted = false
        scope.launch {
            try {
                val rows = JSONArray(ops.counterCall("caisse_rechercher_produit", JSONObject()
                    .put("p_pharmacie", ops.scopeId()).put("p_code_barre", code)
                    .put("p_recherche", JSONObject.NULL)))
                val product = expressCandidate(rows, code)
                if (product == null) {
                    notice = "Code inconnu, ambigu ou stock indisponible. Aucun ajout. Utilisez la recherche manuelle."
                    return@launch
                }
                val sale = before.getString("id")
                val productId = product.getString("produit_id")
                val previous = counterProductQuantity(before, productId)
                mutationAttempted = true
                ops.counterCall("vente_ajouter_produit", JSONObject().put("p_vente", sale)
                    .put("p_produit", productId).put("p_quantite", 1))
                val next = ops.counterState(id)
                val refreshed = next.draft ?: error("Panier non confirmé")
                check(refreshed.getString("id") == sale && counterProductQuantity(refreshed, productId) == previous + 1)
                state = next
                notice = product.getString("nom") + " · 1 unité ajoutée"
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                if (mutationAttempted) {
                    state = null
                    notice = "Ajout non confirmé. Vérifiez la caisse avant de scanner à nouveau."
                } else notice = "Recherche indisponible. Aucun ajout."
            } finally { busy = false }
        }
    }
    LaunchedEffect(id) { perform() }
    val current = state
    val session = current?.session
    val draft = current?.draft
    val value = amount.toLongOrNull()?.takeIf { it >= 0 }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                WorkHeadline(till.getString("nom"),when {
                    current==null -> "Comptoir"
                    session==null -> "Session fermée"
                    draft==null -> "Session ouverte"
                    else -> "Vente en cours"
                })
            }
            FilledTonalIconButton({ perform() }, enabled=!busy) {
                Icon(Icons.Rounded.Refresh,"Vérifier la caisse")
            }
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (current == null) return@Column
        if (session != null) {
            Text("Fond initial · " + fcfa(session.getLong("fond_initial")))
            val sessionId=session.getString("id")
            CashWithdrawalHistory(ops,sessionId,enabled=!busy)
            CashWithdrawalButton(sessionId,enabled=!busy){value,category,reason,proof,pin->
                perform {
                    val reference=ops.cashWithdrawal(id,sessionId,value,category,reason,proof,pin)
                    "Décaissement enregistré. Référence : "+reference.take(8).uppercase(Locale.ROOT)+"."
                }
            }
        }
        if (draft != null) {
            val sale = draft.getString("id")
            val lines = draft.getJSONArray("vente_lignes")
            val total = draft.getLong("total_net")
            Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=MaterialTheme.shapes.large,modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp).animateContentSize(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Surface(shape=MaterialTheme.shapes.medium,color=NaxaPalette.sun) {
                        Icon(Icons.Rounded.ReceiptLong,null,Modifier.padding(10.dp),tint=NaxaPalette.ink)
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text("Total du panier · "+lines.length()+" ligne"+(if(lines.length()>1)"s" else ""),style=MaterialTheme.typography.labelLarge)
                        Text(fcfa(total), style=MaterialTheme.typography.headlineMedium)
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf("Produits","Panier","Espèces").forEachIndexed { index,label ->
                    FilterChip(selected=stage==index, enabled=!busy,
                        onClick={ stage=index; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                        label={Text(label)},modifier=Modifier.heightIn(min=48.dp))
                }
            }
            if (stage==0) {
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                    FilterChip(selected=!express, enabled=!busy, onClick={ express=false; scannerInput="" },
                        label={ Text("Ticket classique") })
                    FilterChip(selected=express, enabled=!busy, onClick={ express=true; matches=emptyList() },
                        label={ Text("Ticket express") })
                }
                if (express) {
                    ExpressScanDialog(draft=draft, busy=busy, notice=notice,
                        onCode={ scanExpress(it) }, onClose={ express=false },
                        onCheckout={ stage=1 },
                        onRemove={ productId ->
                            perform {
                                ops.counterCall("vente_produit_retirer",JSONObject().put("p_vente",sale).put("p_produit",productId))
                                "Panier actualisé."
                            }
                        })
                } else if (!busy) CounterBarcodeCapture { search(it) }
                OutlinedTextField(query, { query = it; matches = emptyList() },Modifier.fillMaxWidth(),singleLine=true,leadingIcon={Icon(Icons.Rounded.Search,null)}, label = { Text("Produit ou référence") }, enabled = !busy)
                Button({ search() }, modifier=Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && query.isNotBlank()) { Text("Rechercher") }
                matches.forEach { product ->
                    OutlinedButton({
                        perform {
                            ops.counterCall("vente_ajouter_produit", JSONObject().put("p_vente", sale)
                                .put("p_produit", product.getString("produit_id")).put("p_quantite", 1))
                            query = ""
                            "Produit ajouté."
                        }
                    }, enabled = !busy && product.optInt("quantite") > 0) {
                        Text("+ " + product.getString("nom") + " " + product.optString("dosage", "") + " · " + fcfa(product.getLong("prix")))
                    }
                }
                if(lines.length()>0) OutlinedButton({stage=1},Modifier.fillMaxWidth(),enabled=!busy) { Text("Vérifier le panier") }
            }
            if(stage==1) {
                if(lines.length()==0) WorkEmpty("Votre panier est vide.")
                for (i in 0 until lines.length()) {
                    val line = lines.getJSONObject(i)
                    val product = line.optJSONObject("produits")
                    val name = product?.optString("nom").orEmpty() + " " + product?.optString("dosage", "").orEmpty()
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(name + " × " + line.getInt("quantite"),style=MaterialTheme.typography.titleMedium)
                            Text(fcfa(line.getLong("total_ligne")),style=MaterialTheme.typography.titleLarge)
                        }
                    TextButton({
                        ask("Retirer toutes les unités de $name ?") {
                            perform {
                                ops.counterCall("vente_produit_retirer", JSONObject().put("p_vente", sale)
                                    .put("p_produit", line.getString("produit_id")))
                                "Panier actualisé."
                            }
                        }
                    }, enabled = !busy) { Text("Retirer",color=MaterialTheme.colorScheme.error) }
                    }
                    HorizontalDivider()
                }
                Button({ stage=2 },Modifier.fillMaxWidth().heightIn(min=52.dp), enabled=!busy && total>0 && lines.length()>0) {
                    Text("Passer au règlement")
                }
                TextButton({
                    ask("Abandonner ce panier ?") {
                        perform {
                            ops.counterCall("vente_brouillon_abandonner", JSONObject().put("p_vente", sale))
                            "Panier abandonné."
                        }
                    }
                }, enabled = !busy) { Text("Abandonner le panier",color=MaterialTheme.colorScheme.error) }
            }
            if (stage!=2) return@Column
        }
        if (session!=null && draft==null) {
            Button({
                perform {
                    ops.counterCall("vente_creer", JSONObject().put("p_session", session.getString("id")).put("p_client", JSONObject.NULL))
                    "Vente créée."
                }
            },Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy) { Text("Nouvelle vente") }
            HorizontalDivider()
            Text("Fin de service",style=MaterialTheme.typography.titleMedium)
        }
        val label = when {
            session == null -> "Fond initial"
            draft == null -> "Montant compté à la clôture"
            else -> "Espèces reçues"
        }
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(12) },Modifier.fillMaxWidth(),singleLine=true, enabled = !busy,
            label = { Text("$label (FCFA)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        when {
            session == null -> Button({
                perform {
                    ops.counterCall("caisse_ouvrir", JSONObject().put("p_caisse", id).put("p_fond_initial", value))
                    "Caisse ouverte."
                }
            }, enabled = !busy && value != null) { Text("Ouvrir la session") }
            draft == null -> {
                OutlinedTextField(adjustment, { adjustment = it }, enabled = !busy, label = { Text("Justification d’écart éventuel") })
                OutlinedButton({
                    ask("Clôturer la session avec $amount FCFA ?") {
                        perform {
                            ops.counterCall("caisse_cloturer", JSONObject().put("p_session", session.getString("id"))
                                .put("p_total_compte", value).put("p_ecart_justification", adjustment.trim().ifBlank { null } ?: JSONObject.NULL))
                            "Session clôturée."
                        }
                    }
                }, enabled = !busy && value != null) { Text("Clôturer") }
            }
            else -> {
                val total = draft.getLong("total_net")
                val enough = value != null && value >= total && total > 0
                if (enough) Text("À rendre · " + fcfa(requireNotNull(value) - total),style=MaterialTheme.typography.titleLarge)
                else if(value!=null && value<total) Text("Reste à recevoir · "+fcfa(total-value),color=MaterialTheme.colorScheme.error)
                Button({
                    ask("Encaisser " + fcfa(total) + " en espèces ?") {
                        perform {
                            val result = JSONArray(ops.counterCall("vente_encaisser_finaliser",
                                JSONObject().put("p_vente", draft.getString("id")).put("p_montant_percu", value))).getJSONObject(0)
                            if (express) { paidExpressSale=draft.getString("id"); express=false }
                            "Encaissement confirmé · Monnaie " + fcfa(result.getLong("monnaie_rendue"))
                        }
                    }
                }, modifier=Modifier.fillMaxWidth().heightIn(min=52.dp), enabled = !busy && enough && draft.getJSONArray("vente_lignes").length() > 0) { Text("Encaisser") }
            }
        }
    }
    paidExpressSale?.let { sale -> ExpressPaidReceipt(ops,sale,onClose={ paidExpressSale=null }) }
    confirm?.let { label ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(label) },
            confirmButton = { Button({ confirm = null; confirmationAction?.invoke(); confirmationAction = null }) { Text("Confirmer") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Annuler") } })
    }
}
