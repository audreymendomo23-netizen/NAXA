import {createCipheriv,createDecipheriv,createHash,createSign,randomBytes,pbkdf2} from "node:crypto";

export type OrganizationKind="pharmacy"|"partner"|"medical_exams";
export type InstitutionGrant={kind:OrganizationKind;organization:string;actor:string;driveId:string;folderId:string;keyB64:string};
const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const driveId=/^[A-Za-z0-9_-]{8,200}$/;
export const validOrganizationId=(value:unknown):value is string=>typeof value==="string"&&uuid.test(value);
export const validDriveFileId=(value:unknown):value is string=>typeof value==="string"&&driveId.test(value);
export const validKind=(v:unknown):v is OrganizationKind=>v==="pharmacy"||v==="partner"||v==="medical_exams";

export function institutionGrant(raw:string|undefined,kind:OrganizationKind,organization:string,actor:string):InstitutionGrant|null{
    if(!raw||!validKind(kind)||!validOrganizationId(organization)||!validOrganizationId(actor))return null;
    try{
        const all=JSON.parse(raw);
        if(!Array.isArray(all)||all.length>500)return null;
        const matches=all.filter(x=>x?.kind===kind&&x?.organization===organization);
        if(matches.length!==1)return null;
        const g=matches[0];
        if(g.actor!==actor||!validDriveFileId(g.driveId)||!validDriveFileId(g.folderId)||typeof g.keyB64!=="string"||Buffer.from(g.keyB64,"base64").length!==32)return null;
        // Separate organization, key and destination; forbid ambiguous grants.
        if(all.some(x=>x!==g&&(x?.folderId===g.folderId||x?.keyB64===g.keyB64)))return null;
        return g as InstitutionGrant;
    }catch{return null}
}

export const catalogSpecs={
    pharmacy:{table:"stocks_lots",scope:"pharmacie_id",fields:["id","produit_id","numero_lot","quantite","date_peremption","bloque"]},
    partner:{table:"partner_products",scope:"partner_id",fields:["id","name","stock_quantity","price_fcfa","status"]},
    medical_exams:{table:"exam_services",scope:"center_id",fields:["id","name","category","price_fcfa","duration_minutes","status"]}
} as const;

export function projectInstitutionRows(kind:OrganizationKind,rows:unknown[]):Record<string,unknown>[]{
    if(!Array.isArray(rows)||rows.length>1000)throw Error("INSTITUTION_SCOPE_LIMIT");
    const fields:readonly string[]=catalogSpecs[kind].fields;
    const seen=new Set<string>();
    return rows.map(value=>{
        if(!value||typeof value!=="object"||Array.isArray(value))throw Error("INSTITUTION_ROW_INVALID");
        const row=value as Record<string,unknown>;
        if(!validOrganizationId(row.id)||seen.has(row.id))throw Error("INSTITUTION_ROW_INVALID");
        seen.add(row.id);
        const result:Record<string,unknown>={};
        for(const field of fields){
            const v=row[field];
            if(v===null||typeof v==="boolean"||(typeof v==="number"&&Number.isFinite(v))||(typeof v==="string"&&v.length<=256))result[field]=v;
            else throw Error("INSTITUTION_ROW_INVALID");
        }
        return result;
    });
}
const bin=(value:Buffer)=>Uint8Array.from(value);
const aad=(g:InstitutionGrant,operation:string)=>bin(Buffer.from(JSON.stringify(["NAXA-INSTITUTION-1",g.kind,g.organization,operation])));
export function sealInstitution(g:InstitutionGrant,operation:string,rows:unknown[]):Buffer{
    if(!validOrganizationId(operation))throw Error("INSTITUTION_OPERATION_INVALID");
    const projected=projectInstitutionRows(g.kind,rows);
    const plain=Buffer.from(JSON.stringify({format:"NAXA-INSTITUTION-1",kind:g.kind,organization:g.organization,operation,createdAt:new Date().toISOString(),rows:projected}));
    if(plain.length>2*1024*1024)throw Error("INSTITUTION_SCOPE_LIMIT");
    const iv=randomBytes(12);
    const cipher=createCipheriv("aes-256-gcm",bin(Buffer.from(g.keyB64,"base64")),bin(iv));
    cipher.setAAD(aad(g,operation));
    const ciphertext=Buffer.concat([bin(cipher.update(bin(plain))),bin(cipher.final())]);
    plain.fill(0);
    return Buffer.from(JSON.stringify({format:"NAXA-INSTITUTION-1",iv:iv.toString("base64"),tag:cipher.getAuthTag().toString("base64"),ciphertext:ciphertext.toString("base64")}));
}
function openInstitutionRows(g:InstitutionGrant,operation:string,raw:Buffer){
    if(!validOrganizationId(operation)||raw.length>3*1024*1024)throw Error("INSTITUTION_ARCHIVE_INVALID");
    const a=JSON.parse(raw.toString("utf8"));
    if(a.format!=="NAXA-INSTITUTION-1"||Object.keys(a).sort().join(",")!=="ciphertext,format,iv,tag")throw Error("INSTITUTION_ARCHIVE_INVALID");
    const iv=Buffer.from(a.iv,"base64"),tag=Buffer.from(a.tag,"base64");
    if(iv.length!==12||tag.length!==16)throw Error("INSTITUTION_ARCHIVE_INVALID");
    const cipher=createDecipheriv("aes-256-gcm",bin(Buffer.from(g.keyB64,"base64")),bin(iv));
    cipher.setAAD(aad(g,operation));cipher.setAuthTag(bin(tag));
    const plain=Buffer.concat([bin(cipher.update(bin(Buffer.from(a.ciphertext,"base64")))),bin(cipher.final())]);
    try{
        const v=JSON.parse(plain.toString("utf8"));
        if(v.format!=="NAXA-INSTITUTION-1"||v.kind!==g.kind||v.organization!==g.organization||v.operation!==operation)throw Error("INSTITUTION_ARCHIVE_INVALID");
        return projectInstitutionRows(g.kind,v.rows);
    }finally{plain.fill(0)}
}
export function previewInstitution(g:InstitutionGrant,operation:string,raw:Buffer,current?:unknown[]){
    const rows=openInstitutionRows(g,operation,raw);
    const diff=current===undefined?null:institutionRestoreDiff(g.kind,rows,current);
    return {kind:g.kind,organization:g.organization,operation,rows:rows.length,sha256:createHash("sha256").update(bin(raw)).digest("hex"),restoreMode:"preview_only" as const,diff};
}
/** A plan is derived only from authenticated archive bytes and authorized live rows.
 * No missing rows, financial fields or inventory movements are ever synthesized. */
