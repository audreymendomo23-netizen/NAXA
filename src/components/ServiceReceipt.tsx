"use client";
import {useMemo,useState} from "react";
import {supabaseBrowser} from "@/lib/supabase/client";
export default function ServiceReceipt({id,acknowledged}:{id:string;acknowledged:boolean}){
 const sb=useMemo(()=>supabaseBrowser(),[]);const [done,setDone]=useState(acknowledged),[busy,setBusy]=useState(false),[error,setError]=useState(false);
 async function confirm(){setBusy(true);setError(false);try{const {data,error}=await sb.rpc("naxa_service_report_ack",{p_report:id});if(error||data!==true)throw Error();setDone(true);}catch{setError(true);}finally{setBusy(false);}}
 return <section className="carte"><h2 className="font-bold">Accusé de réception du rapport</h2>{done?<p role="status">Lecture confirmée.</p>:<button type="button" className="btn btn-vert" disabled={busy} onClick={()=>void confirm()}>{busy?"Enregistrement…":"Confirmer la lecture"}</button>}{error&&<p role="alert">Confirmation non enregistrée. Réessayez.</p>}</section>;
}
