"use strict";
const assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path");
const {createClient}=require("@supabase/supabase-js"),{createServerClient}=require("@supabase/ssr"),{chromium}=require("playwright");
const REF="pwfftcsjyeibxxqhwysw",SUPABASE_URL="https://"+REF+".supabase.co";
const BASE=(process.env.NAXA_E2E_WEB_BASE_URL||"http://127.0.0.1:3000").replace(/\/+$/,"");
const STATE=process.env.NAXA_SUPPORT_E2E_STATE_FILE||"/tmp/naxa-support-native-android-e2e.json";
const ANON=process.env.NAXA_STORAGE_E2E_ANON_KEY,ADMIN_KEY=process.env.NAXA_STORAGE_E2E_ADMIN_KEY;
const required=(v,n)=>{if(!v)throw Error("Variable manquante : "+n);return v;};
function adminClient(){
 const configured=required(process.env.NAXA_STORAGE_E2E_URL,"NAXA_STORAGE_E2E_URL");
 assert.equal(new globalThis.URL(configured).origin,SUPABASE_URL,"Replay uniquement.");
 return createClient(SUPABASE_URL,required(ADMIN_KEY,"NAXA_STORAGE_E2E_ADMIN_KEY"),{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}});
}
async function sessionFor(username,role){
 const admin=adminClient(),p=await admin.from("profiles").select("id,role,actif").eq("username",username).single();
 if(p.error)throw p.error;assert.equal(p.data.role,role);assert.equal(p.data.actif,true);
 const u=await admin.auth.admin.getUserById(p.data.id);if(u.error)throw u.error;
 assert.ok(u.data.user.email&&u.data.user.email_confirmed_at);
 const link=await admin.auth.admin.generateLink({type:"magiclink",email:u.data.user.email});if(link.error)throw link.error;
 const jar=new Map(),ssr=createServerClient(SUPABASE_URL,required(ANON,"NAXA_STORAGE_E2E_ANON_KEY"),{
  cookies:{getAll:()=>[...jar.values()].map(({name,value})=>({name,value})),setAll:cs=>cs.forEach(c=>jar.set(c.name,c))}
 });
 const verify=await ssr.auth.verifyOtp({token_hash:link.data.properties.hashed_token,type:"magiclink"});if(verify.error)throw verify.error;
 assert.ok(verify.data.session?.access_token&&verify.data.session?.refresh_token);
 return {profile:p.data,access:verify.data.session.access_token,refresh:verify.data.session.refresh_token,cookies:[...jar.values()]};
}
async function contextFor(browser,session){
 const ctx=await browser.newContext({viewport:{width:1365,height:920}});
 await ctx.grantPermissions(["microphone"],{origin:BASE});
 if(session)await ctx.addCookies(session.cookies.map(c=>({name:c.name,value:c.value,domain:new URL(BASE).hostname,path:"/",httpOnly:!!c.options?.httpOnly,secure:false,sameSite:"Lax"})));
 await ctx.addCookies([{name:"naxa-age-status-v2",value:"adult",domain:new URL(BASE).hostname,path:"/",httpOnly:false,secure:false,sameSite:"Lax"}]);
 await ctx.addInitScript(()=>{
  try{localStorage.setItem("naxa-age-declaration-v1",JSON.stringify({confirmed:true,at:Date.now()}));}catch{}
  const peers=[],Native=window.RTCPeerConnection;
  Object.defineProperty(window,"__naxaE2EPeerConnections",{value:peers,configurable:false});
  window.RTCPeerConnection=class extends Native{constructor(config,...args){super({...config,iceTransportPolicy:"relay"},...args);peers.push(this);}};
 });
 return ctx;
}
const save=s=>fs.writeFileSync(STATE,JSON.stringify(s),{mode:0o600});
const load=()=>fs.existsSync(STATE)?JSON.parse(fs.readFileSync(STATE,"utf8")):null;
async function prepare(){
 // Reuse the successful BULK02 disposable Patient onboarding pattern.
 // Never share the requester with other suites or touch an existing Patient.
 const admin=adminClient(),crypto=require("node:crypto");
 const tag=String(process.env.GITHUB_RUN_ID||Date.now()).slice(-8)+crypto.randomBytes(4).toString("hex"),subject="NAXA Android Support "+tag;
 const email="naxa-support-"+crypto.randomUUID()+"@example.invalid",password=crypto.randomUUID()+"Aa!9";
 const created=await admin.auth.admin.createUser({email,password,email_confirm:true,user_metadata:{username:"lab"+crypto.randomUUID().replaceAll("-","").slice(0,20),first_name:"Recette",last_name:"Support",phone:"+237000000000",phone_country:"CM",date_of_birth:"1990-01-01",consent_accepted:true,naxa_storage_e2e:true}});
 if(created.error)throw Error("Support synthetic Patient creation failed");
 const requesterId=created.data.user?.id;assert.ok(requesterId);
 const state={tag,subject,requesterId,requesterEmail:email,ticketId:null,agent:null,callId:null};save(state);
 const client=createClient(SUPABASE_URL,required(ANON,"NAXA_STORAGE_E2E_ANON_KEY"),{auth:{persistSession:false,autoRefreshToken:false,detectSessionInUrl:false}});
 const signed=await client.auth.signInWithPassword({email,password});if(signed.error)throw Error("Support synthetic Patient login failed");
 const session=signed.data.session;assert.ok(session?.access_token&&session?.refresh_token);
 assert.equal(signed.data.user?.id,requesterId);
 state.access=session.access_token;state.refresh=session.refresh_token;save(state);
 // Prove the very same native session endpoint and business scope before Android.
 const check=await fetch(BASE+"/api/v1/auth/session",{headers:{Authorization:"Bearer "+state.access},redirect:"error",cache:"no-store",signal:AbortSignal.timeout(30000)});
 if(check.status!==200)throw Error("Support native session preflight HTTP "+check.status);
 const payload=await check.json();
 assert.ok(payload.ok===true&&payload.user?.id===requesterId&&payload.profile?.activeWorkspace==="client"&&payload.profile?.activeRole==="client"&&payload.profile?.ageVerified===true,"Support native Client context not verified");
 console.log("SUPPORT_DISPOSABLE_CLIENT_SESSION_PASS");
 const ticket=await client.rpc("open_naxa_support_ticket",{p_categorie:"technique",p_sujet:subject,p_message:"Recette E2E Android native et partage MediaProjection."});
 if(ticket.error)throw Error("Support synthetic ticket creation failed");
 const ticketRow=Array.isArray(ticket.data)?ticket.data[0]:ticket.data;assert.ok(ticketRow?.ticket_id);
 state.ticketId=String(ticketRow.ticket_id);save(state);
 const adminSession=await sessionFor("e2e_admin_261104","admin");
 let browser;
 try{
  browser=await chromium.launch({headless:true,args:["--no-sandbox"]});
  const ctx=await contextFor(browser,adminSession);
  try{
   const page=await ctx.newPage();await page.goto(BASE+"/admin/support-agents",{waitUntil:"domcontentloaded"});
   await page.getByRole("heading",{name:"Agents du service client"}).waitFor({timeout:30000});
   const username="e2eandroid"+tag;
   const r=await page.evaluate(async p=>{
    const response=await fetch("/api/admin/support-agents",{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(p)});
    return {status:response.status,data:await response.json()};
   },{username,email:"naxa-android-agent-"+tag+"@example.com",first_name:"E2E",last_name:"AndroidAgent",date_of_birth:"1990-01-01",permissions:["queue_view","ticket_view_assigned","ticket_reply","ticket_internal_note","audio_call"]});
   assert.equal(r.status,201,JSON.stringify(r.data));state.agent={id:r.data.agent.user_id,username,password:r.data.temporary_password};save(state);
  }finally{await ctx.close();}
 }finally{if(browser)await browser.close();}
 if(process.env.GITHUB_ENV){
  for(const [key,value] of Object.entries({NAXA_SUPPORT_E2E_ACCESS_TOKEN:state.access,NAXA_SUPPORT_E2E_REFRESH_TOKEN:state.refresh,NAXA_SUPPORT_E2E_SUBJECT:state.subject,NAXA_SUPPORT_E2E_REQUESTER_ID:state.requesterId})){
   if(key.endsWith("TOKEN"))process.stdout.write("::add-mask::"+value+"\n");
   fs.appendFileSync(process.env.GITHUB_ENV,key+"="+String(value).replace(/[\r\n]/g,"")+"\n");
  }
 }
 console.log("PASS — Client authentifié, ticket "+state.ticketId+" et Agent Replay temporaire créés.");
}
async function loginAgent(browser,agent){
 const ctx=await contextFor(browser,null),page=await ctx.newPage();
 await page.goto(BASE+"/connexion",{waitUntil:"domcontentloaded"});
 const usernameField=page.getByLabel("Nom d'utilisateur",{exact:true});
 const ageButton=page.getByRole("button",{name:"J’ai 18 ans ou plus",exact:true});
 await usernameField.or(ageButton).first().waitFor({state:"visible",timeout:30000});
 if(await ageButton.isVisible())await ageButton.click();
 await usernameField.fill(agent.username);
 await page.getByLabel("Mot de passe",{exact:true}).fill(agent.password);
 await page.getByRole("button",{name:"Connexion",exact:true}).click();
 await page.waitForURL(u=>u.pathname==="/activation-agent",{timeout:30000});
 const password="NaxaAndroid"+String(Date.now()).slice(-6)+"!";
 await page.getByLabel("Nouveau mot de passe").fill(password);await page.getByLabel("Confirmer le mot de passe").fill(password);
 await page.getByRole("checkbox").check();await page.getByRole("button",{name:"Sécuriser mon compte"}).click();
 await page.waitForURL(u=>u.pathname==="/equipe-support",{timeout:30000});
 await page.getByRole("heading",{name:"Tableau de bord support"}).waitFor({timeout:30000});
 const response=page.waitForResponse(r=>r.url().endsWith("/api/support-agent/presence")&&r.request().method()==="PATCH",{timeout:15000});
 await page.getByRole("button",{name:"Me rendre disponible"}).click();assert.equal((await response).status(),200);
 const presence=await adminClient().from("support_agents").select("status,presence").eq("user_id",agent.id).single();if(presence.error)throw presence.error;
 assert.equal(presence.data.status,"active");assert.equal(presence.data.presence,"available");
 return {context:ctx,page};
}
async function waitCall(admin,ticketId){
 const until=Date.now()+300000;let last=null;
 while(Date.now()<until){
  const r=await admin.from("support_calls").select("id,requester_user_id,agent_user_id,status").eq("ticket_id",ticketId).order("created_at",{ascending:false}).limit(1).maybeSingle();
  if(r.error)throw r.error;last=r.data;if(last?.status==="ringing"||last?.status==="queued")return last;await new Promise(resolve=>setTimeout(resolve,500));
 }
 throw Error("L’appel Android n’est pas arrivé pour acceptation : "+JSON.stringify(last));
}
async function waitHeartbeats(admin,callId){
 const until=Date.now()+60000;let last=null;
 while(Date.now()<until){
  const r=await admin.from("support_calls").select("requester_heartbeat_at,agent_heartbeat_at").eq("id",callId).single();
  if(r.error)throw r.error;last=r.data;if(last.requester_heartbeat_at&&last.agent_heartbeat_at)return last;await new Promise(resolve=>setTimeout(resolve,500));
 }
 throw Error("Heartbeats incomplets : "+JSON.stringify(last));
}
const {waitForEvidence,audioValid,videoValid}=require("./naxa-media-evidence.cjs");
async function proveAudio(page){
 return waitForEvidence(()=>page.evaluate(async()=>{
  const pc=window.__naxaE2EPeerConnections.at(-1);if(!pc||pc.connectionState!=="connected")return null;
  const rows=Array.from((await pc.getStats()).values()),audio=s=>s.kind==="audio"||s.mediaType==="audio";
  if(pc!==window.__naxaE2EPeerConnections.at(-1))return null;
  return {connection:pc.connectionState,inbound:rows.filter(s=>s.type==="inbound-rtp"&&audio(s)).reduce((n,s)=>n+(s.packetsReceived||0),0),outbound:rows.filter(s=>s.type==="outbound-rtp"&&audio(s)).reduce((n,s)=>n+(s.packetsSent||0),0)};
 }),audioValid,{label:"audio RTP"});
}
async function proveVideo(page){
 await page.getByLabel("Écran partagé par le demandeur").waitFor({state:"visible",timeout:45000});
 return waitForEvidence(()=>page.evaluate(async()=>{
  const v=document.querySelector('video[aria-label="Écran partagé par le demandeur"]'),pc=window.__naxaE2EPeerConnections.at(-1);
  if(!v||!pc||pc.connectionState!=="connected"||v.readyState<2)return null;
  const rows=Array.from((await pc.getStats()).values()).filter(s=>s.type==="inbound-rtp"&&(s.kind==="video"||s.mediaType==="video"));
  if(pc!==window.__naxaE2EPeerConnections.at(-1)||v!==document.querySelector('video[aria-label="Écran partagé par le demandeur"]'))return null;
  return {connection:pc.connectionState,ready:v.isConnected&&v.readyState>=2,width:v.videoWidth,height:v.videoHeight,packets:rows.reduce((n,s)=>n+(s.packetsReceived||0),0),bytes:rows.reduce((n,s)=>n+(s.bytesReceived||0),0),frames:rows.reduce((n,s)=>n+(s.framesDecoded||0),0)};
 }),videoValid,{label:"video RTP"});
}
async function mediaDiagnostic(page){
 if(!page||page.isClosed())return;
 let timer;
 try{
  const evidence=await Promise.race([page.evaluate(async()=>{
   const pc=window.__naxaE2EPeerConnections?.at(-1);if(!pc)return {peer:false};
   const v=document.querySelector('video[aria-label="Écran partagé par le demandeur"]');
   const rows=Array.from((await pc.getStats()).values());
   return {connection:pc.connectionState,ice:pc.iceConnectionState,signaling:pc.signalingState,localDescription:pc.localDescription?.type||null,remoteDescription:pc.remoteDescription?.type||null,video:v?{width:v.videoWidth,height:v.videoHeight,readyState:v.readyState}:null,rtp:rows.filter(s=>s.type==="inbound-rtp"||s.type==="outbound-rtp").map(s=>({type:s.type,kind:s.kind||s.mediaType,received:s.packetsReceived||0,sent:s.packetsSent||0,bytes:s.bytesReceived||0,frames:s.framesDecoded||0}))};
  }),new Promise((_,reject)=>{timer=setTimeout(()=>reject(Error("diagnostic timeout")),5000);})]);
  console.log("SUPPORT_AGENT_MEDIA_DIAG "+JSON.stringify(evidence));
 }catch{console.log("SUPPORT_AGENT_MEDIA_DIAG_UNAVAILABLE");}finally{clearTimeout(timer);}
}
async function runAgent(){
 const state=load();if(!state?.agent)throw Error("État de recette/Agent absent.");const admin=adminClient();let browser,agentCtx,page;
 try{
  browser=await chromium.launch({headless:true,args:["--no-sandbox","--use-fake-device-for-media-stream","--use-fake-ui-for-media-stream","--autoplay-policy=no-user-gesture-required"]});
  const agent=await loginAgent(browser,state.agent);agentCtx=agent.context;page=agent.page;
  const card=page.locator("article").filter({hasText:state.subject}).first();
  await card.waitFor({state:"visible",timeout:30000});await card.getByRole("button",{name:"Prendre ce dossier"}).click();
  await card.getByRole("link",{name:"Ouvrir le dossier"}).waitFor({timeout:20000});
  console.log("AGENT READY — ticket pris par l’Agent "+state.agent.id);
  const call=await waitCall(admin,state.ticketId);
  assert.equal(call.requester_user_id,state.requesterId);
  if(call.status==="ringing")assert.equal(call.agent_user_id,state.agent.id);
  else assert.equal(call.agent_user_id,null);
  console.log("SUPPORT_CALL_ROUTED "+call.status);
  state.callId=call.id;save(state);
  const accept=page.locator("article").filter({has:page.getByRole("heading",{name:state.subject,exact:true})}).getByRole("button",{name:"Accepter l’appel",exact:true});
  await accept.waitFor({timeout:45000});
  await accept.click();
  await page.waitForURL(u=>u.pathname==="/equipe-support/dossiers/"+state.ticketId&&u.searchParams.get("callId")===call.id,{timeout:30000});
  const accepted=await admin.from("support_calls").select("status,agent_user_id,requester_user_id").eq("id",call.id).single();
  if(accepted.error)throw Error("Support acceptance verification failed");
  assert.equal(accepted.data.status,"accepted");assert.equal(accepted.data.agent_user_id,state.agent.id);assert.equal(accepted.data.requester_user_id,state.requesterId);
  console.log("SUPPORT_CALL_ACCEPTED");
  await page.getByText("Canal sécurisé connecté",{exact:true}).waitFor({timeout:45000});
  console.log("SUPPORT_AGENT_SECURE_CHANNEL_READY");
  const [heartbeat,audio]=await Promise.all([waitHeartbeats(admin,call.id),proveAudio(page)]);
  assert.ok(audioValid(audio));console.log("PASS — audio Android ↔ Agent RTP : "+JSON.stringify(audio));
  const video=await proveVideo(page);assert.ok(videoValid(video));
  console.log("PASS — MediaProjection Android ↔ Agent : "+JSON.stringify(video));
  const until=Date.now()+45000;let status=null;
  while(Date.now()<until){const r=await admin.from("support_calls").select("status").eq("id",call.id).single();if(r.error)throw r.error;status=r.data.status;if(status==="completed")break;await new Promise(resolve=>setTimeout(resolve,500));}
  assert.equal(status,"completed","L’appel doit être raccroché par le Client Android.");
  const events=await admin.from("support_call_events").select("actor_user_id,event_code").eq("call_id",call.id);if(events.error)throw events.error;
  assert.ok(events.data.some(e=>e.actor_user_id===state.requesterId&&e.event_code==="screen_share_started"));
  assert.ok(events.data.some(e=>e.actor_user_id===state.requesterId&&e.event_code==="screen_share_stopped"));
  assert.ok(heartbeat.requester_heartbeat_at&&heartbeat.agent_heartbeat_at);
  console.log("PASS GLOBAL — audio/vidéo natifs, arrêt explicite, raccrochage, heartbeat et audit Replay.");
 }catch(error){await mediaDiagnostic(page);throw error;}
 finally{if(agentCtx)await agentCtx.close().catch(()=>{});if(browser)await browser.close().catch(()=>{});}
}
async function diagnose(){
 const state=load();if(!state?.ticketId){console.log("SUPPORT_DIAG_NO_TICKET");return;}
 const admin=adminClient(),rows=await admin.from("support_calls").select("id,status,agent_user_id,requester_user_id").eq("ticket_id",state.ticketId).eq("requester_user_id",state.requesterId);
 if(rows.error)throw Error("Support diagnostic query failed");
 if(!rows.data.length){console.log("SUPPORT_DIAG_NO_CALL");return;}
 for(const row of rows.data){
  const events=await admin.from("support_call_events").select("event_code").eq("call_id",row.id);
  if(events.error)throw Error("Support diagnostic events unavailable");
  const known=new Set(["call_requested","call_routed","call_accepted","call_ended","call_cancelled","call_declined","call_completed","call_failed","call_missed","screen_share_started","screen_share_stopped"]);
  console.log("SUPPORT_DIAG "+JSON.stringify({status:row.status,assignedToFixture:row.agent_user_id===state.agent?.id,events:events.data.map(e=>e.event_code).filter(e=>known.has(e))}));
 }
}
async function cleanup(){
 const state=load();if(!state){console.log("CLEANUP — aucune fixture.");return;}const admin=adminClient();
 if(state.callId){
  const call=await admin.from("support_calls").select("status").eq("id",state.callId).maybeSingle();if(call.error)throw call.error;
  if(call.data&&["queued","ringing"].includes(call.data.status)){const r=await admin.rpc("naxa_support_call_transition",{p_actor_user_id:state.requesterId,p_call_id:state.callId,p_action:"cancel"});if(r.error)throw r.error;}
  else if(call.data?.status==="accepted"){const r=await admin.rpc("naxa_support_call_transition",{p_actor_user_id:state.requesterId,p_call_id:state.callId,p_action:"end"});if(r.error)throw r.error;}
 }
 if(state.ticketId){
  for(const r of [await admin.from("notifications").delete().eq("related_entity_id",state.ticketId),await admin.from("messages_support").delete().eq("ticket_id",state.ticketId),await admin.from("tickets_support").delete().eq("id",state.ticketId)])if(r.error)throw r.error;
 }
 if(state.agent?.id){
  const d=await admin.auth.admin.deleteUser(state.agent.id);if(d.error&&!/not found|does not exist/i.test(d.error.message||""))throw d.error;
  const remaining=await admin.from("support_agents").select("user_id").eq("user_id",state.agent.id);if(remaining.error)throw remaining.error;assert.equal((remaining.data||[]).length,0);
 }
 if(state.requesterEmail){
  assert.match(state.requesterEmail,/^naxa-support-[0-9a-f-]{36}@example\.invalid$/);
  const u=await admin.auth.admin.getUserById(state.requesterId);if(u.error)throw Error("Support fixture identity check failed");
  assert.equal(u.data.user.email,state.requesterEmail,"Refusing to delete unrelated Patient");
  const prefs=await admin.from("client_preferences").delete().eq("user_id",state.requesterId);if(prefs.error)throw Error("Support fixture preferences cleanup failed");
  const d=await admin.auth.admin.deleteUser(state.requesterId);if(d.error)throw Error("Support fixture Patient cleanup failed");
  console.log("SUPPORT_DISPOSABLE_CLIENT_CLEANUP_PASS");
 }
 fs.unlinkSync(STATE);console.log("CLEANUP PASS — ticket et Agent temporaire supprimés de Replay.");
}
const mode=process.argv[2]||"--prepare",actions={"--prepare":prepare,"--agent":runAgent,"--cleanup":cleanup,"--diagnose":diagnose};
if(!actions[mode])throw Error("Mode invalide : "+mode);
actions[mode]().catch(e=>{console.error("NAXA NATIVE SUPPORT ANDROID E2E FAIL — "+(e.stack||e.message));process.exitCode=1;});
