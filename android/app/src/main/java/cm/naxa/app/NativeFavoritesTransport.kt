package cm.naxa.app

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Stateless contract on the existing authenticated transport; never merges a device cache. */
internal class NativeFavoritesTransport(
    origin: String,
    private val user: String,
    private val execute: suspend (Request.Builder) -> String,
) {
    init { require(isNaxaUuid(user)) }
    private val endpoint = origin.toHttpUrl().newBuilder().addPathSegments("rest/v1/favoris_client").build()

    suspend fun read(ref: String? = null): List<JSONObject> {
        val url = endpoint.newBuilder().addQueryParameter("user_id","eq.$user")
            .addQueryParameter("select","produit_ref,nom,dosage,pharmacie,prix,saved_at")
            .addQueryParameter("order","saved_at.desc,id").addQueryParameter("limit","100")
        if (ref != null) {
            require(ref.isNotBlank() && ref.length <= 200)
            url.addQueryParameter("produit_ref","eq.$ref")
        }
        val rows = JSONArray(execute(Request.Builder().url(url.build())))
        return List(rows.length()) { rows.getJSONObject(it) }
    }

    suspend fun add(product: JSONObject) {
        val id = product.valueOfField("id")
        require(isNaxaUuid(id))
        val name = product.valueOfField("nom").trim().take(200)
        require(name.isNotBlank())
        val body = JSONObject().put("user_id",user).put("produit_ref",id).put("produit_id",id)
            .put("nom",name).put("dosage",product.valueOfField("dosage").take(100)).put("demo",false)
        val url = endpoint.newBuilder().addQueryParameter("on_conflict","user_id,produit_ref").build()
        execute(Request.Builder().url(url).header("Prefer","resolution=ignore-duplicates,return=minimal")
            .post(body.toString().toRequestBody("application/json".toMediaType())))
    }

    suspend fun remove(ref: String) {
        require(ref.isNotBlank() && ref.length <= 200)
        val url = endpoint.newBuilder().addQueryParameter("user_id","eq.$user")
            .addQueryParameter("produit_ref","eq.$ref").build()
        execute(Request.Builder().url(url).delete())
    }
}
