import assert from "node:assert/strict"
import {createClient} from "@supabase/supabase-js"
const url="http://127.0.0.1:8765", user="11111111-1111-4111-8111-111111111111", thread="22222222-2222-4222-8222-222222222222"
const sb=createClient(url,"synthetic-fixture-only",{auth:{persistSession:false},global:{headers:{Authorization:"Bearer owner"}}})
const rows=await sb.from("fils_messages").select("id,anonyme,client_archived_at,created_at,pharmacies(nom,ville,quartier),messages_pharmacie(corps,created_at,expediteur)").eq("client_id",user)
assert.equal(rows.error,null);assert.deepEqual(rows.data.map(r=>r.id),[thread])
const result=await sb.from("exam_results").select("id,client_id,status,title").eq("client_id",user).eq("status","published")
assert.equal(result.error,null);assert.equal(result.data.length,1);assert.equal(result.data[0].title,"Résultat fictif")
if(process.argv[2]==="before"){
 const r=await sb.rpc("repondre_message",{p_fil:thread,p_corps:"Web fictif"});assert.equal(r.error,null)
}else{
 const r=await sb.from("messages_pharmacie").select("id,expediteur,corps,created_at,lu_le").eq("fil_id",thread).order("created_at")
 assert.equal(r.error,null);assert.equal(r.data[0].lu_le,"2026-12-19");assert.ok(r.data.some(m=>m.corps==="Android fictif"))
 assert.equal(rows.data[0].client_archived_at,"2026-12-19")
}
console.log("PASS shared Web query contract",process.argv[2])
