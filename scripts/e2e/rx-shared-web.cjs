const assert=require('node:assert/strict');
const {createClient}=require('@supabase/supabase-js');
function client(token){return createClient('http://127.0.0.1:18741','fixture-key',{
 auth:{persistSession:false,autoRefreshToken:false},global:{headers:{Authorization:'Bearer '+token}}
});}
(async()=>{
 const owner=await client('fixture-owner').rpc('naxa_client_mes_ordonnances');
 assert.ifError(owner.error);assert.equal(owner.data.length,1);
 assert.equal(owner.data[0].id,'8807c044-da82-4b6d-8959-e2ac6ff4b174');
 assert.equal(owner.data[0].statut,'en_attente');assert.equal(owner.data[0].pharmacie_nom,'Pharmacie fictive');
 const other=await client('fixture-other').rpc('naxa_client_mes_ordonnances');
 assert.ifError(other.error);assert.deepEqual(other.data,[]);
 const staff=await client('fixture-staff').rpc('naxa_client_mes_ordonnances');
 assert.equal(staff.status,403);assert.ok(staff.error);
 console.log('Transport ordonnance Android -> lecture SDK Web et isolation de la fixture : OK');
})().catch(error=>{console.error(error);process.exitCode=1;});
