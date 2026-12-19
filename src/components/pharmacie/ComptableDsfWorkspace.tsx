"use client";

import {useEffect,useRef,useState} from "react";

const root="/api/v1/fiscal/dsf";
const portal="https://teledeclaration-dgi.cm/?d=DSF";
const guide="https://www.impots.cm/fr/document/guide-de-soumission-de-la-dsf-en-ligne";
type Template="normal"|"smt";
type Draft={id:string;exercise:number;declaration_type:string;created_at:string};
type DsfState={canEdit:boolean;canPrepare:boolean;preparations:Draft[]};
type Model={page:string;version:number;fieldCount:number};
type DraftMeta={models:Model[];coverage:{missing:number;allKnownPagesReviewed:boolean}};
type Page={
  model:Model & {fields:{path:string;kind:"number"|"string";required:boolean}[]};
  revision:number;
  values:Record<string,string|number>;
  proposalToken:string;
  overrideReason?:string;
  missing:string[];evidenceMissing:string[];arithmeticChecks:{status:string}[];
  locallyReviewed:boolean;
};
type Workbook={id:string;exercise:number;template_id:Template;naxa_dsf_workbook_reviews:object[]|object|null;metadata:{
  sheetCount:number;cachedErrors:number;formulaDifferences:number;compared:boolean;
  arithmetic?:{mismatch:number;missing:number};statementChecks?:{mismatch:number};reconciliation?:{mismatch:number}
}};
type AnnexDecision={name:string;decision:"applicable"|"excluded";evidence:string;amounts?:{annex:string;ledger:string}};
type Annex={id:string;names:string[];revision:number;decisions:AnnexDecision[];sealed:boolean};
const cls="min-h-11 w-fit rounded-lg border border-slate-300 px-3 py-2 font-semibold disabled:opacity-50";
const inputClass="min-h-11 w-full rounded-lg border border-slate-300 px-3";
const panel="space-y-4 rounded-xl border border-slate-200 bg-white p-4 sm:p-5";
const knownLabels:Record<string,string>={desigEntite:"Raison sociale",numerodIdent:"NIU",exerciceClos:"Date de clôture",
  dureeMois:"Durée de l’exercice (mois)",commentaire:"Commentaire"};
const nice=(id:string)=>id==="normal" || id==="dsf"?"Normal":id==="smt" || id==="dsfstp"?"SMT":id;
const reviewed=(x:Workbook)=>Array.isArray(x.naxa_dsf_workbook_reviews)
  ? x.naxa_dsf_workbook_reviews.length>0 : x.naxa_dsf_workbook_reviews!==null;
const labels:Record<string,string>={
  DSF_EVIDENCE_INVALID:"Vérifiez les références de justificatifs saisies.",
  AUTH_REQUIRED:"Reconnectez-vous pour reprendre ce dossier.",
  ACCESS_DENIED:"Vous n’avez pas accès à ce dossier, ou vos droits ont changé.",
  DSF_TEMPLATE_NOT_INSTALLED:"Le modèle n’est pas disponible dans l’espace sécurisé. Contactez l’administrateur.",
  DSF_ACCOUNTING_INCOMPLETE:"La comptabilité de cet exercice doit être complétée avant de préparer le dossier.",
  DSF_ACCOUNTING_SOURCE_UNAVAILABLE:"Les données comptables ne sont pas disponibles pour cet exercice.",
  DSF_STALE_REVISION:"Une autre révision existe. Copiez vos corrections avant de recharger.",
  DSF_PREFILL_CHANGED:"Les données ont changé. Copiez vos corrections avant d’actualiser.",
  DSF_REQUIRED_FIELDS_MISSING:"Complétez les champs requis avant de confirmer la relecture.",
  DSF_DOCUMENT_EVIDENCE_REQUIRED:"Ajoutez les références des justificatifs requis.",
  DSF_TOTAL_RECONCILIATION_REQUIRED:"Rapprochez les montants signalés avant de confirmer la relecture.",
  DSF_ANNEX_CONFLICT:"Une autre révision des annexes existe. Conservez vos notes avant de recharger.",
  DSF_ANNEX_INCOMPLETE:"Vérifiez toutes les annexes.",
  DSF_ANNEX_MISMATCH:"Les montants d’annexe et du dossier comptable doivent correspondre.",
  DSF_WORKBOOK_REVIEW_REQUIRED:"Le classeur présente des contrôles non résolus. Corrigez, recalculez dans Excel, puis importez-le à nouveau.",
  DSF_WORKBOOK_INTEGRITY:"Le classeur ne correspond plus à la version enregistrée.",
};
const integer=/^(0|-?[1-9][0-9]{0,14})$/;
function errorText(e:unknown){const code=e instanceof Error?e.message:"";return labels[code]??"L’opération n’a pas été confirmée. Actualisez avant de réessayer.";}
async function api<T>(path:string,init?:RequestInit):Promise<T>{
  const response=await fetch(path,{cache:"no-store",credentials:"same-origin",...init});
  const data=await response.json();
  if(!response.ok) throw new Error(data?.code??"");
  return data as T;
}

