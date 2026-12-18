package cm.naxa.app

import org.junit.Test
import org.junit.Assert.*
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL

class NaxaBackupDriveTransportTest {
    private val owner="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private class Reply(url:URL,val status:Int,val payload:String):HttpURLConnection(url){
        override fun connect(){}
        override fun disconnect(){}
        override fun usingProxy()=false
        override fun getResponseCode()=status
        override fun getInputStream()=ByteArrayInputStream(payload.toByteArray())
        override fun getErrorStream()=ByteArrayInputStream(payload.toByteArray())
        override fun getOutputStream()=java.io.ByteArrayOutputStream()
    }
    @Test fun transientReadsRetryTwiceAndNeverFollowRedirects(){
        var count=0
        val pauses=mutableListOf<Long>()
        val client=NaxaBackupDriveClient(owner,connection={url->
            assertEquals("www.googleapis.com",url.host)
            count++
            Reply(url,if(count<3)503 else 200,"{\"files\":[]}")
        },pause={pauses.add(it)})
        assertTrue(client.list("synthetic-token").isEmpty())
        assertEquals(3,count)
        assertEquals(listOf(1000L,2000L),pauses)
        var redirects=0
        val denied=NaxaBackupDriveClient(owner,connection={url->redirects++;Reply(url,302,"")},pause={fail("Redirect must not retry")})
        assertTrue(runCatching{denied.list("synthetic-token")}.isFailure)
        assertEquals(1,redirects)
    }
    @Test fun personalOperationRequiresSameGoogleAccountAndLiveSessionOnBothSides() = kotlinx.coroutines.runBlocking {
        val calls=mutableListOf<String>()
        val result=verifyNaxaBackupIdentity("expected",{calls.add("session")},{calls.add("account");"expected"})
        assertEquals("expected",result)
        assertEquals(listOf("session","account","session"),calls)
        calls.clear()
        val mismatch=runCatching{
            verifyNaxaBackupIdentity("expected",{calls.add("session")},{calls.add("account");"different"})
        }.exceptionOrNull()
        assertTrue(mismatch is NaxaBackupAccountMismatch)
        assertEquals(listOf("session","account"),calls)
        calls.clear()
        val expiredBefore=runCatching{
            verifyNaxaBackupIdentity("expected",{calls.add("session");error("session changed")},{calls.add("account");"expected"})
        }
        assertTrue(expiredBefore.isFailure)
        assertEquals(listOf("session"),calls)
        calls.clear()
        val changedAfter=runCatching{
            verifyNaxaBackupIdentity("expected",{
                if(calls.contains("account"))error("session changed")
                calls.add("session")
            },{calls.add("account");"expected"})
        }
        assertTrue(changedAfter.isFailure)
        assertEquals(listOf("session","account"),calls)
    }
    @Test fun wrongGoogleAccountStopsBeforeFileAccess(){
        var count=0
        val client=NaxaBackupDriveClient(owner,connection={url->
            count++
            assertTrue(url.path.endsWith("/about"))
            Reply(url,200,"{\"user\":{\"permissionId\":\"different-account\"}}")
        },pause={fail("No retry")})
        val entry=NaxaPendingUpload("original-account","parent","id","NAXA+-test.naxabackup",byteArrayOf(1))
        assertTrue(runCatching{client.finish("synthetic-token",entry)}.isFailure)
        assertEquals(1,count)
    }
    @Test fun conflictAfterAcceptedUploadIsVerifiedAndNeverDuplicates(){
        var stored=false
        var posts=0
        val id="fixture-file";val folder="fixture-folder";val name="NAXA+-fixture.naxabackup"
        val bytes="fixture ciphertext".toByteArray()
        val client=NaxaBackupDriveClient(owner,connection={url->
            val query=java.net.URLDecoder.decode(url.query.orEmpty(),"UTF-8")
            when{
                url.path.endsWith("/about")->Reply(url,200,"{\"user\":{\"permissionId\":\"fixture-account\"}}")
                url.path.startsWith("/upload/")->{
                    posts++;stored=true;Reply(url,409,"")
                }
                query.contains("mimeType = 'application/vnd.google-apps.folder'")->Reply(url,200,"{\"files\":[{\"id\":\"$folder\"}]}")
                query.contains("alt=media")->Reply(url,200,bytes.toString(Charsets.UTF_8))
                else->Reply(url,200,if(stored)"{\"files\":[{\"id\":\"$id\",\"name\":\"$name\",\"size\":\""+bytes.size+"\"}]}" else "{\"files\":[]}")
            }
        },pause={fail("No retry expected")})
        val pending=NaxaPendingUpload("fixture-account",folder,id,name,bytes)
        assertEquals(name,client.finish("synthetic-token",pending))
        assertEquals(name,client.finish("synthetic-token",pending))
        assertEquals(1,posts)
        assertTrue(runCatching{client.finish("synthetic-token",pending.copy(archive="different bytes!!".toByteArray()))}.isFailure)
        assertEquals(1,posts)
    }
    @Test fun revocationPostsOnlyToGoogleAndRequiresConfirmedSuccess(){
        for(status in listOf(200,302,400,503)){
            val output=java.io.ByteArrayOutputStream()
            var calls=0
            lateinit var reply:HttpURLConnection
            val client=NaxaBackupDriveClient(owner,connection={url->
                calls++
                assertEquals("https://oauth2.googleapis.com/revoke",url.toString())
                reply=object:HttpURLConnection(url){
                    override fun connect(){}
                    override fun disconnect(){}
                    override fun usingProxy()=false
                    override fun getOutputStream()=output
                    override fun getResponseCode():Int{
                        assertEquals("POST",requestMethod)
                        assertFalse(instanceFollowRedirects)
                        assertEquals("application/x-www-form-urlencoded",getRequestProperty("Content-Type"))
                        return status
                    }
                }
                reply
            },pause={fail("Revocation must not be retried automatically")})
            val result=runCatching{client.revoke("synthetic+token&value")}
            assertEquals(status==200,result.isSuccess)
            assertEquals(1,calls)
            assertEquals("token=synthetic%2Btoken%26value",output.toString("UTF-8"))
        }
    }
    @Test fun onlyResolvedDriveFileGrantWithValidTokenCanOpenSession(){
        val scope=listOf(naxaBackupDriveScope)
        assertEquals("synthetic-token",validateNaxaDriveGrant(false,scope,"synthetic-token"))
        for(invalid in listOf(null,""," ","token with spaces","x".repeat(8193))){
            assertTrue(runCatching{validateNaxaDriveGrant(false,scope,invalid)}.isFailure)
        }
        assertTrue(runCatching{validateNaxaDriveGrant(true,scope,"synthetic-token")}.isFailure)
        assertTrue(runCatching{validateNaxaDriveGrant(false,listOf("https://www.googleapis.com/auth/drive"),"synthetic-token")}.isFailure)
    }
    @Test fun expiredAndQuotaAreNotRetried(){
        for(status in listOf(401,403)){
            var count=0
            val client=NaxaBackupDriveClient(owner,connection={url->
                count++;Reply(url,status,"{\"error\":{\"reason\":\"storageQuotaExceeded\"}}")
            },pause={fail("No retry for expired or quota")})
            val error=runCatching{client.list("synthetic-token")}.exceptionOrNull()
            assertTrue(if(status==401)error is NaxaBackupDriveExpired else error is NaxaBackupDriveQuota)
            assertEquals(1,count)
        }
    }
}
