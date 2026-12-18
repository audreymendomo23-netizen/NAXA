import * as XLSX from "xlsx";
import {DsfError} from "./transport";
export const workbookMime="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
export const maxWorkbookBytes=6*1024*1024;
export const workbookTemplates={
 normal:{id:"normal",filename:"DSF_Normal_VEROUILLE-09-03-2021.xlsx",sha256:"62ab79a85e4e8fc0681c0be3a3b20dbb31304e8eeb28dd2b6e2eae43a26e220a",bytes:2464348,originalFormulas:1448,originalCachedErrors:20,sheets:["ENTETE","SOMMAIRE","PAGE DE GARDE","INFORMATIONS GENERALES","Fiche R1","Fiche R2","Fiche R3","STATISTIQUES ET SYNTHESES","GRILLE D'ANALYSE DES NOTES","BILAN PAYSAGE","COMPTE DE RESULTAT","TABLEAU DES FLUX DE TRESORERIE","Note 1 ","NOTE 2","NOTE 3A","NOTE 3B","NOTE  3C","CO1-NOTE 3C ","NOTE 3D ","NOTE 3E ","NOTE 3F ","NOTE 4 ","NOTE 5 ","NOTE 6 ","NOTE 7 ","NOTE 8 ","NOTE 9 ","NOTE 10 ","NOTE 11 ","NOTE 12 ","NOTE 13 ","NOTE 14   ","NOTE 15A  ","NOTE 15B ","NOTE 16A ","NOTE 17  ","C1-NOTE 17 ","NOTE 19 ","NOTE 20 ","NOTE 23","NOTE 24","NOTE 25","C1-NOTE 25","C2-NOTE 25","NOTE 26","NOTE 28","C1-NOTE 28","C2-NOTE 28","NOTE 29","NOTE 30","NOTE 31","NOTE 32","NOTE 33","NOTE 34","NOTES STAT SOCIALE ET ENVI","NOTE 16B","NOTE 16B BIS","NOTE 16C","NOTE 18","NOTE 27A","C1-NOTE 27A","NOTE 27B","NOTE 35","NOTES STAT A CARACTERE COMMERCI","NOTE 21","NOTE 22","AUTRES ANNEXES FISCA","CF1","CF1 BIS","CF1 TER","CF1 QUATER","CF2","CF2 BIS","CF2  TER"]},
 smt:{id:"smt",filename:"DSF_SMT_VEROUILLE-09-03-2021.xlsx",sha256:"ae9715e11e629ba3212f3a9215a8875d51d64488f4457bd7e06a44e085ba8204",bytes:160960,originalFormulas:272,originalCachedErrors:0,sheets:["ENTETE","Sommaire","PAGE DE GARDE","INFORMATIONS GENERALES","FICHE R1","FICHE R2","FICHE R3","ETATS FINANCIERS","GRILLE D'ANALYSE","MOD BILAN","NOTE 1","NOTE 2","NOTE 3","NOTE 4","NOTE 5","NOTE 6","ANNEXES","T1 IMMOBILISATIONS","T1 BIS AMORTISSEMENT","T1 TER AMORTISSEMENT (ARD)","T2 CESSION ET IMMOBILISATION","T3 IMMO FINANCIERE","T4 EXTRAIT BALANCE FOURNISSEURS","T5","T6","T7","T8","T9"]}
} as const;
export type WorkbookTemplate=typeof workbookTemplates[keyof typeof workbookTemplates];
const fail=(code="DSF_WORKBOOK_INVALID",status=422)=>new DsfError(code,status);
export function workbookTemplate(v:unknown):WorkbookTemplate{if(v!=="normal"&&v!=="smt")throw fail("DSF_TEMPLATE_INVALID",400);return workbookTemplates[v]}
export async function workbookDigest(bytes:Uint8Array){return Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256",new Uint8Array(bytes))),x=>x.toString(16).padStart(2,"0")).join("")}
export async function verifyOriginal(bytes:Uint8Array,t:WorkbookTemplate){if(bytes.length!==t.bytes||await workbookDigest(bytes)!==t.sha256)throw fail("DSF_TEMPLATE_HASH_MISMATCH");return bytes}
export async function readWorkbookBody(request:Request|Response,max=maxWorkbookBytes){
 if(Number(request.headers.get("content-length")??"0")>max)throw fail("DSF_WORKBOOK_TOO_LARGE",413);
 const reader=request.body?.getReader();if(!reader)throw fail();
 let size=0;const chunks:Uint8Array[]=[];
 try{for(;;){const part=await reader.read();if(part.done)break;size+=part.value.length;if(size>max)throw fail("DSF_WORKBOOK_TOO_LARGE",413);chunks.push(part.value)}}catch(e){await reader.cancel().catch(()=>{});throw e}
 if(!size)throw fail();const bytes=new Uint8Array(size);let at=0;for(const c of chunks){bytes.set(c,at);at+=c.length}return bytes;
}
// Central-directory bounds checked before calling the existing SheetJS parser.
// No encrypted/ZIP64/macro/embedded/external-link packages or path traversal.
export function checkWorkbookZip(bytes:Uint8Array){
 if(bytes.length<22||bytes.length>maxWorkbookBytes)throw fail();
 const d=new DataView(bytes.buffer,bytes.byteOffset,bytes.byteLength),u16=(n:number)=>d.getUint16(n,true),u32=(n:number)=>d.getUint32(n,true);
 let e=-1;for(let i=bytes.length-22;i>=Math.max(0,bytes.length-65557);i--)if(u32(i)===0x06054b50&&i+22+u16(i+20)===bytes.length){e=i;break}
 if(e<0||u16(e+4)!==0||u16(e+6)!==0||u16(e+8)!==u16(e+10))throw fail();
 const count=u16(e+10),start=u32(e+16),length=u32(e+12);
 if(!count||count>512||start+length!==e)throw fail();
 const names=new Set<string>(),ranges:{start:number;end:number;data:number;size:number;compressed:number;method:number;name:string}[]=[];let at=start,total=0;
 const decoder=new TextDecoder("utf-8",{fatal:true});
 for(let i=0;i<count;i++){
  if(at+46>e||u32(at)!==0x02014b50)throw fail();
  const flag=u16(at+8),method=u16(at+10),compressed=u32(at+20),size=u32(at+24),n=u16(at+28),extra=u16(at+30),comment=u16(at+32),local=u32(at+42);
  if((flag&0x2041)!==0||![0,8].includes(method)||u16(at+34)!==0||at+46+n+extra+comment>e||size>8*1024*1024||(total+=size)>32*1024*1024)throw fail();
  const name=decoder.decode(bytes.subarray(at+46,at+46+n)),key=name.toLowerCase();
  if(!name||name.startsWith("/")||name.includes("\\")||name.includes("\0")||name.split("/").includes("..")||names.has(key)||/vbaProject|externalLinks|embeddings\/|activeX\/|macrosheets\/|dialogsheets\//i.test(name))throw fail();
  names.add(key);
  if(local+30>start||u32(local)!==0x04034b50||u16(local+6)!==flag||u16(local+8)!==method)throw fail();
  const localNameLength=u16(local+26),localExtra=u16(local+28),data=local+30+localNameLength+localExtra;
  if(data>start||data+compressed>start||decoder.decode(bytes.subarray(local+30,local+30+localNameLength))!==name)throw fail();
  ranges.push({start:local,end:data+compressed,data,size,compressed,method,name});at+=46+n+extra+comment;
 }
 if(at!==e||!names.has("[content_types].xml")||!names.has("xl/workbook.xml"))throw fail();
 ranges.sort((a,b)=>a.start-b.start);if(ranges.some((v,i)=>i>0&&v.start<ranges[i-1].end))throw fail();
 return {entryCount:count,uncompressedBytes:total,entries:ranges};
}
async function attestInflation(bytes:Uint8Array,zip:ReturnType<typeof checkWorkbookZip>){
 for(const entry of zip.entries){
  const xml=/\.(xml|rels)$/i.test(entry.name),chunks:Uint8Array[]=[];
  const source=bytes.subarray(entry.data,entry.data+entry.compressed);
  if(entry.method===0&&source.length!==entry.size)throw fail();
  let length=0;
  if(entry.method===0){length=source.length;if(xml)chunks.push(source)}
  else{
   const reader=new Blob([new Uint8Array(source)]).stream().pipeThrough(new DecompressionStream("deflate-raw")).getReader();
   try{for(;;){const part=await reader.read();if(part.done)break;length+=part.value.length;if(length>entry.size)throw fail();if(xml)chunks.push(part.value)}}catch{await reader.cancel().catch(()=>{});throw fail()}
  }
  if(length!==entry.size)throw fail();
  if(xml){
   const decoder=new TextDecoder("utf-8",{fatal:true});let content="";
   try{for(const chunk of chunks)content+=decoder.decode(chunk,{stream:true});content+=decoder.decode()}catch{throw fail()}
   if(/<!DOCTYPE|<!ENTITY/i.test(content)||(/\.rels$/i.test(entry.name)&&/TargetMode\s*=\s*["']External["']/i.test(content)))throw fail();
  }
 }
}
export async function inspectWorkbook(bytes:Uint8Array,t:WorkbookTemplate,original?:Uint8Array){
 const zip=checkWorkbookZip(bytes),sha256=await workbookDigest(bytes);
 if(sha256===t.sha256)throw fail("DSF_WORKBOOK_UNFILLED");
 await attestInflation(bytes,zip);
 let book:XLSX.WorkBook;try{book=XLSX.read(bytes,{type:"array",cellFormula:true,cellHTML:false,cellText:false,cellStyles:false,sheetStubs:false,bookVBA:false})}catch{throw fail()}
 if(book.SheetNames.length!==t.sheets.length||book.SheetNames.some((n,i)=>n!==t.sheets[i]))throw fail("DSF_WORKBOOK_TEMPLATE_MISMATCH");
 const baseline=original?XLSX.read(await verifyOriginal(original,t),{type:"array",cellFormula:true,cellHTML:false,cellText:false,cellStyles:false,sheetStubs:false,bookVBA:false}):null;
 const sheets:{name:string;changes:number;formulaDifferences:number;errors:number}[]=[];
 let formulas=0,cachedErrors=0,cells=0;const errors:{sheet:string;cell:string}[]=[];
 for(const name of book.SheetNames){const sheet=book.Sheets[name];if(!sheet)throw fail();
  const before=baseline?.Sheets[name];
  if(baseline&&!before)throw fail("DSF_TEMPLATE_INVALID");
  const stat={name,changes:0,formulaDifferences:0,errors:0};
  sheets.push(stat);
  if(before)for(const key of Object.keys(before)){
   if(key.startsWith("!")||sheet[key])continue;
   if(before[key].f!=null||before[key].F!=null)stat.formulaDifferences++;
   else if(before[key].v!=null)stat.changes++;
  }
  for(const [address,raw] of Object.entries(sheet)){if(address.startsWith("!"))continue;if(++cells>1000000)throw fail();
   const c=raw as XLSX.CellObject;if(c.f)formulas++;
   if(before){
    const ref=before[address] as XLSX.CellObject|undefined;
    if(c.f!==ref?.f||c.F!==ref?.F)stat.formulaDifferences++;
    else if(c.f==null&&c.F==null&&(c.v!==ref?.v||c.t!==ref?.t))stat.changes++;
   }
   if(c.t==="e"){stat.errors++;cachedErrors++;if(errors.length<30)errors.push({sheet:name,cell:address})}
  }
 }
 // Structural screening is not recalculation, malware certification or DGI acceptance.
 if(baseline&&!sheets.some(s=>s.changes>0))throw fail("DSF_WORKBOOK_UNFILLED");
 const reconciliation=baseline?reconcileLinks(baseline,book,t):null;
 return {arithmetic:baseline?auditArithmetic(baseline,book):null,statementChecks:baseline?checkStatements(book,t):null,reconciliation,sheets,compared:!!baseline,formulaDifferences:sheets.reduce((n,s)=>n+s.formulaDifferences,0),sha256,bytes:bytes.length,sheetCount:book.SheetNames.length,formulas,cachedErrors,errors,formulaCountDiffers:formulas!==t.originalFormulas,entryCount:zip.entryCount,structureChecked:true,official:false,submitted:false};
}

export function annexSheets(t:WorkbookTemplate){
 return t.sheets.slice(t.id==="normal"?12:10).filter(name=>name!=="ANNEXES"&&name!=="AUTRES ANNEXES FISCA");
}
export function validateAnnexes(t:WorkbookTemplate,input:unknown,complete:boolean){
 if(!Array.isArray(input))throw fail("DSF_ANNEX_INVALID");
 const allowed=new Set<string>(annexSheets(t)),seen=new Set<string>();
 const result=input.map(raw=>{
  if(!raw||typeof raw.name!=="string"||!allowed.has(raw.name)||seen.has(raw.name)||
     !["applicable","excluded"].includes(raw.decision)||typeof raw.evidence!=="string"||
     raw.evidence.trim().length<3||raw.evidence.length>300||Array.from(raw.evidence as string).some(c=>c.charCodeAt(0)<32))throw fail("DSF_ANNEX_INVALID");
  seen.add(raw.name);
  const decision={name:raw.name as string,decision:raw.decision as string,evidence:raw.evidence.trim() as string};
  if(raw.amounts===undefined)return decision;
  const pair=raw.amounts;
  const amount=(v:unknown):v is string=>typeof v==="string"&&/^(?:0|-?[1-9][0-9]{0,14})$/.test(v);
  if(decision.decision!=="applicable"||!pair||!amount(pair.annex)||!amount(pair.ledger))throw fail("DSF_ANNEX_INVALID");
  const difference=(BigInt(pair.annex)-BigInt(pair.ledger)).toString();
  if(complete&&difference!=="0")throw fail("DSF_ANNEX_MISMATCH");
  return {...decision,amounts:{annex:pair.annex as string,ledger:pair.ledger as string,difference}};
 });
 if(complete&&seen.size!==allowed.size)throw fail("DSF_ANNEX_INCOMPLETE");
 return result;
}

// Only direct links from the pinned workbook. Never evaluate expressions from an import.
export function reconcileLinks(template:XLSX.WorkBook,book:XLSX.WorkBook,t:WorkbookTemplate){
 const statements=new Set(t.id==="normal"?["BILAN PAYSAGE","COMPTE DE RESULTAT"]:["MOD BILAN"]);
 const annexes=new Set<string>(annexSheets(t));
 const issues:{from:string;to:string;state:string}[]=[];
 let matched=0,missing=0,mismatch=0;
 for(const name of t.sheets){
  const original=template.Sheets[name];
  if(!original)throw fail("DSF_TEMPLATE_INVALID");
  for(const [address,cell] of Object.entries(original)){
   if(address.startsWith("!")||typeof cell?.f!=="string")continue;
   const link=/^\+?(?:'([^']+)'|([a-z0-9_]+))!\$?([A-Z]{1,3})\$?([1-9][0-9]{0,6})$/i.exec(cell.f);
   if(!link)continue;
   const target=link[1]||link[2],key=link[3].toUpperCase()+link[4];
   if(!(statements.has(name)&&annexes.has(target)||annexes.has(name)&&statements.has(target)))continue;
   const a=book.Sheets[name]?.[address],b=book.Sheets[target]?.[key];
   let state="";
   if(!a||a.f!==cell.f||!b||a.t!=="n"||b.t!=="n"||!Number.isSafeInteger(a.v)||!Number.isSafeInteger(b.v)){
    missing++;state="unverified";
   }else if(a.v!==b.v){mismatch++;state="mismatch"}else{matched++;continue}
   issues.push({from:name.trim()+"!"+address,to:target.trim()+"!"+key,state});
  }
 }
 issues.sort((a,b)=>Number(b.state==="mismatch")-Number(a.state==="mismatch"));
 return {matched,missing,mismatch,issues:issues.slice(0,10)};
}

// Address pairs are scoped to the two SHA-256-pinned layouts dated 09/03/2021.
// A missing or non-integral cached value cannot attest equality.
export function checkStatements(book:XLSX.WorkBook,t:WorkbookTemplate){
 const normal=t.id==="normal";
 const balance=normal?"BILAN PAYSAGE":"MOD BILAN",result=normal?"COMPTE DE RESULTAT":balance;
 const pairs=normal?
  [["balance","N","F40","K40"],["balance","N-1","G40","L40"],["result","N","K19","E52"],["result","N-1","L19","F52"]]:
  [["balance","N","E16","J16"],["balance","N-1","F16","K16"],["result","N","J12","E42"],["result","N-1","K12","F42"]];
 const rows=pairs.map(([kind,period,left,right])=>{
  const other=kind==="balance"?balance:result;
  const a=book.Sheets[balance]?.[left],b=book.Sheets[other]?.[right];
  const state=a?.t!=="n"||b?.t!=="n"||!Number.isSafeInteger(a.v)||!Number.isSafeInteger(b.v)?"unverified":a.v===b.v?"matched":"mismatch";
  return {kind,period,from:balance+"!"+left,to:other+"!"+right,state};
 });
 return {rows,mismatch:rows.filter(r=>r.state==="mismatch").length,missing:rows.filter(r=>r.state==="unverified").length};
}


type IntInputs=Record<string,bigint>;
// Exact exceptions in the two registered templates, including their original
// repeated conditions. No use of eval and no implied correction to the model.
const specialCalculations=new Map<string,(v:IntInputs)=>bigint|null>([
 ["+IF(L25+L10-L11<=0,0,L25+L10-L11)",v=>positive(v.L25+v.L10-v.L11)],
 ["+IF(L27=0,L11-L25,0)",v=>v.L27===BigInt(0)?v.L11-v.L25:BigInt(0)],
 ["+IF(L27-L39<0,0,L27-L39)",v=>positive(v.L27-v.L39)],
 ["IF(L41=0,L39+L28-L27,IF(L41=0,L39+L28,0))",v=>v.L41===BigInt(0)?v.L39+v.L28-v.L27:BigInt(0)],
 ["+IF(L41=0,L39+L28-L27,IF(L41=0,L39+L28,0))",v=>v.L41===BigInt(0)?v.L39+v.L28-v.L27:BigInt(0)],
 ["+IF(L10>0,L10+L25,IF(L25-ABS(L11)>0,L25-ABS(L11),0))",v=>v.L10>BigInt(0)?v.L10+v.L25:positive(v.L25-absolute(v.L11))],
 ['+IF((L11-L25)<0,"",L11-L25)',v=>v.L11<v.L25?null:v.L11-v.L25],
 ["+(N29+N30)-(N31+N32)",v=>v.N29+v.N30-v.N31-v.N32],
 ["+(M29-M30)-(M31-M32)",v=>v.M29-v.M30-v.M31+v.M32]
]);
function absolute(v:bigint){return v<BigInt(0)?-v:v}
function positive(v:bigint){return v<BigInt(0)?BigInt(0):v}

// Only parse the pinned original. Compare exact integer caches independently
// of Excel. Never execute imported expressions or silently zero blank inputs.
export function auditArithmetic(template:XLSX.WorkBook,book:XLSX.WorkBook){
 let matched=0,mismatch=0,missing=0,unsupported=0;
 const issues:string[]=[],pending:string[]=[];
 for(const sheet of template.SheetNames){
  const current=book.Sheets[sheet];
  const integer=(address:string)=>{
   const cell=current?.[address];
   return cell?.t==="n"&&typeof cell.v==="number"&&Number.isSafeInteger(cell.v)?BigInt(cell.v):null;
  };
  for(const [address,cell] of Object.entries(template.Sheets[sheet])){
   if(address.startsWith("!")||typeof cell?.f!=="string")continue;
   const expression=cell.f.replace(/\$/g,"").toUpperCase();
   let result=BigInt(0),complete=true;
   const sum=/^\+?SUM\(([A-Z]{1,3}[1-9]\d{0,6}):([A-Z]{1,3}[1-9]\d{0,6})\)$/.exec(expression);
   const product=/^\+?([A-Z]+\d+)\*([A-Z]+\d+)$/.exec(expression);
   const percent=/^IF\(([A-Z]+\d+)="","-",IF\(\1=0,"-",IF\(\1="-","-",100\*\(\(([A-Z]+\d+)(?:\+([A-Z]+\d+))?-([A-Z]+\d+)\)\/\1\)\)\)\)$/.exec(expression);
   const plain=/^\+\(([A-Z]+\d+)-([A-Z]+\d+)\)\/([A-Z]+\d+)$/.exec(expression);
   const ratio=plain?["",plain[3],plain[1],"",plain[2]]:percent??/^\+IF\(([A-Z]+\d+)=0,"",\(([A-Z]+\d+)(?:\+([A-Z]+\d+))?-([A-Z]+\d+)\)\/\1\)$/.exec(expression);
   const reference=/^\+?(?:'([^']+)'|([a-z0-9_]+))!\$?([A-Z]{1,3})\$?([1-9][0-9]{0,6})$/i.exec(cell.f);
   const special=specialCalculations.get(expression);
   const abs=/^\+([A-Z]+\d+)-ABS\(([A-Z]+\d+)\)-ABS\(([A-Z]+\d+)\)$/.exec(expression);
   if(special){
    const inputs:IntInputs={};
    for(const key of expression.match(/[A-Z]+\d+/g)??[]){
     const value=integer(key);
     if(value===null){complete=false;break}
     inputs[key]=value;
    }
    if(complete){
     const value=special(inputs);
     if(value===null)complete=false;
     else result=value;
    }
   }else if(abs){
    const a=integer(abs[1]),b=integer(abs[2]),c=integer(abs[3]);
    if(a===null||b===null||c===null)complete=false;
    else result=a-absolute(b)-absolute(c);
   }else if(/^(?:[+-]'[^']+'![A-Z]+\d+){2,}$/.test(cell.f)){
    for(const part of cell.f.matchAll(/([+-])'([^']+)'!([A-Z]+\d+)/g)){
     const target=book.Sheets[part[2]]?.[part[3]];
     if(target?.t!=="n"||typeof target.v!=="number"||!Number.isSafeInteger(target.v)){complete=false;break}
     result+=BigInt(target.v)*(part[1]==="-"?BigInt(-1):BigInt(1));
    }
   }else if(reference){
    const target=book.Sheets[reference[1]||reference[2]]?.[reference[3].toUpperCase()+reference[4]];
    if(target?.t!=="n"||typeof target.v!=="number"||!Number.isSafeInteger(target.v))complete=false;
    else result=BigInt(target.v);
   }else if(ratio){
    const denominator=integer(ratio[1]),first=integer(ratio[2]),extra=ratio[3]?integer(ratio[3]):BigInt(0),last=integer(ratio[4]);
    const actual=current?.[address];
    if(actual?.f!==cell.f||denominator===null||denominator===BigInt(0)||first===null||extra===null||last===null||actual.t!=="n"||typeof actual.v!=="number"||!Number.isFinite(actual.v)){
     missing++;
     if(pending.length<8)pending.push(sheet+"!"+address);
    }else{
     const expected=Number(first+extra-last)/Number(denominator)*(percent?100:1);
     if(Math.abs(expected-actual.v)<=1e-12*Math.max(1,Math.abs(expected)))matched++;
     else{mismatch++;if(issues.length<8)issues.push(sheet+"!"+address)}
    }
    continue;
   }else if(product){
    const a=integer(product[1]),b=integer(product[2]);
    if(a===null||b===null)complete=false;
    else result=a*b;
   }else if(sum){
    const start=XLSX.utils.decode_cell(sum[1]),end=XLSX.utils.decode_cell(sum[2]);
    if(end.r<start.r||end.c<start.c||(end.r-start.r+1)*(end.c-start.c+1)>4096){unsupported++;continue}
    range:for(let r=start.r;r<=end.r;r++)for(let c=start.c;c<=end.c;c++){
     const value=integer(XLSX.utils.encode_cell({r,c}));
     if(value===null){complete=false;break range}
     result+=value;
    }
   }else if(/^[+-]?[A-Z]{1,3}[1-9]\d{0,6}(?:[+-][A-Z]{1,3}[1-9]\d{0,6})*$/.test(expression)){
    for(const term of expression.matchAll(/([+-]?)([A-Z]{1,3}\d+)/g)){
     const value=integer(term[2]);
     if(value===null){complete=false;break}
     result+=(term[1]==="-"?-value:value);
    }
   }else{unsupported++;continue}
   const cached=integer(address);
   if(current?.[address]?.f!==cell.f||cached===null||!complete){
    missing++;
    if(pending.length<8)pending.push(sheet+"!"+address);
   }else if(cached!==result){
    mismatch++;
    if(issues.length<8)issues.push(sheet+"!"+address);
   }else matched++;
  }
 }
 return {matched,mismatch,missing,unsupported,issues,pending};
}

// A lost response may be acknowledged only while the exact same revision is
// still current. Decision order is immaterial. Always normalize JSONB keys.
type RevisionIdentity={actor_id:string;revision:number;sealed:boolean;decisions:unknown};
export function sameAnnexRevision(t:WorkbookTemplate,latest:RevisionIdentity|null,attempt:RevisionIdentity){
 if(!latest||latest.actor_id!==attempt.actor_id||latest.revision!==attempt.revision||latest.sealed!==attempt.sealed)return false;
 const normalized=(rows:unknown)=>JSON.stringify(validateAnnexes(t,rows,attempt.sealed)
   .sort((a,b)=>a.name<b.name?-1:a.name>b.name?1:0));
 try{return normalized(latest.decisions)===normalized(attempt.decisions)}catch{return false}
}