export function ComptableDsfWorkspace({pharmacy}:{pharmacy:string}){
  const [workspace,setWorkspace]=useState<DsfState|null>(null);
  const [workbooks,setWorkbooks]=useState<Workbook[]>([]);
  const [year,setYear]=useState("");
  const [template,setTemplate]=useState<Template>("normal");
  const [active,setActive]=useState<Draft|null>(null);
  const [meta,setMeta]=useState<DraftMeta|null>(null);
  const [page,setPage]=useState<Page|null>(null);
  const [values,setValues]=useState<Record<string,string>>({});
  const [references,setReferences]=useState<Record<string,string>>({});
  const [reason,setReason]=useState("");
  const [pageConfirm,setPageConfirm]=useState(false);
  const [dirty,setDirty]=useState(false);
  const [file,setFile]=useState<File|null>(null);
  const input=useRef<HTMLInputElement>(null);
  const [importConfirm,setImportConfirm]=useState(false);
  const [annex,setAnnex]=useState<Annex|null>(null);
  const [annexIndex,setAnnexIndex]=useState(0);
  const [annexDirty,setAnnexDirty]=useState(false);
  const [reviewConfirm,setReviewConfirm]=useState(false);
  const [busy,setBusy]=useState(false);
  const lock=useRef(false);
  const [errors,setErrors]=useState("");
  const [notice,setNotice]=useState("");
  const exercise=Number(year);
  const validYear=/^\d{4}$/.test(year)&&exercise>=2000&&exercise<=2100;
  const write=workspace?.canPrepare===true;
  const workbookUrl=(action:string,extra:Record<string,string>={}) =>
    root+"/workbooks?"+new URLSearchParams({pharmacy,action,...extra});
  const draftUrl=root+"?"+new URLSearchParams({pharmacy});
  const json=(body:unknown):RequestInit=>({method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(body)});
  const draftAction=<T,>(action:string,rest:Record<string,unknown>={})=>api<T>(draftUrl,json({action,...rest}));
  async function refresh(){
    const [d,b]=await Promise.all([api<DsfState>(draftUrl),api<{imports:Workbook[]}>(workbookUrl("list"))]);
    if(d.canPrepare!==true){setFile(null);setImportConfirm(false);}
    setWorkspace(d);setWorkbooks(b.imports);
  }
  async function run(operation:()=>Promise<void>){
    if(lock.current)return;
    lock.current=true;setBusy(true);setErrors("");setNotice("");
    try {await operation();} catch(e){
      if(e instanceof Error&&["AUTH_REQUIRED","AUTH_INVALID","ACCESS_DENIED"].includes(e.message)) {
        setWorkspace(null);setActive(null);setMeta(null);setPage(null);setAnnex(null);setWorkbooks([]);
        setFile(null);setImportConfirm(false);setValues({});setReferences({});setReason("");setDirty(false);setAnnexDirty(false);
        if(input.current)input.current.value="";
      }
      setErrors(errorText(e));
    }
    finally {lock.current=false;setBusy(false);}
  }
  useEffect(()=>{void run(refresh);},[pharmacy]); // A new active pharmacy remounts the whole workspace.
  async function pickDraft(d:Draft){
    if(dirty&&!window.confirm("Fermer cette page sans enregistrer les corrections ?")) return;
    const next=await draftAction<DraftMeta>("models",{preparationId:d.id});
    setActive(d);setMeta(next);setPage(null);setDirty(false);setPageConfirm(false);
  }
  function showPage(next:Page){
    setPage(next);
    setValues(Object.fromEntries(Object.entries(next.values).map(([k,v])=>[k,String(v)])));
    setReason(next.overrideReason??"");
    setReferences({});setPageConfirm(false);setDirty(false);
  }
  async function pickPage(m:Model){
    if(!active || (dirty&&!window.confirm("Fermer cette page sans enregistrer les corrections ?")))return;
    showPage(await draftAction<Page>("load_page",{preparationId:active.id,page:m.page,version:m.version}));
  }
  async function writePage(action:"save_page"|"review_page"){
    if(!write || !active || !page || (action==="review_page"&&(dirty||!pageConfirm)))return;
    showPage(await draftAction<Page>(action,{preparationId:active.id,page:page.model.page,version:page.model.version,
      revision:page.revision,proposalToken:page.proposalToken,values,overrideReason:reason,
      documentReferences:Object.fromEntries(Object.entries(references).filter(([,v])=>v.trim())),confirm:pageConfirm}));
    setNotice(action==="review_page"?"Page relue dans NAXA+.":"Brouillon enregistré.");
  }
  async function chooseAnnex(id:string){
    if(annexDirty&&!window.confirm("Abandonner les modifications d’annexe non enregistrées ?"))return;
    const value=await api<Annex>(workbookUrl("annexes",{id}));
    setAnnex(value);setAnnexIndex(0);setAnnexDirty(false);setReviewConfirm(false);
  }
  function editAnnex(change:Partial<AnnexDecision>){
    if(!annex || !write || annex.sealed)return;
    const name=annex.names[annexIndex];
    const row=annex.decisions.find(x=>x.name===name)??{name,evidence:"",decision:"applicable" as const};
    const next={...row,...change};
    setAnnex({...annex,decisions:[...annex.decisions.filter(x=>x.name!==name),next]});
    setAnnexDirty(true);setReviewConfirm(false);
  }
  function annexValid(a:AnnexDecision){
    return a.evidence.trim().length>=3 && (!a.amounts ||
      a.decision==="applicable"&&integer.test(a.amounts.annex)&&integer.test(a.amounts.ledger));
  }
  async function saveAnnex(review:boolean){
    if(!annex || annex.sealed || !write || (review&&!reviewConfirm))return;
    const result=await api<{revision:number;locallyReviewed:boolean}>(workbookUrl(review?"review":"save_annexes",
      {id:annex.id,confirm:"true"}),json({revision:annex.revision,decisions:annex.decisions}));
    setAnnex({...annex,revision:result.revision,sealed:result.locallyReviewed});setAnnexDirty(false);setReviewConfirm(false);
    await refresh();setNotice(review?"Classeur relu dans NAXA+. Aucun dépôt n’a été effectué.":"Brouillon des annexes enregistré.");
  }
  async function downloadWorkbook(kind:"template"|"download",type:Template,id?:string){
    const response=await fetch(workbookUrl(kind,kind==="template"?{template:type}:{id:id??""}),
      {cache:"no-store",credentials:"same-origin"});
    if(!response.ok){const value=await response.json();throw new Error(value?.code??"");}
    if(!response.headers.get("Content-Type")?.startsWith("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
      throw new Error("DSF_WORKBOOK_INTEGRITY");
    const url=URL.createObjectURL(await response.blob());
    const button=document.createElement("a");
    button.href=url;
    button.download=type==="normal"?"DSF_Normal.xlsx":"DSF_SMT.xlsx";
    document.body.append(button);button.click();button.remove();
    window.setTimeout(()=>URL.revokeObjectURL(url),0);
  }
  const annexName=annex?.names[annexIndex];
  const editableDecision=annex?.decisions.find(x=>x.name===annexName);
  const invalidAnnex=annex?.decisions.some(x=>!annexValid(x))??false;
  return <main className="mx-auto max-w-5xl space-y-5 pb-16" aria-busy={busy}>
    <header className="space-y-2">
      <p className="font-semibold text-emerald-800">Comptabilité</p><h1 className="text-3xl font-black">Déclaration fiscale (DSF)</h1>
      <p>Préparez le dossier, relisez le classeur, puis effectuez vous-même le dépôt sur le portail DGI.</p>
      <p className="text-sm text-slate-600">Les modèles intégrés sont datés du 9 mars 2021. Vérifiez leur acceptation pour l’exercice concerné auprès de la DGI.</p>
    </header>
    {busy&&<p role="status">Chargement en cours…</p>}
    {errors&&<p role="alert" className="rounded-lg bg-red-50 p-3 text-red-900">{errors}</p>}
    {notice&&<p role="status" className="rounded-lg bg-emerald-50 p-3 text-emerald-950">{notice}</p>}
    <section className={panel} aria-label="Préparation de l’exercice">
      <h2 className="text-xl font-bold">1. Préparer le dossier</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        <label>Exercice fiscal <input className={inputClass} value={year} inputMode="numeric" maxLength={4}
          onChange={e=>{setYear(e.target.value);setImportConfirm(false);}} disabled={busy}/></label>
        <label>Régime <select className={inputClass} value={template} onChange={e=>{setTemplate(e.target.value as Template);setFile(null);setImportConfirm(false);if(input.current)input.current.value="";}} disabled={busy}>
          <option value="normal">Normal</option><option value="smt">SMT</option></select></label>
      </div>
      <div className="flex flex-wrap gap-2">
        <button className={cls} type="button" disabled={busy||!write||!validYear} onClick={()=>void run(async()=>{
          if(dirty&&!window.confirm("Préparer un autre dossier sans enregistrer la page ouverte ?"))return;
          const {id}=await draftAction<{id:string}>("prepare",{year:exercise,type:template==="normal"?"dsf":"dsfstp"});
          await refresh();
          const d={id,exercise,declaration_type:template==="normal"?"dsf":"dsfstp",created_at:""};
          const pages=await draftAction<DraftMeta>("models",{preparationId:id});
          setActive(d);setMeta(pages);setPage(null);setDirty(false);setPageConfirm(false);
          setNotice("Dossier préparé depuis la comptabilité.");
        })}>Préparer depuis la comptabilité</button>
        <button className={cls} type="button" disabled={busy} onClick={()=>void run(refresh)}>Actualiser la liste</button>
      </div>
      {workspace&&!write&&<p>Consultation uniquement : votre accès ne permet pas de modifier ce dossier.</p>}
      {workspace?.preparations.length===0&&<p>Aucun brouillon pour cette pharmacie.</p>}
      <ul>{workspace?.preparations.map(d=><li key={d.id}>
        <button className={cls} type="button" aria-pressed={active?.id===d.id} disabled={busy} onClick={()=>void run(()=>pickDraft(d))}>
          Ouvrir le dossier {d.exercise} · {nice(d.declaration_type)}</button></li>)}</ul>
      {meta&&active&&<div className="space-y-3">
        <p className="font-semibold">Dossier {active.exercise} · {nice(active.declaration_type)}</p>
        <p>{meta.coverage.missing} renseignement(s) manquant(s) dans les pages répertoriées.</p>
        <label>Page du dossier <select className={inputClass} value={page?String(page.model.version)+":"+page.model.page:""} disabled={busy}
          onChange={e=>{const selected=meta.models.find(m=>m.version+":"+m.page===e.target.value);if(selected)void run(()=>pickPage(selected));}}>
          <option value="">Choisir une page</option>{meta.models.map(m=><option key={m.version+":"+m.page} value={m.version+":"+m.page}>
            {m.page.replace(/^note/i,"Note ")} · {m.fieldCount} champs</option>)}</select></label>
      </div>}
      {page&&<div className="space-y-3 border-t pt-4">
        <p>{page.locallyReviewed&&!dirty?"Page relue dans NAXA+.":"Page à relire."} {page.missing.length} champ(s) requis manquant(s) · {page.evidenceMissing.length} justificatif(s) à vérifier.</p>
        {page.arithmeticChecks.some(x=>x.status!=="matched")&&<p>Des écarts de montants restent à rapprocher.</p>}
        <div className="grid max-h-[32rem] gap-3 overflow-y-auto p-1 sm:grid-cols-2">
          {page.model.fields.map(field=><div key={field.path}><label className="block">
            {knownLabels[field.path]??"Repère du formulaire : "+field.path}{field.required?" (requis)":""}
            <input className={inputClass} value={values[field.path]??""} inputMode={field.kind==="number"?"decimal":undefined}
              disabled={busy||!write} onChange={e=>{setValues({...values,[field.path]:e.target.value});setDirty(true);setPageConfirm(false);}}/>
          </label>
          {page.evidenceMissing.includes(field.path)&&<label>Référence du justificatif
            <input className={inputClass} value={references[field.path]??""} disabled={busy||!write}
              onChange={e=>{setReferences({...references,[field.path]:e.target.value});setDirty(true);}}/></label>}</div>)}
        </div>
        {write&&<>
          <label>Motif d’une correction des valeurs proposées <input className={inputClass} value={reason} disabled={busy}
            onChange={e=>{setReason(e.target.value);setDirty(true);setPageConfirm(false);}}/></label>
          <div className="flex flex-wrap items-center gap-2">
            <button className={cls} type="button" disabled={busy||(!dirty&&page.revision>0)} onClick={()=>void run(()=>writePage("save_page"))}>Enregistrer le brouillon de la page</button>
            <label><input type="checkbox" checked={pageConfirm} disabled={busy||dirty||page.revision<1}
              onChange={e=>setPageConfirm(e.target.checked)}/> J’ai relu la page enregistrée</label>
            <button className={cls} type="button" disabled={busy||dirty||!pageConfirm||page.revision<1} onClick={()=>void run(()=>writePage("review_page"))}>Confirmer la relecture de la page</button>
          </div>
        </>}
      </div>}
    </section>
    <section className={panel} aria-label="Classeur et annexes">
      <h2 className="text-xl font-bold">2. Contrôler le classeur et les annexes</h2>
      <p>Téléchargez le modèle de référence, complétez-le et recalculez-le dans Excel. Le brouillon NAXA+ n’est pas converti automatiquement en classeur accepté par la DGI.</p>
      <button className={cls} type="button" disabled={busy||!workspace} onClick={()=>void run(()=>downloadWorkbook("template",template))}>Télécharger le modèle {nice(template)}</button>
      {write&&<div className="space-y-3">
        <label className="block">Classeur {nice(template)} rempli <input ref={input} className={inputClass} type="file" accept=".xlsx"
          disabled={busy} onChange={e=>{setFile(e.target.files?.[0]??null);setImportConfirm(false);}}/></label>
        <label className="block"><input type="checkbox" checked={importConfirm} disabled={busy}
          onChange={e=>setImportConfirm(e.target.checked)}/> J’ai vérifié le régime, l’exercice et le recalcul Excel.</label>
        <button className={cls} type="button" disabled={busy||!validYear||!file||!importConfirm} onClick={()=>void run(async()=>{
          if(!file||!importConfirm||!validYear)return;
          await api(workbookUrl("upload",{template,year,confirm:"true"}),{method:"POST",body:file,headers:{"Content-Type":"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"}});
          setFile(null);setImportConfirm(false);if(input.current)input.current.value="";
          await refresh();setNotice("Classeur importé dans l’espace sécurisé.");
        })}>Importer le classeur pour contrôle</button>
      </div>}
      <ul className="space-y-3">{workbooks.map(w=><li className="space-y-2 border-t pt-3" key={w.id}>
        <h3 className="font-bold">{w.exercise} · {nice(w.template_id)} · {reviewed(w)?"Relu dans NAXA+":"À relire"}</h3>
        <p>{w.metadata.sheetCount} feuilles · {w.metadata.cachedErrors} erreur(s) Excel · {w.metadata.formulaDifferences} différence(s) de formule</p>
        <p>Écarts détectés : calculs {w.metadata.arithmetic?.mismatch??"non vérifiés"}, états financiers {w.metadata.statementChecks?.mismatch??"non vérifiés"}, rapports entre annexes {w.metadata.reconciliation?.mismatch??"non vérifiés"}.</p>
        <div className="flex flex-wrap gap-2"><button type="button" className={cls} disabled={busy} onClick={()=>void run(()=>chooseAnnex(w.id))}>Examiner les annexes</button>
        <button className={cls} type="button" disabled={busy} onClick={()=>void run(()=>downloadWorkbook("download",w.template_id,w.id))}>{reviewed(w)?"Télécharger le classeur relu":"Récupérer le classeur importé"}</button></div>
      </li>)}</ul>
      {workspace&&workbooks.length===0&&<p>Aucun classeur importé.</p>}
      {annex&&annexName&&<div className="space-y-3 border-t pt-4">
        <h3 className="font-bold">Relecture des annexes · {annex.decisions.filter(annexValid).length}/{annex.names.length}</h3>
        <label>Annexe <select className={inputClass} value={annexIndex} disabled={busy}
          onChange={e=>setAnnexIndex(Number(e.target.value))}>{annex.names.map((name,i)=><option key={name} value={i}>{name}</option>)}</select></label>
        <label>Décision <select className={inputClass} value={editableDecision?.decision??""} disabled={busy||!write||annex.sealed}
          onChange={e=>{if(e.target.value==="applicable"||e.target.value==="excluded")editAnnex({decision:e.target.value,amounts:undefined});}}>
          <option value="">Choisir</option><option value="applicable">Applicable</option><option value="excluded">Non applicable</option></select></label>
        <label>Justificatif ou motif <input maxLength={300} className={inputClass} value={editableDecision?.evidence??""}
          disabled={busy||!write||annex.sealed} onChange={e=>editAnnex({evidence:e.target.value})}/></label>
        {editableDecision?.decision==="applicable"&&<div className="grid gap-3 sm:grid-cols-2">
          {(["annex","ledger"] as const).map(key=><label key={key}>{key==="annex"?"Montant de l’annexe":"Montant comptable"}
            <input className={inputClass} inputMode="numeric" value={editableDecision.amounts?.[key]??""} disabled={busy||!write||annex.sealed}
              onChange={e=>{const part={annex:editableDecision.amounts?.annex??"",ledger:editableDecision.amounts?.ledger??"",[key]:e.target.value};
                editAnnex({amounts:part.annex||part.ledger?part:undefined});}}/></label>)}</div>}
        {write&&!annex.sealed&&<div className="space-y-2">
          <button type="button" className={cls} disabled={busy||!annexDirty||invalidAnnex} onClick={()=>void run(()=>saveAnnex(false))}>Enregistrer le brouillon des annexes</button>
          <label className="block"><input type="checkbox" checked={reviewConfirm} disabled={busy||invalidAnnex||annex.decisions.length!==annex.names.length}
            onChange={e=>setReviewConfirm(e.target.checked)}/> J’ai vérifié l’identité, l’exercice, le modèle, le recalcul et les rapprochements.</label>
          <button type="button" className={cls} disabled={busy||!reviewConfirm||invalidAnnex||annex.decisions.length!==annex.names.length}
            onClick={()=>void run(()=>saveAnnex(true))}>Confirmer la relecture du classeur</button>
        </div>}
      </div>}
    </section>
    <section className={panel} aria-label="Dépôt manuel">
      <h2 className="text-xl font-bold">3. Déposer la déclaration sur le portail DGI</h2>
      <p>Le dépôt s’effectue directement sur le portail DGI avec votre compte fiscal. NAXA+ ne transmet aucun document et n’indique pas que la déclaration est déposée.</p>
      {workbooks.some(reviewed)?<a className={cls+" inline-block"} href={portal} target="_blank" rel="noopener noreferrer">Ouvrir le portail DGI</a>
        :<p>Le lien de dépôt s’affiche après la relecture d’un classeur dans cet espace.</p>}
      {" "}<a href={guide} target="_blank" rel="noopener noreferrer" className="underline">Consulter le guide de la DGI</a>
    </section>
  </main>;
}
