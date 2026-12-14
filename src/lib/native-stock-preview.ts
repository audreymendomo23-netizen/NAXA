import { detecterLigneEntete,suggererColonnesStock,convertirLignesStock,validerLigneImportStock,verifierCorrespondanceIA,type StockImportColumnMap,type StockImportProduct,type StockImportField } from "./importStock";
type Cell=string|number|null;
export const STOCK_FIELDS:StockImportField[]=["name","dci","dosage","form","barcode","price","purchaseCost","quantity","batch","expiry","location"];
export function prepareStockMatrix(value:unknown){
  if(!Array.isArray(value)||value.length<2||value.length>5001)throw Error("Nombre de lignes invalide (2–5001).");
  const matrix=value.map(row=>{
    if(!Array.isArray(row)||row.length>80||row.some(x=>x!==null&&typeof x!=="string"&&typeof x!=="number"||typeof x==="string"&&x.length>512||typeof x==="number"&&!Number.isFinite(x)))throw Error("Cellule ou nombre de colonnes invalide.");
    return row as Cell[];
  });
  let index=detecterLigneEntete(matrix);
  if(index<0)index=matrix.findIndex(row=>row.some(v=>String(v??"").trim()));
  if(index<0)throw Error("En-têtes introuvables.");
  const headers:string[]=[];
  const seen=new Set<string>();
  for(const [i,v] of matrix[index].entries()){
    const name=String(v??"").trim()||"Colonne "+(i+1);
    if(name.length>120)throw Error("En-tête trop long.");
    let unique=name,n=2;
    while(seen.has(unique))unique=name+" ("+(n++)+")";
    seen.add(unique);headers.push(unique);
  }
  if(headers.length<2)throw Error("Deux colonnes minimum.");
  const records=matrix.slice(index+1).filter(row=>row.some(v=>String(v??"").trim())).map(row=>Object.fromEntries(headers.map((h,i)=>[h,row[i]??""])));
  if(!records.length)throw Error("Aucune ligne à importer.");
  return {headers,records,headerRow:index,mapping:suggererColonnesStock(headers)};
}
export function nativeStockPreview(prepared:ReturnType<typeof prepareStockMatrix>,input:unknown,products:StockImportProduct[]){
  if(!input||typeof input!=="object"||Array.isArray(input))throw Error("Correspondance des colonnes requise.");
  const mapping:StockImportColumnMap={};
  const seen=new Set<string>();
  for(const [field,column] of Object.entries(input)){
    if(!STOCK_FIELDS.includes(field as StockImportField)||typeof column!=="string"||!prepared.headers.includes(column)||seen.has(column))throw Error("Correspondance des colonnes invalide ou dupliquée.");
    seen.add(column);mapping[field as StockImportField]=column;
  }
  if(!mapping.name||!mapping.quantity)throw Error("Nom et quantité doivent être associés.");
  const rows=convertirLignesStock(prepared.records,mapping);
  return {skipped:prepared.records.length-rows.length,rows:rows.map(row=>{
    const candidates=products.map(product=>({product,check:verifierCorrespondanceIA(row,product,{requireScore:false})})).filter(x=>x.check.accepted).sort((a,b)=>b.check.score-a.check.score);
    const best=candidates[0],second=candidates[1];
    const decisive=best&&best.check.score>=0.96&&(!second||best.check.score-second.check.score>=0.12);
    const errors=validerLigneImportStock(row);
    // Keep up to 30 compatible manual choices; only the first 8 well-supported IDs go to the model.
    return {...row,sourceRow:row.sourceRow+prepared.headerRow+1,errors,productId:decisive?best.product.id:"",candidates:candidates.slice(0,30).map(x=>({id:x.product.id,name:[x.product.nom,x.product.dci,x.product.dosage,x.product.forme].filter(Boolean).join(" · "),score:x.check.score})),candidateOverflow:candidates.length>30};
  })};
}
