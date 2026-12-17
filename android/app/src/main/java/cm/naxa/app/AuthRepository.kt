package cm.naxa.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class NaxaProfile(
    val userId: String,
    val role: String,
    val ageVerified: Boolean,
    val activeRole: String = role,
    val activePharmacyId: String? = null,
    val activePartnerId: String? = null,
    val activePartnerType: String? = null,
    val activeWorkspace: String = inferNativeWorkspace(activeRole),
    val activeCenterId: String? = null
) {
    val effectiveRole: String
        get() = activeRole.ifBlank { role }
}

private fun inferNativeWorkspace(role: String): String = when (role) {
    "admin" -> "admin"
    "client" -> "client"
    "promoteur", "pharmacie", "caisse", "responsable", "comptable",
    "pharmacien", "gestionnaire_stock", "magasinier", "livreur" -> "pharmacy"
    else -> "unresolved"
}
data class AuthResult(val profile: NaxaProfile, val accessToken: String, val refreshToken: String)

private class NaxaHttpException(
    val statusCode: Int,
    val errorCode: String,
    message: String
) : IOException(message)

class AuthRepository(private val tokenStore: SecureTokenStore) {
    // One encrypted session per app process: coordinate all repository instances.
    private companion object { val sessionMutex = Mutex() }
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    internal suspend fun startGoogle(verifier:String) = withContext(Dispatchers.IO) {
        requireConfigured()
        sessionMutex.withLock {
            tokenStore.sealPreference("google.pkce",System.currentTimeMillis().toString()+"|"+verifier)
        }
    }

