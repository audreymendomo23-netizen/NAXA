"use strict";
const fs=require("node:fs");
const {execFileSync}=require("node:child_process");
const PROJECT="pwfftcsjyeibxxqhwysw";
const projectUrl="https://"+PROJECT+".supabase.co";
const endpoint="https://api.supabase.com/v1/projects/"+PROJECT+"/database/query";
const token=process.env.NAXA_REPLAY_AUTH_MANAGEMENT_TOKEN;
const db=process.env.NAXA_REPLAY_DATABASE_URL;
if(process.env.NAXA_STORAGE_E2E_URL!==projectUrl)throw Error("Wrong target: Replay only");
const missingColumns=`
  select e.rel,e.col from (values
  ('profiles','id'),('profiles','actif'),('profiles','role'),('profiles','first_name'),('profiles','last_name'),('profiles','username'),('profiles','pharmacie_id'),
  ('pharmacies','id'),('pharmacies','nom'),('pharmacies','actif'),('pharmacies','visible_recherche'),('pharmacies','archivee_le'),
  ('promoteur_pharmacies','promoteur_id'),('promoteur_pharmacies','pharmacie_id'),('promoteur_pharmacies','actif'),
  ('promoteur_suspensions_disciplinaires','id'),('promoteur_suspensions_disciplinaires','promoteur_id'),('promoteur_suspensions_disciplinaires','motif'),('promoteur_suspensions_disciplinaires','observations'),('promoteur_suspensions_disciplinaires','statut'),('promoteur_suspensions_disciplinaires','suspendu_par'),('promoteur_suspensions_disciplinaires','perimetre_avant'),('promoteur_suspensions_disciplinaires','perimetre_apres'),('promoteur_suspensions_disciplinaires','leve_par'),('promoteur_suspensions_disciplinaires','leve_le'),('promoteur_suspensions_disciplinaires','motif_levee'),('promoteur_suspensions_disciplinaires','updated_at'),
  ('promoteur_suspensions_disciplinaires_audit','suspension_id'),('promoteur_suspensions_disciplinaires_audit','promoteur_id'),('promoteur_suspensions_disciplinaires_audit','action'),('promoteur_suspensions_disciplinaires_audit','acteur_id'),('promoteur_suspensions_disciplinaires_audit','avant'),('promoteur_suspensions_disciplinaires_audit','apres'),('promoteur_suspensions_disciplinaires_audit','detail'),
  ('notifications','user_id'),('notifications','type'),('notifications','titre'),('notifications','corps'),
  ('journal_admin','admin_profile_id'),('journal_admin','action'),('journal_admin','cible_type'),('journal_admin','cible_id'),('journal_admin','motif'),('journal_admin','detail')
  ) e(rel,col) where not exists(select 1 from information_schema.columns c where c.table_schema='public' and c.table_name=e.rel and c.column_name=e.col)`;