export function examMetadataRestorePlan(g:InstitutionGrant,operation:string,raw:Buffer,current:unknown[]){
    if(g.kind!=="medical_exams"||!validOrganizationId(g.actor))throw Error("INSTITUTION_RESTORE_UNSUPPORTED");
    const old=openInstitutionRows(g,operation,raw), now=projectInstitutionRows(g.kind,current);
    const live=new Map(now.map(row=>[row.id,row]));
    function metadata(row:Record<string,unknown>){
        const {name,category}=row;
        if(typeof name!=="string"||Array.from(name.trim()).length<2||Array.from(name.trim()).length>180||typeof category!=="string"||category.length>256)throw Error("INSTITUTION_RESTORE_METADATA_INVALID");
        return {name,category};
    }
    const changes=old.flatMap(row=>{
        const match=live.get(row.id);
        if(!match)return [];
        const target=metadata(row),expected=metadata(match);
        if(JSON.stringify(target)===JSON.stringify(expected))return [];
        return [{id:row.id as string,expected,target}];
    }).sort((a,b)=>a.id.localeCompare(b.id));
    if(changes.length>100)throw Error("INSTITUTION_RESTORE_SCOPE_LIMIT");
    const archiveSha256=createHash("sha256").update(bin(raw)).digest("hex");
    const planSha256=createHash("sha256").update(JSON.stringify(["NAXA-EXAM-METADATA-RESTORE-1",g.actor,g.organization,operation,archiveSha256,changes])).digest("hex");
    return {archiveSha256,planSha256,changes,missing:old.filter(row=>!live.has(row.id)).length,mode:"existing_exam_metadata_only" as const};
}
/** Compare the authenticated current catalog. Never synthesize inventory movements. */
export function institutionRestoreDiff(kind:OrganizationKind,archived:unknown[],current:unknown[]){
    const old=projectInstitutionRows(kind,archived),now=projectInstitutionRows(kind,current);
    const live=new Map(now.map(row=>[row.id,row]));
    const archiveIds=new Set(old.map(row=>row.id));
    let unchanged=0,changed=0,missing=0;
    for(const row of old){
        const match=live.get(row.id);
        if(!match)missing++;
        else if(JSON.stringify(row)===JSON.stringify(match))unchanged++;
        else changed++;
    }
    return {unchanged,changed,missing,added:now.filter(row=>!archiveIds.has(row.id)).length,automaticWrites:0};
}
export function verifySharedFolder(folder:unknown,g:InstitutionGrant){
    const f=folder as {id?:string;driveId?:string;mimeType?:string;trashed?:boolean;capabilities?:{canAddChildren?:boolean}};
    if(!f||f.id!==g.folderId||f.driveId!==g.driveId||f.mimeType!=="application/vnd.google-apps.folder"||f.trashed!==false||f.capabilities?.canAddChildren!==true)
        throw Error("INSTITUTION_DESTINATION_DENIED");
}
export async function institutionToken(raw:string|undefined){
    if(!raw)throw Error("INSTITUTION_PROVIDER_NOT_CONFIGURED");
    const a=JSON.parse(raw);
    if(typeof a.client_email!=="string"||!a.client_email.endsWith(".gserviceaccount.com")||typeof a.private_key!=="string"||
       (a.token_uri&&a.token_uri!=="https://oauth2.googleapis.com/token"))throw Error("INSTITUTION_PROVIDER_INVALID");
    const now=Math.floor(Date.now()/1000);
    const enc=(o:unknown)=>Buffer.from(JSON.stringify(o)).toString("base64url");
    const unsigned=enc({alg:"RS256",typ:"JWT"})+"."+enc({iss:a.client_email,scope:"https://www.googleapis.com/auth/drive.file",aud:"https://oauth2.googleapis.com/token",iat:now,exp:now+600});
    const sign=createSign("RSA-SHA256");sign.update(unsigned);sign.end();
    const assertion=unsigned+"."+sign.sign(a.private_key).toString("base64url");
    const response=await fetch("https://oauth2.googleapis.com/token",{method:"POST",redirect:"error",cache:"no-store",signal:AbortSignal.timeout(15000),body:new URLSearchParams({grant_type:"urn:ietf:params:oauth:grant-type:jwt-bearer",assertion})});
    if(!response.ok)throw Error("INSTITUTION_PROVIDER_AUTH");
    const data=await response.json();
    if(typeof data.access_token!=="string"||!data.access_token)throw Error("INSTITUTION_PROVIDER_AUTH");
    return data.access_token as string;
}
export async function sharedDriveRequest(token:string,path:string,init:RequestInit={}){
    if(!/^\/(files(?:\/[-A-Za-z0-9_]+)?)(\?|$)/.test(path))throw Error("INSTITUTION_PROVIDER_PATH");
    return fetch("https://www.googleapis.com/drive/v3"+path,{...init,redirect:"error",cache:"no-store",signal:AbortSignal.timeout(25000),headers:{...init.headers,Authorization:"Bearer "+token}});
}
export async function institutionalFolder(token:string,g:InstitutionGrant){
    const r=await sharedDriveRequest(token,"/files/"+g.folderId+"?supportsAllDrives=true&fields=id,driveId,mimeType,trashed,capabilities(canAddChildren)");
    if(!r.ok)throw Error("INSTITUTION_DESTINATION_DENIED");
    verifySharedFolder(await r.json(),g);
}
export async function institutionRead(token:string,g:InstitutionGrant,fileId:string,operation:string){
    if(!validDriveFileId(fileId)||!validOrganizationId(operation))throw Error("INSTITUTION_OPERATION_INVALID");
    const meta=await sharedDriveRequest(token,"/files/"+fileId+"?supportsAllDrives=true&fields=id,driveId,parents,trashed,mimeType,size,appProperties");
    if(meta.status===404)return null;
    if(!meta.ok)throw Error("INSTITUTION_READ_DENIED");
    const m=await meta.json();
    if(m.id!==fileId||m.driveId!==g.driveId||!Array.isArray(m.parents)||m.parents.length!==1||m.parents[0]!==g.folderId||m.trashed!==false||m.mimeType!=="application/json"||
        m.appProperties?.naxaInstitution!==g.organization||m.appProperties?.naxaOperation!==operation||Number(m.size)>3*1024*1024||!(Number(m.size)>0))throw Error("INSTITUTION_READ_DENIED");
    const r=await sharedDriveRequest(token,"/files/"+fileId+"?supportsAllDrives=true&alt=media");
    if(!r.ok||!r.body)throw Error("INSTITUTION_READ_DENIED");
    const chunks:Uint8Array[]=[];let size=0;
    const reader=r.body.getReader();
    try{while(true){const part=await reader.read();if(part.done)break;size+=part.value.length;if(size>3*1024*1024)throw Error("INSTITUTION_SCOPE_LIMIT");chunks.push(part.value)}}finally{await reader.cancel().catch(()=>undefined)}
    if(size!==Number(m.size))throw Error("INSTITUTION_READ_DENIED");
    return Buffer.concat(chunks);
}
export async function institutionUpload(token:string,g:InstitutionGrant,fileId:string,operation:string,raw:Buffer){
    if(!validDriveFileId(fileId)||!validOrganizationId(operation))throw Error("INSTITUTION_OPERATION_INVALID");
    const old=await institutionRead(token,g,fileId,operation);
    if(old)return previewInstitution(g,operation,old);
    const boundary="naxa_"+randomBytes(16).toString("hex");
    const metadata={id:fileId,name:"NAXA-"+g.kind+"-"+operation+".encrypted.json",parents:[g.folderId],mimeType:"application/json",
        appProperties:{naxaInstitution:g.organization,naxaOperation:operation}};
    const bytes=Buffer.concat([bin(Buffer.from("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+JSON.stringify(metadata)+"\r\n--"+boundary+"\r\nContent-Type: application/json\r\n\r\n")),bin(raw),bin(Buffer.from("\r\n--"+boundary+"--\r\n"))]);
    const r=await fetch("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&supportsAllDrives=true&fields=id",{method:"POST",redirect:"error",cache:"no-store",signal:AbortSignal.timeout(25000),headers:{Authorization:"Bearer "+token,"Content-Type":"multipart/related; boundary="+boundary},body:new Uint8Array(bytes)});
    if(!r.ok&&r.status!==409)throw Error("INSTITUTION_UPLOAD_UNCONFIRMED");
    if(r.ok&&(await r.json()).id!==fileId)throw Error("INSTITUTION_UPLOAD_UNCONFIRMED");
    const saved=await institutionRead(token,g,fileId,operation);
    if(!saved||(r.ok&&!saved.equals(bin(raw))))throw Error("INSTITUTION_UPLOAD_UNCONFIRMED");
    return previewInstitution(g,operation,saved);
}

/** Independent institutional passphrase, per-operation salt and domain separation.
 * The recovery phrase is never persisted by NAXA and is not an account password. */
export async function privateInstitutionGrant(kind:OrganizationKind,organization:string,actor:string,operation:string,phrase:unknown):Promise<InstitutionGrant>{
    if(!validKind(kind)||!validOrganizationId(organization)||!validOrganizationId(actor)||!validOrganizationId(operation)||
       typeof phrase!=="string"||phrase.length<16||phrase.length>256||Buffer.byteLength(phrase,"utf8")>1024)
        throw Error("INSTITUTION_RECOVERY_PHRASE_INVALID");
    const salt=bin(createHash("sha256").update(JSON.stringify(["NAXA-INSTITUTION-PRIVATE-1",kind,organization,operation])).digest());
    const key=await new Promise<Buffer>((resolve,reject)=>pbkdf2(phrase,salt,600000,32,"sha256",(error,value)=>error?reject(error):resolve(value)));
    try{return {kind,organization,actor,driveId:"private-naxa",folderId:organization,keyB64:key.toString("base64")}}finally{key.fill(0)}
}
export function privateInstitutionPath(kind:OrganizationKind,organization:string,operation:string,fileId:string):string{
    if(!validKind(kind)||!validOrganizationId(organization)||!validOrganizationId(operation)||fileId!==operation)
        throw Error("INSTITUTION_OPERATION_INVALID");
    return kind+"/"+organization+"/"+operation+".encrypted.json";
}


// A provider may cap response size independently of .limit(1001).
// Keyset paging plus a final empty page proves the bounded inventory was exhausted.
// No multi-page read is claimed to be a database transaction.
export async function readInstitutionCatalog(kind:OrganizationKind,readPage:(after:string|null,limit:number)=>Promise<unknown[]>){
    const rows:Record<string,unknown>[]=[];
    let after:string|null=null;
    for(let page=0;page<=1000;page++){
        const batch=projectInstitutionRows(kind,await readPage(after,200));
        if(batch.length>200)throw Error("INSTITUTION_SCOPE_LIMIT");
        if(batch.length===0)return rows;
        for(const row of batch){
            const id=row.id as string;
            if(after!==null&&id.toLowerCase()<=after.toLowerCase())throw Error("INSTITUTION_CATALOG_ORDER_INVALID");
            rows.push(row);
            if(rows.length>1000)throw Error("INSTITUTION_SCOPE_LIMIT");
            after=id;
        }
    }
    throw Error("INSTITUTION_SCOPE_LIMIT");
}
