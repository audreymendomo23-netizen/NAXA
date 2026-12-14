"use client";
import {useCallback,useEffect,useMemo,useState} from "react";
import {supabaseBrowser} from "@/lib/supabase/client";
type State={eligible:boolean;role_code:string;open_id:string|null;started_at:string|null;pause_active?:boolean};
export default function PersonalAttendance(){
 const sb=useMemo(()=>supabaseBrowser(),[]);const [state,setState]=useState<State|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const refresh=useCallback(async()=>{const {data,error}=await sb.rpc("naxa_personal_attendance_state");if(error)throw Error("État du pointage indisponible");setState(data as State|null);},[sb]);
 useEffect(()=>{void refresh().catch(()=>setError("État du pointage indisponible."));},[refresh]);
 async function change(){if(!state||busy)return;setBusy(true);setError("");try{const {error}=state.open_id?await sb.rpc("naxa_personal_attendance_end",{p_session:state.open_id}):await sb.rpc("naxa_personal_attendance_start");if(error)throw Error();await refresh();}catch{setError("Pointage refusé ou indisponible. Actualisez et vérifiez votre poste actif.");}finally{setBusy(false);}}
 async function pause(){if(!state?.open_id||busy)return;setBusy(true);setError("");try{const {data,error}=await sb.rpc("naxa_personal_attendance_pause",{p_session:state.open_id,p_resume:state.pause_active===true});if(error||data!==true)throw Error();await refresh();}catch{setError("Pause non enregistrée. Actualisez votre état.");}finally{setBusy(false);}}
 if(!state)return null;
 return <section id="pointage" className="carte mt-4 space-y-3"><h2 className="font-bold">Mon pointage individuel</h2><p>{state.open_id?(state.pause_active?"En pause":"Service en cours"):"Aucun service ouvert"}</p>{state.started_at&&<p>Début : {new Date(state.started_at).toLocaleString("fr-CM")}</p>}<button type="button" className="btn btn-vert" disabled={busy||(!state.eligible&&!state.open_id)} onClick={()=>void change()}>{busy?"Enregistrement…":state.open_id?"Terminer mon service":"Prendre mon service"}</button>{state.open_id&&<button type="button" className="btn btn-clair" disabled={busy||(!state.eligible&&!state.pause_active)} onClick={()=>void pause()}>{state.pause_active?"Reprendre mon service":"Prendre une pause"}</button>}{error&&<p role="alert">{error}</p>}<p className="text-sm">Indépendant de l’ouverture et de la clôture du tiroir de caisse.</p></section>;
}
