import type { supabaseAdmin } from "@/lib/supabase/server";

const uuid=/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
type Position={partnerId:string;latitude:number;longitude:number};
type Db=ReturnType<typeof supabaseAdmin>;

export function parsePartnerPosition(partner:unknown,lat:unknown,lng:unknown):Position|null {
  if (typeof partner!=="string" || typeof lat!=="string" || typeof lng!=="string") return null;
  const partnerId=partner.trim(), rawLat=lat.trim(), rawLng=lng.trim();
  const latitude=Number(rawLat), longitude=Number(rawLng);
  if(!uuid.test(partnerId) || !rawLat || !rawLng || !Number.isFinite(latitude) || Math.abs(latitude)>90
    || !Number.isFinite(longitude) || Math.abs(longitude)>180) return null;
  return {partnerId,latitude,longitude};
}

export async function setPartnerAdminPosition(db:Db,actor:string,position:Position) {
  // This server-only RPC is deliberately unavailable to bearer callers.
  // The caller must resolve and authorize the authenticated actor before invoking it.
  if(!uuid.test(actor)) return {error:{code:"AUTH_INVALID",message:"Identité administrative invalide."}};
  const rpc=(db as unknown as {rpc:(name:string,args:Record<string,unknown>)=>Promise<{error:null|{code:string;message:string}}>});
  return rpc.rpc("admin_set_professional_partner_location",{
    p_partner_id:position.partnerId,p_actor_id:actor,p_latitude:position.latitude,p_longitude:position.longitude,
  });
}
