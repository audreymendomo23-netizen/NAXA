const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const ts = require("typescript");
const ACTOR = "11111111-1111-4111-8111-111111111111";
const SITE = "22222222-2222-4222-8222-222222222222";
const DEVICE = "33333333-3333-4333-8333-333333333333";
const TOKEN = "qualification-only-device-token-not-a-real-token";
const FORWARD = "MobileMoney";

function loadSource(relative, stubs = {}) {
  const source = fs.readFileSync(path.resolve(relative), "utf8");
  const output = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
  }).outputText;
  const mod = { exports: {} };
  const wrapper = vm.runInThisContext("(function(module,exports,require){" + output + "})", { filename:relative });
  wrapper(mod,mod.exports,s => Object.hasOwn(stubs,s) ? stubs[s] : require(s));
  return mod.exports;
}

const parser=loadSource("src/lib/promoteurPaymentSms.ts");
const receivedTime=new Date().toISOString();
const sample={
  deviceId:DEVICE,deviceToken:TOKEN,canal:"mtn_momo",senderOriginAddress:FORWARD,
  smsText:"Vous avez reçu 6 000 FCFA de PAYEUR FICTIF (237600000001) sur votre compte Mobile Money à 2026-12-19 12:00:00. Identifiant de transaction financière : FIXTURE-CREDIT-PILOT-01",
  smsReceivedAt:receivedTime,
};

function route(flags={}) {
  const calls={insert:[],updated:[],tables:[]};
  const db={from(table){
    calls.tables.push(table);
    const query={
      filters:{},
      select(){return this;},
      eq(k,v){this.filters[k]=v;return this;},
      async maybeSingle(){
        if(table==="naxa_payment_notification_devices"){
          assert.deepEqual(this.filters,{id:DEVICE,user_id:ACTOR});
          return {data:{id:DEVICE,user_id:ACTOR,workspace_type:"pharmacie",workspace_id:SITE,
            device_token_hash:"fixture-device-hash",is_active:!flags.deviceInactive,sms_consent_at:flags.consentMissing?null:receivedTime}};
        }
        if(table==="profiles"){ assert.equal(this.filters.id,ACTOR);return {data:{actif:!flags.profileInactive}}; }
        throw new Error("Unexpected query: "+table);
      },
      insert(row){assert.equal(table,"naxa_payment_evidence_intake");calls.insert.push(row);this.row=row;return this;},
      async single(){
        if(flags.duplicate)return {error:{code:"23505"}};
        return {data:{id:"44444444-4444-4444-8444-444444444444",...this.row}};
      },
      update(data){assert.equal(table,"naxa_payment_notification_devices");calls.updated.push(data);return this;},
    };
    return query;
  }};
  const handler=loadSource("src/app/api/paiements/android-sms/route.ts",{
    "next/server":{NextResponse:{json:Response.json}},
    "@/lib/supabase/server":{supabaseAdmin:()=>db},
    "@/lib/supabase/bearer-auth":{authenticateSupabaseBearer:async()=>
      flags.noSession?{ok:false,status:401}:{ok:true,user:{id:ACTOR},supabase:{}}},
    "@/lib/payment-pharmacy-reader":{resolvePaymentPharmacyReader:async()=>flags.wrongSite?null:SITE},
    "@/lib/appareil-token":{hashDeviceToken:t=>t===TOKEN?"fixture-device-hash":"different"},
    "@/lib/promoteurPaymentSms":parser,
  });
  return {calls,send:(changes={})=>handler.POST(new Request("http://127.0.0.1/fixture",{method:"POST",body:JSON.stringify({...sample,...changes})}))};
}

(async()=>{
  const good=route();
  const res=await good.send();
  assert.equal(res.status,202);
  const body=await res.json();
  assert.equal(body.status,"waiting_for_pair");
  const [stored]=good.calls.insert;
  assert.equal(good.calls.insert.length,1);
  assert.equal(stored.workspace_id,SITE);
  assert.equal(stored.actor_id,ACTOR);
  assert.equal(stored.direction,"merchant_credit");
  assert.equal(stored.source_type,"sms_receiver");
  assert.equal(stored.amount,6000);
  assert.equal(stored.success,true);
  assert.match(stored.transaction_reference,/fixture-credit-pilot-01/i);
  assert.match(stored.source_payload_sha256,/^[a-f0-9]{64}$/);
  assert.equal(stored.smsText,undefined);
  assert.equal(stored.match_status,"manual_review");
  assert.equal("receipt_number" in body,false);
  assert.equal(good.calls.updated.length,1);
  for(const [flags,expected] of [[{noSession:true},401],[{consentMissing:true},403],[{deviceInactive:true},403],
    [{profileInactive:true},403],[{wrongSite:true},403]]){
    const r=route(flags);
    assert.equal((await r.send()).status,expected);
    assert.equal(r.calls.insert.length,0);
  }
  const repeat=route({duplicate:true});
  assert.equal((await (await repeat.send()).json()).status,"duplicate");
  console.log("NAXA_ACTUAL_HTTP_ROUTE_FIXTURE_PASS");
})().catch(error=>{console.error(error);process.exitCode=1;});
