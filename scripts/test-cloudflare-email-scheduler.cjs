const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { transformSync } = require("esbuild");
const Module = require("node:module");
const base = path.resolve(__dirname, "..");
const scheduler = () => import("../cloudflare/email-scheduler.mjs");
const enabled = { NAXA_EMAIL_CRON_ENABLED: "true", CRON_SECRET: "test-only" };
const event = { cron: "*/5 * * * *" };
const quiet = { log() {} };
test("scheduled email defaults to disabled and skips other cron", async () => {
  const { runEmailSchedule } = await scheduler();
  const handler = { fetch() { throw Error("unexpected dispatch"); } };
  assert.deepEqual(await runEmailSchedule(handler, event, {}, {}, quiet), { skipped: true });
  assert.deepEqual(await runEmailSchedule(handler, { cron: "0 * * * *" }, enabled, {}, quiet), { skipped: true });
  await assert.rejects(runEmailSchedule(handler, event, { NAXA_EMAIL_CRON_ENABLED: "true" }, {}, quiet), /missing runtime secret/);
});
test("scheduled email uses existing route and authenticates without Vercel", async () => {
  const { runEmailSchedule } = await scheduler();
  const handler = { async fetch(request) {
    assert.equal(request.url, "https://naxa-plus.naxa-home.workers.dev/api/cron/validite");
    assert.equal(request.headers.get("Authorization"), "Bearer test-only");
    assert.equal(request.headers.has("x-vercel-protection-bypass"), false);
    return Response.json({ contract: "naxa-email-worker-v2", claimed: 2, sent: 1, retried: 1, dead: 0, syncErrors: [], deliveryErrors: [] });
  }};
  assert.equal((await runEmailSchedule(handler, event, enabled, {}, quiet)).sent, 1);
  await assert.rejects(runEmailSchedule({ fetch: async () => Response.json({ error: "Unauthorized" }, { status: 401 }) }, event, enabled, {}, quiet), /invalid worker contract/);
});
test("scheduled email never reports partial results as successful", async () => {
  const { runEmailSchedule } = await scheduler();
  const handler = { fetch: async () => Response.json({ contract: "naxa-email-worker-v2", claimed: 1, sent: 0, retried: 0, dead: 0, syncErrors: [], deliveryErrors: ["finish"] }, { status: 207 }) };
  await assert.rejects(runEmailSchedule(handler, event, enabled, {}, quiet), /incomplete dispatch/);
});
test("opt-in readiness uses existing runtime secret and never dispatches even with both flags enabled", async () => {
  const { runEmailSchedule } = await scheduler();
  const logs = [];
  const env = { ...enabled, NAXA_EMAIL_CRON_ENABLED: "false", NAXA_EMAIL_PROBE_ENABLED: "true" };
  const logger = { log: (...args) => logs.push(args.join(" ")) };
  let calls = 0;
  const handler = { async fetch(request) {
    calls++;
    assert.equal(new URL(request.url).searchParams.get("probe"), "1");
    assert.equal(request.headers.get("Authorization"), "Bearer test-only");
    return Response.json({ contract: "naxa-email-worker-v2", mode: "probe", ok: true, gatewayReady: true, databaseReady: true, privateValue: "never-log-this" });
  }};
  const expected = { mode: "probe", httpStatus: 200, contractReady: true, gatewayReady: true, databaseReady: true };
  assert.deepEqual(await runEmailSchedule(handler, event, env, {}, logger), expected);
  assert.deepEqual(await runEmailSchedule(handler, event, { ...env, NAXA_EMAIL_CRON_ENABLED: "true" }, {}, logger), expected);
  assert.equal(calls, 2);
  assert.ok(logs.every(s => !s.includes("test-only") && !s.includes("never-log-this")));
  await assert.rejects(runEmailSchedule({ fetch: async () => Response.json({ contract: "naxa-email-worker-v2", mode: "probe", ok: false, gatewayReady: false, databaseReady: true }, { status: 503 }) }, event, env, {}, quiet), /readiness failed/);
  await assert.rejects(runEmailSchedule({ fetch: async () => Response.json({ contract: "naxa-email-worker-v2", mode: "probe", ok: false, gatewayReady: true, databaseReady: true }) }, event, env, {}, quiet), /readiness failed/);
  await assert.rejects(runEmailSchedule(handler, event, { NAXA_EMAIL_PROBE_ENABLED: "true" }, {}, quiet), /missing runtime secret/);
  assert.equal(calls, 2);
});
function loadRoute(db) {
  const name = path.join(base, "src/app/api/cron/validite/route.ts");
  const code = transformSync(fs.readFileSync(name, "utf8"), { loader: "ts", format: "cjs", target: "node20" }).code;
  const m = new Module(name, module);
  m.filename = name;
  m.require = id => {
    if (id === "next/server") return { NextResponse: { json: (body, opts) => Response.json(body, opts) } };
    if (id === "@/lib/supabase/server") return { supabaseAdmin: () => db };
    if (id === "@/lib/email/welcome-content") {
      const source = path.join(base, "src/lib/email/welcome-content.ts");
      const child = new Module(source, module);
      child._compile(transformSync(fs.readFileSync(source, "utf8"), { loader: "ts", format: "cjs", target: "node20" }).code, source);
      return child.exports;
    }
    throw Error("unexpected module: " + id);
  };
  m._compile(code, name);
  return m.exports;
}
test("email probe is authenticated, non-mutating, and strips secrets on Google redirect", async t => {
  const old = { ...process.env };
  const originalFetch = global.fetch;
  t.after(() => {
    for (const k of ["CRON_SECRET", "GOOGLE_APPS_SCRIPT_URL", "GOOGLE_APPS_SCRIPT_SECRET"]) {
      if (old[k] === undefined) delete process.env[k]; else process.env[k] = old[k];
    }
    global.fetch = originalFetch;
  });
  process.env.CRON_SECRET = "test-cron";
  process.env.GOOGLE_APPS_SCRIPT_URL = "https://script.google.com/macros/s/test/exec";
  process.env.GOOGLE_APPS_SCRIPT_SECRET = "test-google";
  const rpcCalls = [];
  const { GET } = loadRoute({ rpc: async (name) => { rpcCalls.push(name); return { data: false, error: null }; } });
  const url = "https://naxa-plus.naxa-home.workers.dev/api/cron/validite?probe=1";
  const auth = { headers: { Authorization: "Bearer test-cron" } };
  let calls = 0;
  global.fetch = async (url, init) => {
    calls++;
    if (calls === 1) {
      assert.equal(init.method, "POST");
      assert.equal(init.redirect, "manual");
      assert.deepEqual(JSON.parse(init.body), { secret: "test-google" });
      return new Response(null, { status: 302, headers: { location: "https://script.googleusercontent.com/macros/echo?test=1" } });
    }
    assert.equal(init.method, "GET");
    assert.equal(init.body, undefined);
    assert.equal(init.headers, undefined);
    return Response.json({ sent: false, error: "invalid_request" });
  };
  assert.equal((await GET(new Request(url))).status, 401);
  assert.equal(calls, 0);
  const probe = await GET(new Request(url, auth));
  assert.equal(probe.status, 200);
  assert.deepEqual(await probe.json(), { contract: "naxa-email-worker-v2", mode: "probe", ok: true, gatewayReady: true, databaseReady: true });
  assert.deepEqual(rpcCalls, ["naxa_verify_posology_cron_secret"]);
  global.fetch = async () => new Response(null, { status: 307, headers: { location: "https://example.com/" } });
  const refused = await GET(new Request(url.replace("?probe=1", ""), auth));
  assert.equal(refused.status, 503);
  assert.equal(rpcCalls.length, 1);
  global.fetch = async () => Response.json({ sent: false, error: "unauthorized" });
  assert.equal((await GET(new Request(url.replace("?probe=1", ""), auth))).status, 503);
  assert.equal(rpcCalls.length, 1);
});