const catalog=`select
  to_regprocedure('public.admin_suspendre_promoteur_disciplinaire(uuid,text)') is not null as suspend_present,
  to_regprocedure('public.admin_lever_suspension_promoteur(uuid,text)') is not null as lift_present,
  (select count(*)::int from pg_catalog.pg_proc p join pg_catalog.pg_namespace n on n.oid=p.pronamespace where n.nspname='public' and p.proname in ('admin_suspendre_promoteur_disciplinaire','admin_lever_suspension_promoteur')) as named_count,
  (select count(*)::int from (${missingColumns}) c) as missing_columns,
  (select count(*)::int from pg_catalog.pg_class c join pg_catalog.pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname in ('promoteur_suspensions_disciplinaires','promoteur_suspensions_disciplinaires_audit','reservation_suspension_disciplinaire_audit') and c.relrowsecurity and not pg_catalog.has_table_privilege('authenticated',c.oid,'INSERT,UPDATE,DELETE') and not pg_catalog.has_table_privilege('anon',c.oid,'INSERT,UPDATE,DELETE')) as protected_tables,
  exists(select 1 from pg_catalog.pg_trigger t join pg_catalog.pg_class c on c.oid=t.tgrelid join pg_catalog.pg_namespace n on n.oid=c.relnamespace where n.nspname='public' and c.relname='promoteur_suspensions_disciplinaires' and t.tgname='naxa_suspension_disciplinaire_annuler_reservations' and not t.tgisinternal and t.tgenabled in ('O','A')) as cancellation_trigger,
  exists(select 1 from pg_catalog.pg_indexes where schemaname='public' and tablename='promoteur_suspensions_disciplinaires' and indexname='promoteur_suspension_unique_active' and indexdef like 'CREATE UNIQUE INDEX%') as unique_guard,
  to_regprocedure('private.naxa_pharmacie_sous_suspension(uuid)') is not null as pharmacy_guard,
  to_regprocedure('private.naxa_promoteur_sous_suspension(uuid)') is not null as owner_guard,
  to_regprocedure('public.marketplace_pharmacies_disciplinairement_autorisees(uuid[])') is not null as marketplace_guard`;
