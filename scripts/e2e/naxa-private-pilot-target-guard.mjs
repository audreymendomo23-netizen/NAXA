import { readFileSync } from 'node:fs';
import { createHash, X509Certificate } from 'node:crypto';

export const PRODUCT_SHA = '7d009eb0f9ed68abc7f6bc89e63fd5788d721c1d';
const denyHosts=new Set(['naxa-plus.naxa-home.workers.dev','nnaxa.vercel.app','naxa-portal.pages.dev','naxa.cm']);
const denyRefs=new Set(['eouwtuusnsuxaejsxknf']);
const sha=/^[a-f0-9]{40}$/;
const supa=/^[a-z0-9]{20}$/;
const normalize=v=>String(v??'').replaceAll(':','').toLowerCase();
const pinValid=v=>/^[a-f0-9]{64}$/.test(normalize(v));

function expect(ok,reason){if(!ok)throw Error(reason);}
export function enforce(input) {
 const {candidate, approvedSha, approvedHost, approvedProject, worker, supabase, releaseCert, recipientCert, armed} = input;
 expect(armed==="true","pilot not armed");
 expect(sha.test(candidate)&&candidate===PRODUCT_SHA&&approvedSha===candidate,"product SHA not approved");
 expect(/^[a-z0-9-]+(?:\.[a-z0-9-]+)+\.workers\.dev$/.test(approvedHost??'')&&!denyHosts.has(approvedHost),"old or unapproved worker host");
 expect(supa.test(approvedProject??'')&&!denyRefs.has(approvedProject),"old or unapproved Supabase reference");
 expect(worker==="https://"+approvedHost,"worker URL must be canonical and exactly approved");
 expect(supabase==="https://"+approvedProject+".supabase.co","database URL must be canonical and exactly approved");
 expect(pinValid(releaseCert)&&pinValid(recipientCert),"certificates require exact SHA-256 pins");
 expect(normalize(releaseCert)!==normalize(recipientCert),"transport and package signing certificates cannot coincide");
 return {candidate,worker,supabase,approvedProject,releaseCert:normalize(releaseCert),recipientCert:normalize(recipientCert)};
}
export function verifyAttestation(data, target) {
 expect(data&&data.candidateSha===target.candidate&&data.supabaseRef===target.approvedProject&&data.mode==="private-pilot","deployed candidate/database mismatch");
 expect(data.externalEmail===false&&data.externalPush===false&&data.livePayments===false&&data.cron===false,"outbound operations not disabled");
 expect(data.connectedInvitations===true&&data.connectedBusinessApi===true,"not a full Web/Android pilot");
}
export function verifyAssetLinks(data, target) {
 const links=Array.isArray(data)?data:[];
 expect(links.length===1,"pilot association must name an exact package and signer");
 const item=links[0];
 expect(item?.target?.namespace==="android_app"&&item.target.package_name==="cm.naxa.app"
   && Array.isArray(item.relation)&&item.relation.includes("delegate_permission/common.handle_all_urls")
   && Array.isArray(item.target.sha256_cert_fingerprints)&&item.target.sha256_cert_fingerprints.length===1
   && normalize(item.target.sha256_cert_fingerprints[0])===target.releaseCert,"pilot App Links do not pin the official package and signer");
}
export function verifyRecipient(pem,target) {
 const cert=new X509Certificate(pem);
 expect(createHash('sha256').update(cert.raw).digest('hex')===target.recipientCert,"transport recipient mismatches allowlist");
 expect(new Date(cert.validFrom)<=new Date()&&new Date(cert.validTo)>new Date(),"transport recipient is not current");
 expect(cert.publicKey.asymmetricKeyType==="rsa"&&cert.publicKey.asymmetricKeyDetails.modulusLength>=3072,"transport certificate must carry RSA-3072 or stronger");
}
async function check(url, expected) {
 const response=await fetch(url,{redirect:"manual",signal:AbortSignal.timeout(15000),headers:{Accept:"application/json"}});
 expect(response.status===expected&&response.url===url,"TLS route unavailable, redirect, or status mismatch");
 expect((response.headers.get("content-type")??"").startsWith("application/json"),"pilot descriptor content type invalid");
 return response.json();
}
export async function live(target,pem) {
 verifyRecipient(pem,target);
 verifyAttestation(await check(target.worker+"/api/release/pilot-attestation",200),target);
 verifyAssetLinks(await check(target.worker+"/.well-known/assetlinks.json",200),target);
 await check(target.worker+"/api/v1/auth/session",401);
}
if(process.argv[2]==="live") {
 try {
  const e=process.env;
  const guard=enforce({candidate:e.NAXA_PILOT_PRODUCT_SHA,approvedSha:e.NAXA_PILOT_APPROVED_SHA,approvedHost:e.NAXA_PILOT_APPROVED_HOST,approvedProject:e.NAXA_PILOT_APPROVED_SUPABASE_REF,
    worker:e.NAXA_BASE_URL,supabase:e.SUPABASE_URL,releaseCert:e.NAXA_ANDROID_SIGNING_CERT_SHA256,recipientCert:e.NAXA_PILOT_TRANSPORT_CERT_SHA256,armed:e.NAXA_PRIVATE_PILOT_ARMED});
  await live(guard,readFileSync(process.argv[3],"utf8"));
  console.log("NAXA_PRIVATE_PILOT_TLS_ASSOCIATION_TARGET_PASS");
 } catch(e) { console.error(e.message);process.exitCode=1; }
}
