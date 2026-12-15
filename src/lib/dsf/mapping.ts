import {dsfModels,type DsfModel} from "./models";
const pageCodes={
 dsf:"etatsFinanciers fiche-r1 fiche-r2 fiche-r3 grilledanalyse section2modelbilanpasage section2modelresultat section2modeltresori note1 note2 note3a note3b note3c col1note3c2 note3d2 note3e2 note3F note42 note52 note62 note72 note82 note92 note10 note11 note12 note13 note14 note15a note15b note16a note17 c1note17 note19 note20 note23 note24 note25 c1note25 c2note25 Note26 note28 c1Note28 c2note28 note29Charges note30 note31 note32 note33 note34 note16B note16BBis note16C note18 note27A c1Note27A note27B note35 note21 note22 cf1 cf1bis cf1ter cf1Quater cf2 cf2bis_bis cf2Ter avis_imposition".split(" "),
 dsfstp:"etatsFinanciers fiche-r1 fiche-r2 ficher3 grilledanalyse modbilan note1 note2 note3 note4 note5 note6 t1immobilisation t1bisamortissement t1ter t2immobilisations T3immobilisation t4extrait t5 t6 t7 t8 t9 avis_imposition".split(" ")
};
const evidence="SYSCOHADA révisé, structure et fonctionnement du compte 60, p. 439-441 ; correspondance candidate, à rapprocher du plan et des pièces de l’officine.";
const purchases:Record<string,readonly string[]>={
 achatsDansLaRegion:["6011"],achatsHorsRegions:["6012"],achatsGroupe:["6013","6014"],
 matieresConsommable:["6041"],matieresCombustibles:["6042"],produitsEntretien:["6043"],fournitureAtelier:["6044"],
 eau:["6051"],electricite:["6052"],autresEnergies:["6053"],fournituredentretien:["6054"],fournituresDeBureau:["6055"],petitMaterielEtOutillage:["6056"],achatsEtudesPrestations:["6057"]
};
export function dsfMappingInventory(type:string){
 const expected=type==="dsf"?pageCodes.dsf:type==="dsfstp"?pageCodes.dsfstp:[];
 const known=dsfModels.filter(m=>m.type===type),present=new Set(known.map(m=>m.page));
 return {type,inventorySource:"Extraction documentaire propriétaire du 15/12/2026, liste des URL et non contrat exhaustif DGI",expectedPages:expected.length,documentedPages:known.length,missingContracts:expected.filter(x=>!present.has(x)),documentedFields:known.reduce((n,m)=>n+m.fields.length,0),official:false,complete:false};
}
export function dsfMappingGuide(model:DsfModel,available:readonly string[]){
 return model.fields.map(f=>{
  const root=f.path.split(".")[0],suffix=f.path.split(".")[1];
  const codes=model.type==="dsf"&&model.version===2020&&model.page==="note22"&&f.kind==="number"&&(suffix==="anneeN"||suffix==="anneeN-1")?purchases[root]:undefined;
  if(codes)return {path:f.path,sourceKind:"syscohada_candidate",label:"Correspondance achats à confirmer",candidateCodes:[...codes],availableCodes:codes.filter(c=>available.includes(c)),allCodesAvailable:codes.every(c=>available.includes(c)),offset:suffix==="anneeN"?0:1,reference:evidence};
  if(f.path==="exerciceClos"||f.path==="dureeMois")return {path:f.path,sourceKind:"calendar",label:"Calendrier comptable"};
  if(f.path==="desigEntite"||f.path==="numerodIdent")return {path:f.path,sourceKind:"identity",label:"Identité fiscale vérifiée par le contribuable"};
  if(f.kind==="number"&&(suffix?.toLowerCase()==="variation"||/^total/i.test(root)))return {path:f.path,sourceKind:"documentary",label:"Total ou variation : formule et unité à confirmer, justificatif requis"};
  if(f.kind==="number")return {path:f.path,sourceKind:"documentary",label:"Source métier et sens fiscal à confirmer : balance, annexe ou pièce"};
  return {path:f.path,sourceKind:"manual",label:"Saisie documentaire selon le formulaire"};
 });
}
