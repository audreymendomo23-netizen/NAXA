package cm.naxa.app

import java.net.ServerSocket
import kotlin.concurrent.thread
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
            val server = ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
            val worker = thread(isDaemon = true) {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: java.net.SocketException) { break }
                    socket.use {
                        it.soTimeout = 5000
                        val input = it.getInputStream().bufferedReader(Charsets.UTF_8)
                        val request = input.readLine()?.split(' ') ?: return@use
                        val headers = mutableMapOf<String, String>()
                        while (true) {
                            val line = input.readLine()?.takeIf(String::isNotEmpty) ?: break
                            headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
                        }
                        val isOwner = headers["authorization"] == "Bearer owner"
                        var code = 404
                        var response = ""
                        if (request[0] == "GET" && request[1].substringBefore('?').endsWith("/assurance_montant_propositions")) {
                            val query = java.net.URLDecoder.decode(request[1].substringAfter('?'), "UTF-8")
                            val row = JSONObject().put("id", proposal).put("client_id", owner).put("reservation_id", reservation)
                                .put("statut", state.get()).put("montant_assureur_fcfa", 1700)
                                .put("montant_client_fcfa", 1300).put("motif", "Contrat de test")
                            response = (if (isOwner && query.contains("client_id=eq.$owner") &&
                                query.contains("reservation_id=eq.$reservation")) JSONArray().put(row) else JSONArray()).toString()
                            code = 200
                        } else if (request[0] == "POST" && request[1].endsWith("/rpc/assurance_repondre_proposition_montant")) {
                            val body = JSONObject(buildString { repeat(headers.getValue("content-length").toInt()) { append(input.read().toChar()) } })
                            val decision = body.opt("p_accepter")
                            val ok = isOwner && body.optString("p_proposition") == proposal && decision is Boolean &&
                                state.compareAndSet("proposee", if (decision) "acceptee" else "refusee")
                            code = if (ok) 204 else 403
                        }
                        val bytes = response.toByteArray(Charsets.UTF_8)
                        val reason = when (code) { 200 -> "OK"; 204 -> "No Content"; 403 -> "Forbidden"; else -> "Not Found" }
                        val output = it.getOutputStream()
                        output.write("HTTP/1.1 $code $reason\r\nConnection: close\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\n\r\n".toByteArray(Charsets.US_ASCII))
                        output.write(bytes)
                        output.flush()
                    }
                }
            }
            try {
                val base = "http://127.0.0.1:${server.localPort}"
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
            } finally { server.close(); worker.join(6000) }
        }
    }
}
