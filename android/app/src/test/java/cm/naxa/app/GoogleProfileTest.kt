package cm.naxa.app

import org.junit.Test
import org.junit.Assert.*
import java.net.URI
import java.time.LocalDate

class GoogleProfileTest {
    @Test fun pkceChallenge() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            googleChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
    }
    @Test fun callbackScope() {
        val code="a".repeat(36)
        val uri="cm.naxa.app.alpha4://oauth/google?code=$code"
        fun read(value:String)=verifiedGoogleCode(URI(value),"cm.naxa.app.alpha4")
        assertEquals(code,read(uri))
        assertNull(read("$uri&code=$code"))
        assertNull(read(uri.replace("oauth","foreign")))
        assertNull(read(uri.replace("alpha4","alpha3")))
        assertNull(read("$uri#token"))
    }
    @Test fun autonomousAliasPreservesEstablishedAliasButReplacesProvisional() {
        val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val expected="c"+id.replace("-","").take(29)
        assertEquals(expected,autonomousGoogleAlias(id,"jean@example.invalid","jean_f21d"))
        assertEquals(expected,autonomousGoogleAlias(id,"jean@example.invalid",""))
        assertEquals("jean237",autonomousGoogleAlias(id,"jean@example.invalid","Jean237"))
    }
    @Test fun adultAndConsent() {
        fun checkForm(date:String,consent:Boolean=true)=googleFormIssue("abc","Anne","Paul","+237690000000",date,consent,LocalDate.parse("2026-12-13"))
        assertNull(checkForm("2008-12-13"))
        assertNotNull(checkForm("2008-12-14"))
        assertNotNull(checkForm("2008-12-13",false))
        assertNotNull(checkForm("2008-02-30"))
        assertNull(googleCountry("+23769000000"))
        assertNull(googleCountry("+999690000000"))
        assertEquals("GA",googleCountry("+24101000000"))
    }
}