async function management(query,readOnly){
  const url=readOnly?endpoint+"/read-only":endpoint;
  const r=await fetch(url,{method:"POST",redirect:"error",headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},body:JSON.stringify({query,...(readOnly?{}:{read_only:false})})});
  if(!r.ok)throw Error("Management SQL HTTP "+r.status);
  return r.json();
}
function psql(query,readOnly){
 const u=new URL(db);
 const direct=u.hostname==="db."+PROJECT+".supabase.co"&&decodeURIComponent(u.username)==="postgres";
 const pooled=u.hostname.endsWith(".pooler.supabase.com")&&decodeURIComponent(u.username)==="postgres."+PROJECT&&(!u.port||u.port==="5432");
 if(!["postgres:","postgresql:"].includes(u.protocol)||!(direct||pooled)||u.pathname!=="/postgres"||!u.password||u.searchParams.get("sslmode")==="disable")throw Error("Dedicated Replay SQL URI rejected");
 // Do not print URI, SQL errors or arbitrary response text.
 u.searchParams.set("sslmode","require");
 const statement=readOnly?"begin read only; select row_to_json(x) from ("+query+") x; rollback;":query;
 const out=execFileSync("psql",[u.toString(),"-X","-qAt","-v","ON_ERROR_STOP=1"],{input:statement,encoding:"utf8",stdio:["pipe","pipe","pipe"],timeout:45000});
 return readOnly?[JSON.parse(out.trim())]:[];
}
function valid(row){return row&&typeof row.suspend_present==="boolean"&&typeof row.lift_present==="boolean"&&Number.isInteger(row.named_count)&&Number.isInteger(row.missing_columns)&&Number.isInteger(row.protected_tables)&&typeof row.cancellation_trigger==="boolean"&&typeof row.unique_guard==="boolean"&&typeof row.pharmacy_guard==="boolean"&&typeof row.owner_guard==="boolean"&&typeof row.marketplace_guard==="boolean";}
function safe(row){return row.missing_columns===0&&row.protected_tables===3&&row.cancellation_trigger&&row.unique_guard&&row.pharmacy_guard&&row.owner_guard&&row.marketplace_guard;}
function log(row){console.log("SM01_REPLAY_CATALOG "+JSON.stringify(Object.fromEntries(["suspend_present","lift_present","named_count","missing_columns","protected_tables","cancellation_trigger","unique_guard","pharmacy_guard","owner_guard","marketplace_guard"].map(k=>[k,row[k]]))));}
async function main(){
 let read,write,rows;
 if(token){
  try{rows=await management(catalog,true);read=q=>management(q,true);write=q=>management(q,false);console.log("SM01_REPLAY_ACCESS MANAGEMENT_READ_OK");}
  catch(e){console.log("SM01_REPLAY_ACCESS "+(/^Management SQL HTTP \d+$/.test(e.message)?e.message:"MANAGEMENT_UNAVAILABLE"));}
 }else console.log("SM01_REPLAY_ACCESS MANAGEMENT_TOKEN_ABSENT");
 if(!read&&db){try{rows=psql(catalog,true);read=q=>psql(q,true);write=q=>psql(q,false);console.log("SM01_REPLAY_ACCESS DEDICATED_SQL_READ_OK");}catch{console.log("SM01_REPLAY_ACCESS DEDICATED_SQL_UNAVAILABLE");}}
 if(!read){console.error("SM01_REPLAY_BLOCKED_NO_AUTHORIZED_SQL");process.exitCode=1;return;}
 if(!Array.isArray(rows)||rows.length!==1||!valid(rows[0]))throw Error("Unexpected catalog shape");
 const before=rows[0];log(before);
 if(before.suspend_present&&before.lift_present&&before.named_count===2){
  if(!safe(before))throw Error("RPC present but dependency guards not proven; no change");
  await write("notify pgrst, 'reload schema';");
  console.log("SM01_REPLAY_SCHEMA_RELOAD_REQUESTED");
  return;
 }
 if(!safe(before)||before.named_count!==Number(before.suspend_present)+Number(before.lift_present))throw Error("Dependencies or conflicting overloads not proven; no remote mutation");
 const src=fs.readFileSync("supabase/migrations/20261027020000_promoteur_suspension_disciplinaire.sql","utf8");
 const names=[["admin_suspendre_promoteur_disciplinaire","suspend_present","uuid,text"],["admin_lever_suspension_promoteur","lift_present","uuid,text"]];
 const blocks=[];
 for(const [name,key,args] of names){
  if(before[key])continue;
  const needle="create or replace function public."+name+"(";
  const start=src.indexOf(needle),end=src.indexOf("$fn$;",start);
  if(start<0||end<0||src.indexOf(needle,start+1)>=0)throw Error("Versioned function extraction failed");
  const block=src.slice(start,end+5).replace("create or replace function","create function");
  if(!block.includes("auth.uid()")||!block.includes("Administrateur actif requis")||!block.includes("security definer set search_path = ''"))throw Error("Versioned guard mismatch");
  blocks.push(block+"\nrevoke all on function public."+name+"("+args+") from public,anon,authenticated;\ngrant execute on function public."+name+"("+args+") to authenticated;");
 }
 // Assert the catalog again in the same write transaction; no historical
 // reservation, stock, marketplace or subscription functions are overwritten.
 const predicate= `r.named_count=${before.named_count} and r.suspend_present=${before.suspend_present} and r.lift_present=${before.lift_present} and r.missing_columns=0 and r.protected_tables=3 and r.cancellation_trigger and r.unique_guard and r.pharmacy_guard and r.owner_guard and r.marketplace_guard`;
 const guarded=`begin; set local lock_timeout='5s'; set local statement_timeout='30s'; do $guard$ declare r record; begin select * into r from (${catalog}) x; if not (${predicate}) then raise exception 'SM01 catalog changed'; end if; end $guard$;\n`+blocks.join("\n")+"\nnotify pgrst, 'reload schema'; commit;";
 await write(guarded);
 const after=await read(catalog);
 if(!Array.isArray(after)||after.length!==1||!valid(after[0])||!after[0].suspend_present||!after[0].lift_present||after[0].named_count!==2||!safe(after[0]))throw Error("Relecture non conforme");
 log(after[0]);console.log("SM01_REPLAY_REPAIR_VERIFIED_CATALOG — actual JWT qualification still required");
}
main().catch(e=>{console.error("SM01_REPLAY_BLOCKED "+(/^Management SQL HTTP \d+$/.test(e.message)?e.message: /^(Unexpected catalog shape|RPC present|Dependencies|Versioned|Relecture)/.test(e.message)?e.message:"SQL operation not confirmed"));process.exitCode=1});