test("activation and interactive welcome share one durable key and preserve legal URLs", async t => {
  const keys = ["CRON_SECRET", "GOOGLE_APPS_SCRIPT_URL", "GOOGLE_APPS_SCRIPT_SECRET", "NAXA_EMAIL_CRON_ENABLED", "NEXT_PUBLIC_SITE_URL"];
  const old = Object.fromEntries(keys.map(k => [k, process.env[k]]));
  const originalFetch = global.fetch;
  t.after(() => {
    for (const k of keys) if (old[k] === undefined) delete process.env[k]; else process.env[k] = old[k];
    global.fetch = originalFetch;
  });
  process.env.CRON_SECRET = "test-cron";
  process.env.GOOGLE_APPS_SCRIPT_URL = "https://script.google.com/macros/s/test/exec";
  process.env.GOOGLE_APPS_SCRIPT_SECRET = "test-google";
  process.env.NAXA_EMAIL_CRON_ENABLED = "true";
  process.env.NEXT_PUBLIC_SITE_URL = "https://nnaxa.vercel.app";
  const uid = "12345678-1234-1234-1234-123456789abc";
  let delivered = 0, finished = 0;
  const { GET } = loadRoute({
    auth: { admin: { getUserById: async id => {
      assert.equal(id, uid);
      return { data: { user: { id: uid, email: "fixture@example.invalid", email_confirmed_at: "2026-12-14", app_metadata: {}, user_metadata: {} } }, error: null };
    } } },
    rpc: async (name, args) => {
      if (name === "claim_notification_email_outbox") return { data: [], error: null };
      if (name === "claim_naxa_email_events") return { data: [{ outbox_id: uid, event_key: "account-activated:" + uid, event_type: "account.activated", recipient_email: "fixture@example.invalid", subject: "Activation", text_body: "Activation", attempt_count: 1 }], error: null };
      if (name === "finish_naxa_email_event") { assert.equal(args.p_success, true); finished++; return { data: true, error: null }; }
      return { data: 0, error: null };
    },
  });
  global.fetch = async (url, init) => {
    const p = JSON.parse(init.body);
    if (!p.to) return Response.json({ sent: false, error: "invalid_request" });
    assert.equal(p.idempotencyKey, "naxa-welcome-" + uid);
    assert.ok(p.html.includes("https://naxa-plus.naxa-home.workers.dev/conditions-utilisation"));
    assert.ok(!p.html.includes("vercel.app"));
    delivered++;
    return Response.json({ sent: true, alreadySent: false });
  };
  const req = new Request("https://naxa-plus.naxa-home.workers.dev/api/cron/validite", { headers: { Authorization: "Bearer test-cron" } });
  const res = await GET(req);
  assert.equal(res.status, 200);
  assert.equal(delivered, 1);
  assert.equal(finished, 1);
  process.env.NAXA_EMAIL_CRON_ENABLED = "false";
  assert.equal((await GET(req)).status, 503);
  assert.equal(delivered, 1);
});

