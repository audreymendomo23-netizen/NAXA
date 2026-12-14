"use client";
import {useCallback,useEffect,useMemo,useState} from "react";
import {supabaseBrowser} from "@/lib/supabase/client";
type State={eligible:boolean;role_code:string;open_id:string|null;started_at:string|null};
export default function PersonalAttendance(){
 const sb=useMemo(()=>supabaseBrowser(),[]);const [state,setState]=useState<State|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState("");
 const refresh=useCallback(async()=>{const {data,error}=await sb.rpc("naxa_personal_attendance_state");if(!error)setState(data as State|null);},[sb]);
 useEffect(()=>{void refresh();},[refresh]);
 async function change(){if(!state||busy)return;setBusy(true);setError("");try{const {error}=state.open_id?await sb.rpc("naxa_personal_attendance_end",{p_session:state.open_id}):await sb.rpc("naxa_personal_attendance_start");if(error)throw Error();await refresh();}catch{setError("Pointage refusé ou indisponible. Actualisez et vérifiez votre poste actif.");}finally{setBusy(false);}}
 if(!state)return null;
 return <section id="pointage" className="carte mt-4 space-y-3"><h2 className="font-bold">Mon pointage individuel</h2><p>{state.open_id?"Service en cours":"Aucun service ouvert"}</p>{state.started_at&&<p>Début : {new Date(state.started_at).toLocaleString("fr-CM")}</p>}<button type="button" className="btn btn-vert" disabled={busy||(!state.eligible&&!state.open_id)} onClick={()=>void change()}>{busy?"Enregistrement…":state.open_id?"Terminer mon service":"Prendre mon service"}</button>{error&&<p role="alert">{error}</p>}<p className="text-sm">Indépendant de l’ouverture et de la clôture du tiroir de caisse.</p></section>;
}
