import { createClient } from "@supabase/supabase-js";
import { deviceTokenFromRequest } from "@/lib/appareil-token";
import * as actions from "@/lib/examens/professional-actions";

export const runtime="nodejs";
const maxBody=10*1024*1024+64*1024;
const supported={
  "assign-staff": actions.assignExamStaff,
  "revoke-staff": actions.revokeExamStaff,
  "upload-result-file": actions.uploadExamResultFile,
  "transition-incident": actions.transitionExamIncident,
  "post-accounting": actions.postExamAccountingEvent
};
function reply(status:number,body:object){return Response.json(body,{status,headers:{"Cache-Control":"no-store"}});}
export async function POST(request:Request) {
  const token=deviceTokenFromRequest(request);
  if(!token)return reply(401,{error:"Session professionnelle requise."});
  try {
    const sb=createClient(process.env.NEXT_PUBLIC_SUPABASE_URL!,process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!,{
      auth:{autoRefreshToken:false,persistSession:false},
      global:{headers:{Authorization:"Bearer "+token}}
    });
    const {data:auth,error}=await sb.auth.getUser(token);
    if(error||!auth.user)return reply(401,{error:"Session professionnelle invalide."});
    const ct=request.headers.get("content-type")??"";
    if(!/^multipart\/form-data;\s*boundary=/i.test(ct))return reply(415,{error:"Formulaire requis."});
    if(Number(request.headers.get("content-length"))>maxBody||!request.body)return reply(413,{error:"Fichier trop volumineux."});
    const reader=request.body.getReader();
    let size=0;const parts:ArrayBuffer[]=[];
    while(true){
      const entry=await reader.read();
      if(entry.done)break;
      size+=entry.value.byteLength;
      if(size>maxBody){ await reader.cancel();return reply(413,{error:"Fichier trop volumineux."}); }
      const chunk=new ArrayBuffer(entry.value.byteLength);
      new Uint8Array(chunk).set(entry.value);
      parts.push(chunk);
    }
    let form:FormData;
    try{form=await new Response(new Blob(parts),{headers:{"Content-Type":ct}}).formData();}
    catch{return reply(400,{error:"Formulaire invalide."});}
    const key=form.get("action");
    if(typeof key!=="string"||!Object.hasOwn(supported,key))return reply(400,{error:"Action non reconnue."});
    const centerId=await supported[key as keyof typeof supported](sb,auth.user,form);
    return reply(200,{ok:true,center_id:centerId});
  }catch(e){
    if(e instanceof actions.ExamActionRefused)return reply(403,{error:"Action non autorisée ou dossier indisponible."});
    return reply(503,{error:"Action indisponible."});
  }
}