test("canary accepts only one fixed mailbox and never accesses outbox or business RPCs", async t => {
  const keys = ["CRON_SECRET","GOOGLE_APPS_SCRIPT_URL","GOOGLE_APPS_SCRIPT_SECRET","NAXA_EMAIL_PROBE_ENABLED","NAXA_EMAIL_CRON_ENABLED","NAXA_EMAIL_CANARY_ENABLED"];
  const old = Object.fromEntries(keys.map(k => [k, process.env[k]]));
  const origFetch = global.fetch, origNow = Date.now;
  t.after(() => { for (const k of keys) if (old[k] === undefined) delete process.env[k]; else process.env[k] = old[k]; global.fetch = origFetch; Date.now = origNow; });
  Object.assign(process.env, {CRON_SECRET:"test-cron",GOOGLE_APPS_SCRIPT_URL:"https://script.google.com/macros/s/test/exec",GOOGLE_APPS_SCRIPT_SECRET:"test-google",NAXA_EMAIL_PROBE_ENABLED:"true",NAXA_EMAIL_CRON_ENABLED:"false",NAXA_EMAIL_CANARY_ENABLED:"true"});
  Date.now = () => Date.parse("2026-12-14T15:00:00Z");
  let calls = 0;
  global.fetch = async (_url, init) => {
    const p = JSON.parse(init.body);
    assert.equal(p.to,"naxa.home@gmail.com");
    assert.equal(p.idempotencyKey,"naxa-canary-20261214-cloudflare-v1");
    return Response.json({sent:true,alreadySent:++calls > 1});
  };
  const { GET } = loadRoute({rpc(){throw Error("canary must not access DB");}});
  const url = "https://naxa-plus.naxa-home.workers.dev/api/cron/validite?canary=1&to=wrong@example.invalid";
  const req = () => new Request(url,{headers:{Authorization:"Bearer test-cron"}});
  assert.equal((await GET(new Request(url))).status,401);
  process.env.NAXA_EMAIL_CANARY_ENABLED="false";
  assert.equal((await GET(req())).status,403);
  process.env.NAXA_EMAIL_CANARY_ENABLED="true";
  process.env.NAXA_EMAIL_CRON_ENABLED="true";
  assert.equal((await GET(req())).status,403);
  process.env.NAXA_EMAIL_CRON_ENABLED="false";
  assert.equal((await (await GET(req())).json()).alreadySent,false);
  assert.equal((await (await GET(req())).json()).alreadySent,true);
  Date.now = () => Date.parse("2026-12-16T00:00:00Z");
  assert.equal((await GET(req())).status,403);
  assert.equal(calls,2);
});
test("scheduler calls canary only after successful readiness and never dispatches", async t => {
  const {runEmailSchedule}=await scheduler();
  const now=Date.now; Date.now=()=>Date.parse("2026-12-14T15:00:00Z"); t.after(()=>{Date.now=now;});
  const urls=[];
  const handler={async fetch(req){const query=new URL(req.url).search; urls.push(query);
    if(query==="?probe=1")return Response.json({contract:"naxa-email-worker-v2",mode:"probe",ok:true,gatewayReady:true,databaseReady:true});
    assert.equal(query,"?canary=1"); return Response.json({contract:"naxa-email-worker-v2",mode:"canary",ok:true,accepted:true,alreadySent:false});}};
  const env={...enabled,NAXA_EMAIL_CRON_ENABLED:"false",NAXA_EMAIL_PROBE_ENABLED:"true",NAXA_EMAIL_CANARY_ENABLED:"true"};
  await runEmailSchedule(handler,event,env,{},quiet);
  assert.deepEqual(urls,["?probe=1","?canary=1"]);
  urls.length=0;
  await runEmailSchedule(handler,event,{...env,NAXA_EMAIL_CRON_ENABLED:"true"},{},quiet);
  assert.deepEqual(urls,["?probe=1"]);
});

