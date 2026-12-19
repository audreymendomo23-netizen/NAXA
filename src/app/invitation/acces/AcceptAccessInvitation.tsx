"use client";
import { useEffect, useState } from "react";
const key="naxa-pending-access-invitation";
const back="/invitation/acces";
const tokenPattern=/^[a-f0-9]{64}$/;
const locations:Record<string,string>={pharmacy:"/pharmacie",partner:"/partenaire/catalogue",medical_exams:"/centre-examens"};
export default function AcceptAccessInvitation({email}:{email:string|null}) {
  const [token,setToken]=useState<string|null>(null),[ready,setReady]=useState(false),[busy,setBusy]=useState(false);
  const [issue,setIssue]=useState(""),[accepted,setAccepted]=useState<string|null>(null);
  useEffect(()=>{
    const url=new URL(location.href);
    const supplied=url.searchParams.get("token") || new URLSearchParams(url.hash.slice(1)).get("token");
    if(supplied!==null) {
      if(tokenPattern.test(supplied)){try{sessionStorage.setItem(key,supplied);}catch{}setToken(supplied);}
      else {try{sessionStorage.removeItem(key);}catch{}setToken(null);}
      history.replaceState(history.state,"",back);
    } else {
      try {const saved=sessionStorage.getItem(key);if(saved && tokenPattern.test(saved))setToken(saved);}catch{}
    }
    setReady(true);
  },[]);
  async function accept() {
    if(!token || busy || !email) return;
    setBusy(true);setIssue("");
    try{
      const response=await fetch("/api/invitations/accept",{method:"POST",cache:"no-store",
        headers:{"Content-Type":"application/json"},body:JSON.stringify({token})});
      if(response.status===401){setIssue("Reconnectez-vous avec le compte destinataire de l’invitation.");return;}
      if(response.status===403 || response.status===400){setIssue("Cette invitation ne peut pas être acceptée. Vérifiez le compte utilisé, le lien et sa durée de validité.");return;}
      if(!response.ok) throw Error("not confirmed");
      const result=await response.json();
      if(result.accepted!==true || !Object.hasOwn(locations,result.workspace)) throw Error("not confirmed");
      try{sessionStorage.removeItem(key);}catch{}
      setAccepted(locations[result.workspace]);
    }catch{setIssue("L’acceptation n’a pas pu être confirmée. Réessayez.");}
    finally{setBusy(false);}
  }
  if(!ready) return <p role="status">Ouverture de l’invitation…</p>;
  if(accepted) return <div className="space-y-3"><p role="status">Invitation acceptée.</p><a className="btn btn-vert" href={accepted}>Ouvrir mon espace</a></div>;
  if(!token) return <p role="alert">Le lien d’invitation est manquant ou invalide. Rouvrez le lien reçu.</p>;
  const connection="/connexion?retour="+encodeURIComponent(back);
  if(!email)return <div className="space-y-3"><p>Connectez-vous avec l’adresse e-mail à laquelle l’invitation a été envoyée. Si vous n’avez pas encore de compte, utilisez cette même adresse pour le créer.</p><div className="flex flex-wrap gap-3"><a className="btn btn-vert" href={connection}>Se connecter</a><a className="min-h-11 underline" href={"/creation-compte?retour="+encodeURIComponent(back)}>Créer un compte</a></div><p className="text-sm">Si nécessaire, rouvrez votre invitation après avoir confirmé votre adresse.</p></div>;
  return <div className="space-y-3"><p>Compte connecté : <strong className="break-all">{email}</strong></p><p>Vérifiez qu’il correspond au destinataire de l’invitation avant d’accepter.</p>
    {issue&&<p role="alert" className="text-red-800">{issue}</p>}
    <button type="button" className="btn btn-vert min-h-11" disabled={busy} onClick={()=>void accept()}>{busy?"Acceptation en cours…":"Accepter l’invitation"}</button>
  </div>;
}
