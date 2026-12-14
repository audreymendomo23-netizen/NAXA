import {supabaseAdmin} from "@/lib/supabase/server";
import {type InstitutionGrant,privateInstitutionPath,previewInstitution} from "@/lib/backup/institutional-drive";

export const institutionPrivateBucket="naxa-institutional-archives";
const MAX=3*1024*1024;
type Vault=ReturnType<typeof supabaseAdmin>["storage"];
async function vault():Promise<Vault>{
    const storage=supabaseAdmin().storage;
    const {data,error}=await storage.getBucket(institutionPrivateBucket);
    // Fail closed if provisioning is incomplete or the bucket is made public.
    if(error||!data||data.id!==institutionPrivateBucket||data.public!==false||
       !Number.isFinite(Number(data.file_size_limit))||Number(data.file_size_limit)<=0||Number(data.file_size_limit)>MAX||
       !Array.isArray(data.allowed_mime_types)||data.allowed_mime_types.length!==1||
       data.allowed_mime_types[0]!=="application/json")
        throw Error("INSTITUTION_PRIVATE_BUCKET_UNAVAILABLE");
    return storage;
}
export async function privateInstitutionRead(g:InstitutionGrant,operation:string,fileId:string){
    const path=privateInstitutionPath(g.kind,g.organization,operation,fileId);
    const storage=await vault();
    const split=path.lastIndexOf("/"),prefix=path.slice(0,split),name=path.slice(split+1);
    const bucket=storage.from(institutionPrivateBucket);
    const listed=await bucket.list(prefix,{search:name,limit:100});
    if(listed.error||!Array.isArray(listed.data))throw Error("INSTITUTION_PRIVATE_READ_DENIED");
    if(!listed.data.some(item=>item.name===name))return null;
    const {data,error}=await bucket.download(path);
    if(error)throw Error("INSTITUTION_PRIVATE_READ_DENIED");
    if(!data||data.size<1||data.size>MAX)throw Error("INSTITUTION_PRIVATE_READ_DENIED");
    return Buffer.from(await data.arrayBuffer());
}
export async function privateInstitutionUpload(g:InstitutionGrant,operation:string,fileId:string,raw:Buffer){
    if(raw.length<1||raw.length>MAX)throw Error("INSTITUTION_SCOPE_LIMIT");
    const path=privateInstitutionPath(g.kind,g.organization,operation,fileId);
    // Never overwrite an existing operation. Re-read even after a duplicate response.
    const storage=await vault();
    const prior=await privateInstitutionRead(g,operation,fileId);
    if(prior)return previewInstitution(g,operation,prior);
    const {error}=await storage.from(institutionPrivateBucket).upload(path,new Uint8Array(raw),{
        upsert:false,contentType:"application/json",cacheControl:"0"
    });
    const saved=await privateInstitutionRead(g,operation,fileId);
    if(!saved)throw Error("INSTITUTION_PRIVATE_UPLOAD_UNCONFIRMED");
    if(!error&&!saved.equals(Uint8Array.from(raw)))throw Error("INSTITUTION_PRIVATE_UPLOAD_UNCONFIRMED");
    return previewInstitution(g,operation,saved);
}
