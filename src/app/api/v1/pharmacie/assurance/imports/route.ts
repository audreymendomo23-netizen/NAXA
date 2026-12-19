import { NextResponse } from "next/server";
import { assuranceImportMaxBytes, parseAssuranceImport } from "@/lib/assurance/roster-import";
import { authenticateSupabaseBearer } from "@/lib/supabase/bearer-auth";
import { uuid } from "@/lib/supabase/android-finance";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

const json = (body: unknown, status: number) => NextResponse.json(body, {
  status, headers: { "Cache-Control": "private, no-store", "Vary": "Authorization" },
});
export async function POST(request: Request) {
  const auth = await authenticateSupabaseBearer(request);
  if (!auth.ok) return json({ error: auth.code }, auth.status);
  const site = new URL(request.url).searchParams.get("pharmacie_id") ?? "";
  if (!uuid.test(site)) return json({ error: "Accès refusé à cette officine." }, 403);

  const sb = auth.supabase;
  const { data: role, error: roleError } = await sb.rpc("naxa_business_function");
  if (roleError || !["pharmacien","responsable","promoteur"].includes(role))
    return json({ error: "Accès réservé aux postes habilités." }, 403);
  if (role === "promoteur") {
    const link = await sb.from("promoteur_pharmacies").select("pharmacie_id").eq("promoteur_id", auth.user.id)
      .eq("pharmacie_id",site).eq("actif",true).maybeSingle();
    if (link.error || link.data?.pharmacie_id !== site) return json({error:"Accès refusé à cette officine."},403);
  } else {
    const active = await sb.rpc("naxa_active_role_pharmacy");
    if (active.error || active.data !== site) return json({error:"Accès refusé à cette officine."},403);
  }
  const provider = request.headers.get("x-naxa-insurer") ?? "";
  const source = request.headers.get("x-naxa-source") ?? "";
  const file = request.headers.get("x-naxa-filename") ?? "";
  const mode = request.headers.get("x-naxa-import-mode") ?? "";
  let name: string, reference: string;
  try { name=decodeURIComponent(file); reference=decodeURIComponent(source).trim(); }
  catch { return json({error:"Référence ou nom de fichier invalide."},400); }
  if (!uuid.test(provider) || reference.length<3 || reference.length>200 || !name || name.length>255 || !["complet","delta"].includes(mode))
    return json({error:"Vérifiez la référence, le fichier et le type d’import."},400);

  if (!request.body || request.headers.get("content-type") !== "application/octet-stream")
    return json({error:"Sélectionnez un fichier assureur."},400);
  const reader=request.body.getReader();
  const chunks: Uint8Array[]=[];
  let used=0;
  try {
    for (;;) {
      const item=await reader.read();
      if (item.done) break;
      used+=item.value.byteLength;
      if(used>assuranceImportMaxBytes) { await reader.cancel(); return json({error:"Limite de 10 Mo dépassée."},413); }
      chunks.push(item.value);
    }
  } catch { return json({error:"Le fichier n’a pas pu être lu."},400); }
  finally { reader.releaseLock(); }
  const bytes=new Uint8Array(used);
  let offset=0;
  for(const chunk of chunks){bytes.set(chunk,offset);offset+=chunk.byteLength;}
  let rows: ReturnType<typeof parseAssuranceImport>;
  try { rows=parseAssuranceImport(bytes.buffer,name); }
  catch { return json({error:"Vérifiez le format, les colonnes obligatoires et les 5 000 lignes maximum."},422); }
  const hash=await crypto.subtle.digest("SHA-256",bytes);
  const sha256=Array.from(new Uint8Array(hash),v=>v.toString(16).padStart(2,"0")).join("");
  const {data,error}=await sb.rpc("assurance_import_simuler_mode",{
    p_pharmacie:site,p_assureur:provider,p_reference_source:reference,p_nom_fichier:name,
    p_sha256:sha256,p_lignes:rows,p_mode_import:mode,
  });
  if(error || !data || data.statut!=="simulee" || !uuid.test(data.import_id ?? "") || data.mode_import!==mode)
    return json({error:"La simulation n’a pas été confirmée. Vérifiez les droits et la convention."},422);
  return json({
    import_id:data.import_id,statut:data.statut,mode_import:data.mode_import,
    total_lignes:data.total_lignes,correspondances:data.correspondances,
    sans_correspondance:data.sans_correspondance,ambiguite:data.ambiguite,
    invalides:data.invalides,doublons:data.doublons
  },200);
}
