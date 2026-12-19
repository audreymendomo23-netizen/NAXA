import * as XLSX from "xlsx";

export const assuranceImportMaxBytes = 10 * 1024 * 1024;
const normalizeImportHeader=(value:string)=>value.normalize("NFD").replace(/[\\u0300-\\u036f]/g,"").toLowerCase().replace(/[^a-z0-9]/g,"");
const importDateToIso=(value:unknown):string=>{
 if(value instanceof Date&&!Number.isNaN(value.getTime())) return [value.getFullYear(),String(value.getMonth()+1).padStart(2,"0"),String(value.getDate()).padStart(2,"0")].join("-");
 if(typeof value==="number"&&Number.isFinite(value)){
  const parsed=XLSX.SSF.parse_date_code(value);
  if(parsed) return [parsed.y,String(parsed.m).padStart(2,"0"),String(parsed.d).padStart(2,"0")].join("-");
 }
 const raw=String(value??"").trim();
 if(/^\\d{4}-\\d{2}-\\d{2}$/.test(raw)) return raw;
 const match=raw.match(/^(\\d{1,2})[/.\\-](\\d{1,2})[/.\\-](\\d{4})$/);
 if(match) return [match[3],match[2].padStart(2,"0"),match[1].padStart(2,"0")].join("-");
 return "";
};
const importStatus=(value:unknown):string=>{
 const valueKey=normalizeImportHeader(String(value??""));
 if(["actif","active","valide","valid","enregle","enordre"].includes(valueKey))return "actif";
 if(["suspendu","suspendue","suspended"].includes(valueKey))return "suspendu";
 if(["expire","expiree","expired","resilie","resiliee","inactif"].includes(valueKey))return "expire";
 return valueKey;
};

function readRosterCsv(buffer: ArrayBuffer) {
 let text: string;
 try { text = new TextDecoder("utf-8",{fatal:true}).decode(buffer); }
 catch { return XLSX.read(buffer,{type:"array",raw:true}); } // preserve legacy CSV decoding
 return XLSX.read(text,{type:"string",raw:true});
}

export function parseAssuranceImport(buffer: ArrayBuffer, name: string) {
 if (!buffer.byteLength || buffer.byteLength > assuranceImportMaxBytes) throw new Error("Fichier vide ou trop volumineux : limite de 10 Mo.");
 const extension=name.toLowerCase().split(".").pop();
 if (!["csv","xls","xlsx"].includes(extension||"")) throw new Error("Format non accepté. Utilisez CSV, XLS ou XLSX.");
   const workbook=extension==="csv"
    ? readRosterCsv(buffer)
    : XLSX.read(buffer,{type:"array",cellDates:true});
   const firstSheet=workbook.SheetNames[0];
   if(!firstSheet)throw new Error("Aucune feuille trouvée dans ce fichier.");
   const sheet=workbook.Sheets[firstSheet];
   const rawRows=XLSX.utils.sheet_to_json<Record<string,unknown>>(sheet,{defval:"",raw:true});
   if(!rawRows.length)throw new Error("Le fichier ne contient aucune ligne de données.");
   if(rawRows.length>5000)throw new Error("Limite de 5 000 lignes dépassée.");
   const aliases={
    numero_adherent:["numeroadherent","numadherent","adherent","matricule","identifiantadherent","numeroassure","numassure"],
    numero_police:["numeropolice","police","contrat","numerocontrat","policy"],
    beneficiaire_nom:["beneficiairenom","beneficiaire","nombeneficiaire","nomassure","nomcomplet","beneficiary","beneficiaryname"],
    date_debut:["datedebut","datedebutvalidite","debutvalidite","startdate","datedeffet"],
    date_fin:["datefin","datefinvalidite","finvalidite","enddate","expiration","dateexpiration"],
    statut:["statut","status","etat","state"]
   } as const;
   const headerKeys=Object.keys(rawRows[0]).map(normalizeImportHeader);
   for(const required of ["numero_adherent","date_debut","statut"] as const){
    if(!aliases[required].some(alias=>headerKeys.includes(alias)))throw new Error("Colonne obligatoire absente : "+required.replaceAll("_"," "));
   }
   const getValue=(row:Record<string,unknown>,names:readonly string[])=>{
    const entry=Object.entries(row).find(([key])=>names.includes(normalizeImportHeader(key)));
    return entry?.[1]??"";
   };
   const rows=rawRows.map(row=>({
    numero_adherent:String(getValue(row,aliases.numero_adherent)).trim(),
    numero_police:String(getValue(row,aliases.numero_police)).trim(),
    beneficiaire_nom:String(getValue(row,aliases.beneficiaire_nom)).trim(),
    date_debut:importDateToIso(getValue(row,aliases.date_debut)),
    date_fin:importDateToIso(getValue(row,aliases.date_fin)),
    statut:importStatus(getValue(row,aliases.statut))
   }));

 return rows;
}