test("direct temporary canary is scoped, authenticated, expiring and does not forward caller input", async t => {
  const {runDirectEmailCanary,CANARY_PATH}=await import("../cloudflare/email-canary.mjs");
  const now=Date.now; Date.now=()=>Date.parse("2026-12-14T15:00:00Z"); t.after(()=>{Date.now=now;});
  const token="a".repeat(64);
  const env={...enabled,NAXA_EMAIL_CRON_ENABLED:"false",NAXA_EMAIL_PROBE_ENABLED:"true",NAXA_EMAIL_CANARY_ENABLED:"true",NAXA_EMAIL_CANARY_TEST_TOKEN:token};
  let calls=0;
  const handler={async fetch(req){
    calls++; assert.equal(new URL(req.url).search,"?canary=1"); assert.equal(req.method,"GET");
    assert.equal(req.headers.get("authorization"),"Bearer test-only");
    return Response.json({contract:"naxa-email-worker-v2",mode:"canary",ok:true,accepted:true,alreadySent:true,secret:"not-returned"});
  }};
  const make=(authorization,method="POST",suffix="")=>new Request("https://naxa-plus.naxa-home.workers.dev"+CANARY_PATH+suffix,{method,headers:{authorization}});
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+"b".repeat(64)),env,{})).status,401);
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+token,"GET"),env,{})).status,404);
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+token,"POST","?to=bad"),env,{})).status,404);
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+token),{...env,NAXA_EMAIL_CRON_ENABLED:"true"},{})).status,403);
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+token),{...env,NAXA_EMAIL_CANARY_TEST_TOKEN:undefined},{})).status,401);
  assert.deepEqual(await (await runDirectEmailCanary(handler,make("Bearer "+token),env,{})).json(),{ok:true,accepted:true,alreadySent:true,upstreamStatus:200});
  Date.now=()=>Date.parse("2026-12-16T00:00:00Z");
  assert.equal((await runDirectEmailCanary(handler,make("Bearer "+token),env,{})).status,403);
  assert.equal(calls,1);
});

