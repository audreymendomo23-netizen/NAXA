package cm.naxa.app

import org.json.JSONObject

/** Explicitly limited personal address restore; never restore GPS, role or payment data. */
internal fun backupAddressFields(archived:JSONObject):JSONObject {
    val limits=mapOf("adresse_defaut" to 200,"ville_defaut" to 100,"quartier" to 100,"repere_defaut" to 180)
    require(archived.keys().asSequence().toSet()==limits.keys)
    val result=JSONObject()
    limits.forEach{(field,max)->
        val raw=archived.get(field)
        require(raw is String && raw.length<=max)
        result.put(field,raw.trim())
    }
    require(result.getString("adresse_defaut").length>=5 && result.getString("ville_defaut").length>=2)
    return result
}
