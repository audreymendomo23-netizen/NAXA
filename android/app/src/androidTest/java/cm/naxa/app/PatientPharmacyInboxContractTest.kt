package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class PatientPharmacyInboxContractTest {
    private val user = "11111111-1111-4111-8111-111111111111"
    private val thread = "22222222-2222-4222-8222-222222222222"
    private fun row(id:String) = JSONObject().put("id",id)
    @Test fun mapsPatientFlowsAndArchivePages() = runBlocking {
        val reads=mutableListOf<Pair<String,Map<String,String>>>()
        val calls=mutableListOf<Pair<String,JSONObject>>()
        val repo=PatientInboxRepository(user,"client",{ table, _, args ->
            reads.add(table to args.toMap())
            when(table) {
                "fils_messages" -> listOf(row(thread).put("anonyme",true))
                "messages_pharmacie" -> listOf(row("newer"),row("older"))
                else -> error("Unexpected table")
            }
        },{ method, body -> calls.add(method to body); "null" })
        assertEquals(thread,repo.threads(false).single().getString("id"))
        repo.threads(true,30)
        assertEquals("eq."+user,reads[0].second["client_id"])
        assertEquals("is.null",reads[0].second["client_archived_at"])
        assertEquals("not.is.null",reads[1].second["client_archived_at"])
        assertEquals("30",reads[1].second["offset"])
        assertEquals(listOf("older","newer"),repo.open(thread).map { it.getString("id") })
        assertEquals("eq."+thread,reads.first{it.first=="messages_pharmacie"}.second["fil_id"])
        repo.reply(thread,"Message fictif")
        repo.archive(thread,true)
        repo.archive(thread,false)
        assertTrue(repo.anonymity(thread))
        repo.setAnonymity(thread,false)
        assertEquals(listOf("marquer_fil_lu","repondre_message","archiver_conversation_client","archiver_conversation_client","definir_anonymat_fil"),calls.map{it.first})
        assertTrue(calls.all{it.second.getString("p_fil")==thread})
        assertEquals("Message fictif",calls[1].second.getString("p_corps"))
        assertTrue(calls[2].second.getBoolean("p_archiver"))
        assertFalse(calls[3].second.getBoolean("p_archiver"))
        assertFalse(calls[4].second.getBoolean("p_anonyme"))
    }
    @Test fun refusesWrongWorkspaceAndUnownedThreadBeforeAction() = runBlocking {
        val wrong=PatientInboxRepository(user,"pharmacy",{_,_,_->throw AssertionError("lookup not allowed")},{_,_->throw AssertionError("RPC not allowed")})
        assertTrue(runCatching{wrong.threads(false)}.exceptionOrNull() is IllegalArgumentException)
        val unowned=PatientInboxRepository(user,"client",{table,_,args->
            assertEquals("fils_messages",table)
            assertEquals("eq."+user,args.toMap()["client_id"])
            emptyList()
        },{_,_->throw AssertionError("Mutation on unowned thread")})
        assertTrue(runCatching{unowned.reply(thread,"Message fictif")}.exceptionOrNull() is NoSuchElementException)
        assertTrue(runCatching{unowned.open(thread)}.exceptionOrNull() is NoSuchElementException)
        assertTrue(runCatching{unowned.archive(thread,true)}.exceptionOrNull() is NoSuchElementException)
        assertTrue(runCatching{unowned.reply(thread,"")}.exceptionOrNull() is IllegalArgumentException)
    }
    @Test fun doesNotReplayUncertainReply() = runBlocking {
        var attempts=0
        val repo=PatientInboxRepository(user,"client",{_,_,_->listOf(row(thread))},{ method,_ ->
            assertEquals("repondre_message",method)
            attempts++
            throw IOException("Fixture: response lost")
        })
        assertTrue(runCatching{repo.reply(thread,"Message fictif")}.exceptionOrNull() is IOException)
        assertEquals(1,attempts)
    }
}
