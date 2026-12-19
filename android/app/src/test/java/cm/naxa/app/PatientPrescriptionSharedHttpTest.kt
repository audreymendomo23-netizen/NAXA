package cm.naxa.app

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PatientPrescriptionSharedHttpTest {
    @Test fun androidSendsPdfToSharedFixtureAndRefusesWrongActor() = runBlocking {
        val logical="https://fixture.invalid".toHttpUrl()
        val transport=OkHttpClient.Builder().addInterceptor { chain ->
            check(chain.request().url.host=="fixture.invalid")
            chain.proceed(chain.request().newBuilder().url(chain.request().url.newBuilder()
                .scheme("http").host("127.0.0.1").port(18741).build()).build())
        }.build()
        val owner="41c7c975-bf55-4c52-92ff-daa252cc262d"
        val pharmacy="8fff324a-70e5-4898-baa4-37563c072996"
        val bytes="%PDF-1.7\nFICTIF".toByteArray()
        suspend fun send(token:String)=submitPatientPrescription(transport,logical,"fixture-key",token,
            owner,pharmacy,"application/pdf",bytes,"note de recette") { true }
        val wrong=runCatching { send("fixture-other") }.exceptionOrNull()
        assertTrue(wrong is IOException)
        val staff=runCatching { send("fixture-staff") }.exceptionOrNull()
        assertTrue(staff is IOException)
        send("fixture-owner")
    }
}