test("Android welcome uses only the server-verified, recently confirmed identity and shared durable key", async t => {
  const name=path.join(base,"src/lib/email/queue-welcome.ts");
  const m=new Module(name,module);m.filename=name;
  const calls=[];
  m.require=id=>{if(id==="@/lib/supabase/server")return {supabaseAdmin:()=>({rpc:async(name,args)=>{calls.push({name,args});return {error:null};}})};throw Error("unexpected module: "+id);};
  m._compile(transformSync(fs.readFileSync(name,"utf8"),{loader:"ts",format:"cjs",target:"node20"}).code,name);
  const {queueConfirmedWelcome}=m.exports;
  const user={id:"12345678-1234-1234-1234-123456789abc",email:"fixture@example.invalid",email_confirmed_at:new Date().toISOString(),app_metadata:{}};
  assert.equal(await queueConfirmedWelcome({...user,email_confirmed_at:null}),false);
  assert.equal(await queueConfirmedWelcome({...user,email_confirmed_at:"2020-01-01T00:00:00Z"}),false);
  assert.equal(await queueConfirmedWelcome({...user,app_metadata:{naxa_welcome_email_sent_at:"2026-12-14"}}),false);
  assert.equal(await queueConfirmedWelcome(user),true);
  assert.equal(await queueConfirmedWelcome(user),true);
  assert.equal(calls.length,2);
  assert.equal(calls[0].name,"enqueue_naxa_email_event");
  assert.deepEqual(calls[0],calls[1]);
  assert.equal(calls[0].args.p_event_key,"account-activated:"+user.id);
  assert.equal(calls[0].args.p_recipient_email,user.email);
  assert.equal(calls[0].args.p_recipient_user_id,user.id);
  const session=fs.readFileSync(path.join(base,"src/app/api/v1/auth/session/route.ts"),"utf8");
  const complete=fs.readFileSync(path.join(base,"src/app/api/auth/complete-signup/route.ts"),"utf8");
  assert.match(session,/if \(profile\.age_verified === true\) await queueConfirmedWelcome\(auth\.user\)/);
  assert.ok(session.indexOf("authenticateSupabaseBearer(request)")<session.indexOf("await queueConfirmedWelcome(auth.user)"));
  assert.ok(complete.indexOf("admin.auth.getUser(accessToken)")<complete.indexOf("await queueConfirmedWelcome(user)"));
  const native=fs.readFileSync(path.join(base,"android/app/src/main/java/cm/naxa/app/AuthRepository.kt"),"utf8");
  const manifest=fs.readFileSync(path.join(base,"android/app/src/main/AndroidManifest.xml"),"utf8");
  const ops=fs.readFileSync(path.join(base,"android/app/src/main/java/cm/naxa/app/NativeOperations.kt"),"utf8");
  assert.match(native,/\/api\/v1\/auth\/session/);
  assert.match(native,/\/api\/auth\/complete-signup/);
  assert.match(manifest,/\/invitation\/personnel-examen/);
  assert.match(manifest,/\/invitation\/livreur/);
  assert.match(ops,/exam_accept_staff_invite/);
  assert.match(ops,/naxa_accept_livreur_invite/);
  const gradle=fs.readFileSync(path.join(base,"android/app/build.gradle.kts"),"utf8");
  assert.match(gradle,/https:\/\/naxa-plus\.naxa-home\.workers\.dev/);
});

