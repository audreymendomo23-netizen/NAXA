package cm.naxa.app

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference

class ClientAssuranceProposalsTest {
    @Test fun persistedDecisionOwnerRepeatAndReload() = runBlocking {
        val owner = "11111111-1111-1111-1111-111111111111"
        val reservation = "22222222-2222-2222-2222-222222222222"
        val proposal = "33333333-3333-3333-3333-333333333333"
        val alternate = "44444444-4444-4444-4444-444444444444"
        for (accept in listOf(true, false)) {
            val state = AtomicReference("proposee")
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/rest/v1") { exchange ->
                val isOwner = exchange.requestHeaders.getFirst("Authorization") == "Bearer owner"
                val path = exchange.requestURI.path
                val row = JSONObject().put("id", proposal).put("client_id", owner).put("reservation_id", reservation)
                    .put("statut", state.get()).put("montant_assureur_fcfa", 1700)
                    .put("montant_client_fcfa", 1300).put("motif", "Contrat de test")
                when {
                    exchange.requestMethod == "GET" && path.endsWith("/assurance_montant_propositions") -> {
                        val query = exchange.requestURI.query
                        val result = if (isOwner && query.contains("client_id=eq.$owner") &&
                            query.contains("reservation_id=eq.$reservation")) JSONArray().put(row) else JSONArray()
                        val bytes = result.toString().toByteArray()
                        exchange.sendResponseHeaders(200, bytes.size.toLong())
                        exchange.responseBody.write(bytes)
                    }
                    exchange.requestMethod == "POST" && path.endsWith("/rpc/assurance_repondre_proposition_montant") -> {
                        val body = JSONObject(exchange.requestBody.bufferedReader().readText())
                        val decision = body.opt("p_accepter")
                        val ok = isOwner && body.optString("p_proposition") == proposal && decision is Boolean &&
                            state.compareAndSet("proposee", if (decision) "acceptee" else "refusee")
                        exchange.sendResponseHeaders(if (ok) 204 else 403, -1)
                    }
                    else -> exchange.sendResponseHeaders(404, -1)
                }
                exchange.close()
            }
            server.start()
            try {
                val base = "http://127.0.0.1:${server.address.port}"
                val client = ClientAssuranceProposals(token = { "owner" }, baseUrl = base, anonKey = "test")
                val other = ClientAssuranceProposals(token = { "other" }, baseUrl = base, anonKey = "test")
                assertEquals("proposee", client.read(owner, reservation).single().status)
                assertTrue(other.read(alternate, reservation).isEmpty())
                assertTrue(runCatching { other.decide(proposal, accept) }.isFailure)
                assertEquals("proposee", client.read(owner, reservation).single().status)
                client.decide(proposal, accept)
                assertTrue(runCatching { client.decide(proposal, !accept) }.isFailure)
                val reloaded = ClientAssuranceProposals(token = { "owner" }, baseUrl = base, anonKey = "test")
                val row = reloaded.read(owner, reservation).single()
                assertEquals(if (accept) "acceptee" else "refusee", row.status)
                assertEquals(1300L, row.clientAmount)
            } finally { server.stop(0) }
        }
    }
}
