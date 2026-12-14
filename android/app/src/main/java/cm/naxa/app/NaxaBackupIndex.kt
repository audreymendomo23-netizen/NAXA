package cm.naxa.app

import org.json.JSONObject
import org.json.JSONArray

/** A deliberately limited, read-only index; never a document, invoice or medical-record restore. */
internal object NaxaBackupIndex {
    private val allowed=setOf("prescriptions","exam_results","credit_requests")
    private const val limit=30
    fun section(name:String,rows:List<JSONObject>):JSONObject {
        require(name in allowed && rows.size<=limit+1)
        val array=JSONArray()
        rows.take(limit).forEach{row->
            val status=if(name=="exam_results")row.getString("status") else row.getString("statut")
            val item=JSONObject().put("id",row.getString("id")).put("status",status)
            array.put(item)
        }
        return JSONObject().put("rows",array).put("more_available",rows.size>limit)
    }
    fun validate(index:JSONObject):JSONObject {
        val keys=index.keys().asSequence().toSet()
        require(keys.isNotEmpty() && keys.all{it in allowed})
        require(("prescriptions" in keys)==("exam_results" in keys))
        keys.forEach{key->
            val section=index.getJSONObject(key)
            require(section.keys().asSequence().toSet()==setOf("rows","more_available"))
            require(section.get("more_available") is Boolean)
            val rows=section.getJSONArray("rows")
            require(rows.length()<=limit)
            val seen=mutableSetOf<String>()
            for(i in 0 until rows.length()){
                val row=rows.getJSONObject(i)
                require(row.keys().asSequence().toSet()==setOf("id","status"))
                val id=row.getString("id")
                require(isNaxaUuid(id)&&seen.add(id))
                val status=row.getString("status")
                require(status.matches(Regex("[A-Za-z0-9_-]{1,64}")))
            }
        }
        return index
    }
}