test("native signup confirmation rejects invalid codes and queues only the verified Auth identity", async () => {
  const name=path.join(base,"src/app/api/auth/signup-otp/verify/route.ts");
  const user={id:"12345678-1234-4123-8123-123456789abc",email:"fixture@example.invalid",email_confirmed_at:new Date().toISOString()};
  let verified=0, calls=[], result={session:{user}};
  const m=new Module(name,module);m.filename=name;
  m.require=id=>{
    if(id==="next/server")return {NextResponse:Response};
    if(id==="@/lib/supabase/server")return {supabaseAdmin:()=>({auth:{admin:{listUsers:async()=>({data:{users:[user]},error:null})}}}),supabaseServer:()=>({auth:{verifyOtp:async args=>{verified++;assert.equal(args.type,"email");assert.equal(args.email,user.email);return {data:result,error:null}}}})};
    if(id==="@/lib/email/queue-welcome")return {queueConfirmedWelcome:async u=>{calls.push(u);return true}};
    throw Error("unexpected module: "+id);
  };
  m._compile(transformSync(fs.readFileSync(name,"utf8"),{loader:"ts",format:"cjs",target:"node20"}).code,name);
  const post=token=>m.exports.POST(new Request("https://naxa-plus.naxa-home.workers.dev/api/auth/signup-otp/verify",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify({email:user.email,token})}));
  assert.equal((await post("not-a-code")).status,400);
  assert.equal(verified,0);
  result={session:null}; assert.equal((await post("123456")).status,400);
  assert.equal(calls.length,0);
  result={session:{user}}; assert.equal((await post("123456")).status,200);
  assert.deepEqual(calls,[user]);
  const flow=fs.readFileSync(path.join(base,"android/app/src/main/java/cm/naxa/app/NativeAccountFlow.kt"),"utf8");
  assert.match(flow,/signup-otp\/verify/); assert.match(flow,/auth\.completeRegistration\(details, password\)/);
});
test("invitation email HTTPS links have a fixed native handoff and same-origin fallback", () => {
  const name=path.join(base,"src/lib/email/native-invitation-link.ts");
  const m=new Module(name,module);m.filename=name;
  m._compile(transformSync(fs.readFileSync(name,"utf8"),{loader:"ts",format:"cjs",target:"node20"}).code,name);
  const token="f21d9ad2-9c94-48ed-96bf-27cdb7891788";
  for(const kind of ["livreur","personnel-examen"]){
    const pathPart="/invitation/"+kind+"?token="+token;
    const actual=m.exports.nativeInvitationLink(kind,token);
    assert.equal(actual,"intent://naxa-plus.naxa-home.workers.dev"+pathPart+"#Intent;scheme=https;package=cm.naxa.app;S.browser_fallback_url="+encodeURIComponent("https://naxa-plus.naxa-home.workers.dev"+pathPart)+";end");
    assert.equal(m.exports.nativeInvitationLink(kind,"invalid;package=other"),null);
  }
  assert.equal(m.exports.nativeInvitationLink("https://evil.invalid",token),null);
  const exam=fs.readFileSync(path.join(base,"src/app/invitation/personnel-examen/page.tsx"),"utf8");
  assert.match(exam,/await searchParams/);
});
