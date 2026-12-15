import {NextResponse} from "next/server";
import {authenticateSupabaseBearer} from "@/lib/supabase/bearer-auth";
import {androidPartner} from "@/lib/supabase/android-partner";
import {catalogSpecs,institutionGrant,validKind,validOrganizationId,validDriveFileId,institutionToken,institutionalFolder,sharedDriveRequest,institutionRead,institutionUpload,sealInstitution,previewInstitution,privateInstitutionGrant,privateInstitutionPath,readInstitutionCatalog} from "@/lib/backup/institutional-drive";

import {privateInstitutionRead,privateInstitutionUpload,privateInstitutionList} from "@/lib/backup/institutional-private";

export const dynamic="force-dynamic";
const respond=(body:unknown,status=200)=>NextResponse.json(body,{status,headers:{"Cache-Control":"no-store"}});

export async function POST(request:Request){
    // Feature remains off until organization-specific provider and authorization are qualified.
    if(process.env.NAXA_INSTITUTIONAL_DRIVE_ENABLED!=="true")return respond({code:"INSTITUTION_DISABLED"},503);
    try{
        const auth=await authenticateSupabaseBearer(request);
        if(!auth.ok)return respond({code:auth.code},auth.status);
        const raw=await request.text();
        if(raw.length>4096)return respond({code:"REQUEST_INVALID"},400);
        const input=JSON.parse(raw);
        const {kind,organization,operation,action,fileId,backend,phrase,offset}=input;
        const privateBackend=backend==="private";
        if(backend!==undefined&&backend!=="private"&&backend!=="shared_drive")return respond({code:"REQUEST_INVALID"},400);
        if(!privateBackend&&phrase!==undefined)return respond({code:"REQUEST_INVALID"},400);
        if(!validKind(kind)||!validOrganizationId(organization)||!["prepare","backup","preview","list"].includes(action)||Object.keys(input).some(k=>!["kind","organization","operation","action","fileId","backend","phrase","offset"].includes(k)))return respond({code:"REQUEST_INVALID"},400);
        if(action==="list"){
            if(!privateBackend||operation!==undefined||fileId!==undefined||phrase!==undefined||!Number.isSafeInteger(offset)||offset<0||offset>10000)return respond({code:"REQUEST_INVALID"},400);
        }else if(!validOrganizationId(operation)||offset!==undefined||(action!=="prepare"&&!validDriveFileId(fileId)))return respond({code:"REQUEST_INVALID"},400);
        const sb=auth.supabase;
        const actor=auth.user.id;
        const {data:profile,error:pe}=await sb.from("profiles").select("id,actif,age_verified").eq("id",actor).maybeSingle();
        if(pe||!profile||profile.actif!==true||profile.age_verified!==true||!auth.user.email_confirmed_at)return respond({code:"ACCESS_DENIED"},403);
        const sharedGrant=privateBackend?null:institutionGrant(process.env.NAXA_INSTITUTIONAL_DRIVE_GRANTS_JSON,kind,organization,actor);
        if(!privateBackend&&!sharedGrant)return respond({code:"INSTITUTION_GRANT_REQUIRED"},403);
        async function verifyRole(){
            const {data:role,error}=await sb.rpc("naxa_business_function");
            if(error)return false;
            if(kind==="pharmacy"){
                if(role!=="promoteur")return false;
                const {data:ids,error:e}=await sb.rpc("my_pharmacies");
                return !e&&Array.isArray(ids)&&ids.includes(organization);
            }
            if(kind==="partner"){
                const p=await androidPartner(sb,actor,role);
                return p?.denied===false&&p.id===organization&&p.role==="owner";
            }
            const {data:assignment,error:e}=await sb.from("exam_staff_assignments").select("id").eq("user_id",actor)
                .eq("center_id",organization).eq("role_key","directeur").eq("is_active",true).eq("active_role",true).is("revoked_at",null).maybeSingle();
            if(e||!assignment||role!=="client")return false;
            const {data:center,error:ce}=await sb.from("exam_centers").select("id,status").eq("id",organization).eq("status","active").maybeSingle();
            return !ce&&center?.id===organization;
        }
        if(!(await verifyRole()))return respond({code:"ACCESS_DENIED"},403);
        if(action==="list"){
            const result=await privateInstitutionList(kind,organization,offset);
            if(!(await verifyRole()))return respond({code:"ACCESS_DENIED"},403);
            return respond({organization,...result});
        }
        if(privateBackend&&action==="prepare"){
            if(phrase!==undefined)return respond({code:"REQUEST_INVALID"},400);
            return respond({fileId:operation,operation,backend:"private"});
        }
        const grant=privateBackend?await privateInstitutionGrant(kind,organization,actor,operation,phrase):sharedGrant!;
        if(privateBackend)privateInstitutionPath(kind,organization,operation,fileId);
        const token=privateBackend?"":await institutionToken(process.env.NAXA_INSTITUTIONAL_DRIVE_SERVICE_ACCOUNT_JSON);
        if(!privateBackend)await institutionalFolder(token,grant);
        if(action==="prepare"){
            const response=await sharedDriveRequest(token,"/files/generateIds?count=1&space=drive&type=files");
            if(!response.ok)throw Error("INSTITUTION_PROVIDER_UNAVAILABLE");
            const {ids}=await response.json();
            if(!Array.isArray(ids)||ids.length!==1||!validDriveFileId(ids[0]))throw Error("INSTITUTION_PROVIDER_UNAVAILABLE");
            return respond({fileId:ids[0],operation});
        }
        const spec=catalogSpecs[kind];
        const rows=await readInstitutionCatalog(kind,async(after,limit)=>{
            if(!(await verifyRole()))throw Error("INSTITUTION_SCOPE_DENIED");
            let query=sb.from(spec.table).select(spec.fields.join(",")).eq(spec.scope,organization).order("id").limit(limit);
            if(after!==null)query=query.gt("id",after);
            const {data,error}=await query;
            if(error||!Array.isArray(data))throw Error("INSTITUTION_SCOPE_LIMIT");
            return data;
        });
        if(action==="preview"){
            const bytes=privateBackend?await privateInstitutionRead(grant,operation,fileId):await institutionRead(token,grant,fileId,operation);
            if(!bytes)return respond({code:"ARCHIVE_NOT_FOUND"},404);
            if(!(await verifyRole()))return respond({code:"ACCESS_DENIED"},403);
            return respond({verified:previewInstitution(grant,operation,bytes,rows)});
        }
        const archive=sealInstitution(grant,operation,rows);
        if(!(await verifyRole()))return respond({code:"ACCESS_DENIED"},403);
        const result=privateBackend?await privateInstitutionUpload(grant,operation,fileId,archive):await institutionUpload(token,grant,fileId,operation,archive);
        // Do not return any decrypted data or credentials. No restore mutation exists.
        if(!(await verifyRole()))return respond({code:"ACCESS_DENIED"},403);
        console.info("NAXA_INSTITUTION_ARCHIVE_VERIFIED",kind,organization,operation,result.sha256);
        return respond({verified:result});
    }catch{return respond({code:"INSTITUTION_OPERATION_UNCONFIRMED"},503)}
}
