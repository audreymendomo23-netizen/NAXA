import { NextRequest,NextResponse } from "next/server";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { prepareStockMatrix,nativeStockPreview } from "@/lib/native-stock-preview";
import type { StockImportProduct } from "@/lib/importStock";
export const runtime="nodejs";
export const dynamic="force-dynamic";
const headers={"Cache-Control":"no-store"};
const MAX=4*1024*1024;
async function readBody(request:Request){
  if(Number(request.headers.get("content-length")??0)>MAX||!request.body)throw Error("Fichier trop volumineux.");
  const reader=request.body.getReader();let size=0;const decoder=new TextDecoder("utf-8",{fatal:true});let text="";
  try{while(true){const {done,value}=await reader.read();if(done)break;size+=value.byteLength;if(size>MAX){await reader.cancel();throw Error("Fichier trop volumineux.");}text+=decoder.decode(value,{stream:true});}text+=decoder.decode();return JSON.parse(text) as Record<string,unknown>;}finally{reader.releaseLock();}
}
export async function POST(request:NextRequest){
  const auth=await authenticateSupabaseBearer(request);
  if(!auth.ok)return NextResponse.json({error:"Connexion requise."},{status:auth.status,headers});
  const sb=auth.supabase;
  try{
    const payload=await readBody(request);
    const pharmacy=String(payload.pharmacieId??"");
    if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(pharmacy))return NextResponse.json({error:"Pharmacie invalide."},{status:400,headers});
    const [{data:profile,error:profileError},{data:allowed,error:privilegeError},{data:isAdmin,error:adminError}]=await Promise.all([
      sb.from("profiles").select("actif").eq("id",auth.user.id).maybeSingle(),
      sb.rpc("naxa_has_privilege",{p_privilege:"IMPORT_STOCK",p_pharmacie:pharmacy,p_scope:"PHARMACIE"}),sb.rpc("is_admin")
    ]);
    if(profileError||profile?.actif!==true||privilegeError||adminError||!(allowed===true||isAdmin===true))return NextResponse.json({error:"Privilège IMPORT_STOCK requis."},{status:403,headers});
    const prepared=prepareStockMatrix(payload.matrix);
    if(payload.mode==="headers")return NextResponse.json({headers:prepared.headers,mapping:prepared.mapping,samples:prepared.records.slice(0,5),rowCount:prepared.records.length},{headers});
    if(payload.mode!=="preview")return NextResponse.json({error:"Action invalide."},{status:400,headers});
    const products:StockImportProduct[]=[];
    // Bounded catalog read. Never silently treat a truncated catalog as complete.
    for(let offset=0;offset<=10000;offset+=500){
      const {data,error}=await sb.from("produits").select("id,nom,dci,dosage,forme,code_barre,conditionnement").order("id").range(offset,offset+499);
      if(error)return NextResponse.json({error:"Catalogue indisponible."},{status:503,headers});
      products.push(...(data??[]) as StockImportProduct[]);
      if(!data||data.length<500)break;
    }
    if(products.length>10000||prepared.records.length*products.length>250000)return NextResponse.json({error:"Import trop large pour cette session. Réduisez le fichier ou utilisez le parcours Web."},{status:422,headers});
    return NextResponse.json(nativeStockPreview(prepared,payload.mapping,products),{headers});
  }catch(error){
    return NextResponse.json({error:error instanceof Error?error.message:"Prévisualisation impossible."},{status:422,headers});
  }
}