    internal suspend fun exchangeGoogle(code:String):GoogleGrant = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            val state = requireNotNull(tokenStore.preference("google.pkce")).split('|')
            tokenStore.sealPreference("google.pkce","")
            require(state.size==2 && System.currentTimeMillis()-state.first().toLong() in 0L..600000L)
            val base=BuildConfig.SUPABASE_URL.trimEnd('/')
            val data=JSONObject().put("auth_code",code).put("code_verifier",state.last())
            val session=execute(Request.Builder().url("$base/auth/v1/token?grant_type=pkce")
                .header("apikey",BuildConfig.SUPABASE_ANON_KEY).post(data.toString().toRequestBody(jsonType)).build())
            val user=session.getJSONObject("user")
            val id=user.getString("id")
            require(isNaxaUuid(id) && user.getJSONObject("app_metadata").getString("provider")=="google")
            val access=session.getString("access_token")
            val refresh=session.getString("refresh_token")
            require(access.isNotBlank() && refresh.isNotBlank())
            val fields="role,username,first_name,last_name,phone,date_of_birth,age_verified,consent_accepted_at"
            val request=Request.Builder().url("$base/rest/v1/profiles?id=eq.$id&select=$fields")
                .header("apikey",BuildConfig.SUPABASE_ANON_KEY).header("Authorization","Bearer $access").build()
            val rows=http.newCall(request).execute().use {
                check(it.isSuccessful)
                org.json.JSONArray(it.body!!.string())
            }
            check(rows.length()<=1)
            val info=rows.optJSONObject(0) ?: JSONObject()
            val pending=rows.length()==0 || (info.getString("role")=="client" &&
                (!info.optBoolean("age_verified") || fields.split(',').any { info.isNull(it) }))
            info.put("incomplete",pending)
            // Supabase may have assigned an unfinished legacy alias at signup.
            // Use verified Auth identity, not editable user metadata, to recognize it.
            info.put("auth_email",user.optString("email"))
            val meta=user.optJSONObject("user_metadata")
            if(info.isNull("first_name")) info.put("first_name",meta?.optString("given_name"))
            if(info.isNull("last_name")) info.put("last_name",meta?.optString("family_name"))
            GoogleGrant(access,refresh,info,id)
        }
    }

    internal suspend fun abandonGoogle(grant:GoogleGrant?) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runCatching {
                tokenStore.sealPreference("google.pkce","")
                if(grant!=null) execute(Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/')+"/auth/v1/logout?scope=local")
                    .header("apikey",BuildConfig.SUPABASE_ANON_KEY).header("Authorization","Bearer "+grant.access)
                    .post("{}".toRequestBody(jsonType)).build())
            }
            Unit
        }
    }

    internal suspend fun finishGoogle(grant:GoogleGrant,body:JSONObject?):NaxaProfile = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            require(grant.info.getBoolean("incomplete")== (body!=null))
            if(body!=null) {
                val request=Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/')+"/rest/v1/rpc/naxa_complete_google_profile")
                    .header("apikey",BuildConfig.SUPABASE_ANON_KEY).header("Authorization","Bearer "+grant.access)
                    .post(body.toString().toRequestBody(jsonType)).build()
                http.newCall(request).execute().use { check(it.isSuccessful && it.body?.string()?.trim()=="true") }
            }
            val profile=loadProfile(grant.access)
            tokenStore.save(grant.access,grant.refresh)
            profile
        }
    }

    private fun passwordSession(email: String, password: String): JSONObject {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val response = execute(
            Request.Builder()
                .url("${BuildConfig.SUPABASE_URL.trimEnd('/')}/auth/v1/token?grant_type=password")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(jsonType))
                .build()
        )
        return response
    }

    suspend fun completeRegistration(details: JSONObject, password: String) = withContext(Dispatchers.IO) {
        requireConfigured()
        val session = passwordSession(details.getString("email"), password)
        val token = session.getString("access_token")
        try {
            val result = execute(Request.Builder().url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/auth/complete-signup")
                .header("Authorization", "Bearer $token").post(details.toString().toRequestBody(jsonType)).build())
            check(result.optBoolean("ok"))
        } finally {
            runCatching {
                val logout = Request.Builder().url(BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/logout?scope=local")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY).header("Authorization", "Bearer $token")
                    .post("{}".toRequestBody(jsonType)).build()
                http.newCall(logout).execute().close()
            }
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
        requireConfigured()
        val response = execute(Request.Builder()
            .url(BuildConfig.NAXA_BASE_URL.trimEnd('/') + "/api/v1/auth/native-login")
            .post(JSONObject().put("identity", email.trim()).put("password", password).toString().toRequestBody(jsonType)).build())
        val access = response.optString("access_token")
        val refresh = response.optString("refresh_token")
        if (access.isBlank() || refresh.isBlank()) throw IOException("Réponse Auth incomplète.")
        val profile = loadProfile(access)
        tokenStore.save(access, refresh)
        AuthResult(profile, access, refresh)
        }
    }

    /**
     * Keeps the encrypted session on transient network/API errors.
     * A refresh is attempted only when the API explicitly rejects the access token.
     */
    suspend fun restoreSession(): NaxaProfile? = withContext(Dispatchers.IO) {
        sessionMutex.withLock { restoreSessionLocked() }
    }

    private fun restoreSessionLocked(): NaxaProfile? {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            return null
        }
        val saved = tokenStore.read() ?: return null

        val replayPilot = BuildConfig.DEBUG && BuildConfig.REPLAY_SESSION_BROKER &&
            BuildConfig.SUPABASE_URL.trimEnd('/') == "https://pwfftcsjyeibxxqhwysw.supabase.co"
        // The unverified exp is only a scheduling hint. The Replay broker itself
        // authenticates the bearer with GoTrue before using the claims.
        val renewEarly = replayPilot && expiresSoon(saved.first)
        if (!renewEarly) {
            try {
                return loadProfile(saved.first)
            } catch (error: NaxaHttpException) {
                if (error.statusCode == 403 && error.errorCode == "PROFILE_INACTIVE") { tokenStore.clear(); throw error }
                if (error.statusCode != 401 || error.errorCode != "AUTH_INVALID") throw error
            }
        }

        val refreshed = try {
            val base = BuildConfig.SUPABASE_URL.trimEnd('/')
            val refreshRequest = Request.Builder()
                .url(base + if (replayPilot) "/functions/v1/naxa-replay-session-refresh" else "/auth/v1/token?grant_type=refresh_token")
                .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .header("Content-Type", "application/json")
                .post(JSONObject().put("refresh_token", saved.second).toString().toRequestBody(jsonType))
            if (replayPilot) refreshRequest.header("Authorization", "Bearer " + saved.first)
            // A refresh body is sensitive. Hand it over only to the exact host and
            // route above; never follow a redirect or fall back around the pilot gate.
            val noRedirect = http.newBuilder().followRedirects(false).followSslRedirects(false).build()
            execute(refreshRequest.build(),noRedirect)
        } catch (error: NaxaHttpException) {
            val directlyTerminal = !replayPilot && error.statusCode in 400..401 &&
                error.errorCode in setOf("refresh_token_already_used", "refresh_token_not_found", "session_not_found", "session_expired", "invalid_grant")
            // Supabase's Edge gateway can reject a genuinely expired JWT before
            // reaching the handler. A 401 is terminal only on this pinned route.
            val pilotTerminal = replayPilot && error.statusCode == 401
            if (directlyTerminal || pilotTerminal) {
                tokenStore.clear()
                return null
            }
            throw error
        }

        val access = refreshed.optString("access_token")
        val refresh = refreshed.optString("refresh_token")
        if (access.isBlank() || refresh.isBlank()) throw IOException("Renouvellement de session incomplet.")
        // Persist a rotated pair before the separate profile call. A transient
        // profile outage must not discard the new refresh token.
        tokenStore.save(access, refresh)
        val profile = try {
            loadProfile(access)
        } catch (error: NaxaHttpException) {
            if (error.statusCode == 401 || (error.statusCode == 403 && error.errorCode == "PROFILE_INACTIVE")) tokenStore.clear()
            throw error
        }
        return profile
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
        val saved = tokenStore.read()
        if (saved != null && BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()) {
            try {
                execute(
                    Request.Builder()
                        .url("${BuildConfig.SUPABASE_URL.trimEnd('/')}/auth/v1/logout?scope=local")
                        .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                        .header("Authorization", "Bearer ${saved.first}")
                        .post("".toRequestBody(null))
                        .build()
                )
            } catch (_: Exception) {
                // Local credentials are always removed; remote expiry/revocation remains server-controlled.
            }
        }
        tokenStore.clear()
        }
    }

    private fun loadProfile(accessToken: String): NaxaProfile {
        val response = execute(
            Request.Builder()
                .url("${BuildConfig.NAXA_BASE_URL.trimEnd('/')}/api/v1/auth/session")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
        )
        val profile = response.optJSONObject("profile") ?: throw IOException("Profil NAXA absent.")
        if (!profile.optBoolean("active", false)) throw IOException("Compte inactif ou suspendu.")
        val userId = response.optJSONObject("user")?.optString("id").orEmpty()
        if (userId.isBlank()) throw IOException("Identité de session absente.")
        val ageVerified = profile.optBoolean("ageVerified", false)
        if (!ageVerified) {
            throw NaxaHttpException(
                403,
                "AGE_VERIFICATION_REQUIRED",
                "Votre compte doit être vérifié avant l’accès."
            )
        }
        val baseRole = profile.optString("role", "Compte NAXA")
        val activeRole = profile.optString("activeRole").takeIf { it.isNotBlank() } ?: baseRole
        return NaxaProfile(
            userId = userId,
            role = baseRole,
            ageVerified = true,
            activeRole = activeRole,
            activePharmacyId = profile.optString("activePharmacyId").takeIf { it.isNotBlank() },
            activePartnerId = profile.optString("activePartnerId").takeIf { it.isNotBlank() },
            activePartnerType = profile.optString("activePartnerType").takeIf { it.isNotBlank() },
            activeWorkspace = profile.optString("activeWorkspace").takeIf { it.isNotBlank() }
                ?: inferNativeWorkspace(activeRole),
            activeCenterId = profile.optString("activeCenterId").takeIf { it.isNotBlank() }
        )
    }

    private fun expiresSoon(access: String): Boolean = runCatching {
        val middle = access.split('.')[1]
        val payload = android.util.Base64.decode(middle, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        val expires = JSONObject(String(payload, Charsets.UTF_8)).getLong("exp")
        expires <= System.currentTimeMillis() / 1000L + 120L
    }.getOrDefault(false)

    private fun execute(request: Request, client: OkHttpClient = http): JSONObject {
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val payload = try {
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful || (payload.has("ok") && !payload.optBoolean("ok"))) {
                val code = payload.optString("error_code").ifBlank { payload.optString("code").ifBlank { payload.optString("error") } }
                val message = when (code) {
                    "AUTH_REQUIRED", "AUTH_INVALID", "invalid_grant" -> "Identifiants invalides ou session expirée."
                    "PROFILE_INACTIVE" -> "Compte inactif ou suspendu."
                    "AGE_VERIFICATION_REQUIRED", "PROFILE_INCOMPLETE" -> "Votre compte doit être vérifié avant l’accès."
                    "PROFILE_LOOKUP_UNAVAILABLE", "PROFILE_CONTEXT_UNAVAILABLE", "AUTH_UNAVAILABLE" ->
                        "Contexte de compte indisponible. Réessayez dans quelques instants."
                    else -> payload.optString("msg")
                        .ifBlank { payload.optString("message") }
                        .ifBlank { "Connexion impossible (HTTP ${response.code})." }
                }
                throw NaxaHttpException(response.code, code, message)
            }
            return payload
        }
    }

    suspend fun currentAccessToken(): String = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            if (restoreSessionLocked() == null) throw IOException("La session NAXA doit être renouvelée.")
            tokenStore.read()?.first ?: throw IOException("La session NAXA doit être renouvelée.")
        }
    }

    private fun requireConfigured() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            throw IOException("Configuration Android manquante : SUPABASE_URL et SUPABASE_ANON_KEY.")
        }
    }
}
