import { AI_ORDER, requestAiJson } from "./providers";

const METRICS = new Set([
  "Pharmacies du périmètre",
  "Pharmacies actives",
  "Pharmacies inactives",
  "Recherches",
  "Recherches sans résultat",
  "Fiches consultées",
  "Ajouts au panier",
  "Réservations",
  "Ventes",
  "Chiffre d'affaires (FCFA)",
  "Produits disponibles",
  "Ruptures de stock",
  "Alertes non lues",
  "Taux de conversion vente (%)",
  "Taux de retrait (%)",
  "Panier moyen (FCFA)",
  "Âge moyen du stock (heures)",
  "Opérations réservation",
  "Paiements traités",
  "Retraits traités",
  "Annulations",
  "Consultations pharmaceutiques",
  "Prescriptions",
  "Prescriptions en attente",
  "Préparations",
  "Événements d'audit Pharmacien",
  "Ventes payées",
  "Chiffre d'affaires comptable (FCFA)",
  "Dépenses enregistrées",
  "Montant des dépenses (FCFA)",
  "Mouvements de trésorerie",
  "Montant brut de trésorerie (FCFA)",
  "Dossiers assurance",
  "Contrôles comptables à traiter",
  "Pharmacies affectées",
  "Références en stock (état actuel)",
  "Stocks bas (état actuel, ≤ 5)",
  "Lots à contrôler (état actuel)",
  "Réservations en attente (état actuel)",
  "Inventaires ouverts (état actuel)",
  "Affectations accordées / reçues sur la période",
  "Affectations actives à la génération",
  "Fonctions couvertes par affectation",
  "Membres concernés par affectation (Promoteur)",
  "Pharmacies concernées par affectation (Promoteur)",
  "Services pointés sur la période",
  "Services clôturés",
  "Services encore ouverts à la génération",
  "Durée cumulée des services (heures)",
  "Partenaires Marketplace total",
  "Partenaires Marketplace actifs",
  "Partenaires Marketplace en attente",
  "Partenaires Marketplace suspendus",
  "Membres partenaires",
  "Membres partenaires distincts",
  "Clients actifs",
  "Clients total",
  "Promoteurs actifs",
  "Promoteurs total",
  "Comptes professionnels",
  "Pharmacies du réseau (hors démo)",
  "Pharmacies actives (hors démo)"
]);
const FOCUS: Record<string,string> = {
  admin:"Supervision des univers, fiabilité des données, priorités opérationnelles et incidents",
  promoteur:"Performance du réseau, ventes, coûts, disponibilité et continuité des services",
  responsable:"Organisation de l’officine, tâches en attente, continuité et anomalies",
  pharmacien:"Organisation des dossiers et préparations, sans diagnostic ni conseil thérapeutique",
  pharmacien_assistant:"Transmission des tâches et préparations, sous contrôle du pharmacien",
  gestionnaire_stock:"Ruptures, lots à contrôler, réservations, inventaires et réapprovisionnement",
  magasinier:"Ruptures, inventaires, réservations et écarts de stock",
  caisse:"Transactions, annulations et contrôles de caisse, sans présumer de faute",
  comptable:"Rapprochement, dépenses, trésorerie et contrôles à traiter",
  centre_examens:"Organisation administrative, rendez-vous et capacité, sans données cliniques",
  partenaire:"Disponibilité, activité et rapprochements",
  livreur:"Organisation des livraisons et suivi des délais",
  support:"Priorisation des incidents et suivi des demandes",
  patient:"Orientation documentaire et organisation non clinique"
};
const PERIODS = new Set(["Quotidien","Hebdomadaire","Mensuel","Trimestriel","Semestriel","Annuel"]);
type Row={indicateur:string;valeur:string|number};
export function buildAiMetrics(stats:Record<string,unknown>, rows:Row[], networkLabels:readonly string[]=[]){
  const allowed=new Set([...METRICS,...networkLabels.map(label=>label+" · Total réseau")]);
  const indicateurs:Record<string,number>={};
  for(const row of rows){
    if(allowed.has(row.indicateur)&&typeof row.valeur==="number"&&Number.isFinite(row.valeur))indicateurs[row.indicateur]=row.valeur;
  }
  const serie=Array.isArray(stats.serie)?stats.serie.slice(-366).flatMap((point:unknown)=>{
    if(!point||typeof point!=="object")return [];
    const p=point as Record<string,unknown>;
    const jour=p.jour??p.date??p.label;
    if(typeof jour!=="string"||!/^\d{4}-\d{2}-\d{2}$/.test(jour))return [];
    const values:Record<string,number>={};
    for(const key of ["recherches","reservations","ventes"]){
      const value=p[key];
      if(typeof value==="number"&&Number.isFinite(value))values[key]=value;
    }
    return Object.keys(values).length?[{jour,...values}]:[];
  }):[];
  return {indicateurs,serie};
}
export async function explainWithAi(metrics:ReturnType<typeof buildAiMetrics>, role:string, period:string){
  const safeRole=Object.prototype.hasOwnProperty.call(FOCUS,role)?role:"responsable";
  const safePeriod=PERIODS.has(period)?period:"Période sélectionnée";
  if(!Object.keys(metrics.indicateurs).length&&!metrics.serie.length)return {status:"indisponible",texte:"Aucun indicateur agrégé disponible pour une analyse fiable."};
  const prompt=[
    "Tu es J’IA, analyste opérationnel NAXA+. Contexte métier : "+FOCUS[safeRole]+".",
    "Analyse uniquement les agrégats fournis. Aucun diagnostic, prescription, sanction, décision financière ou action automatique.",
    "Ne fabrique ni chiffres, ni historique, ni comparaison, ni causalité. Distingue faits, signaux et hypothèses. Une donnée absente est inconnue, jamais zéro.",
    "Retourne uniquement un objet JSON {points:[string]} contenant 1 à 5 observations ou suggestions vérifiables, en français, sans identité ni données personnelles.",
    JSON.stringify({poste:safeRole,periode:safePeriod,metrics,comparaison:"Aucune comparaison N-1 fournie."})
  ].join("\n");
  let configured=false;
  for(const provider of AI_ORDER){
    const result=await requestAiJson(provider,prompt,1200);
    if(!result.ok){if(result.reason!=="missing_key")configured=true;continue;}
    configured=true;
    const points=result.value.points;
    if(!Array.isArray(points)||points.length<1||points.length>5||!points.every(p=>typeof p==="string"&&p.trim().length>0&&p.length<=600))continue;
    return {status:"disponible",texte:points.map(p=>"• "+p.trim()).join("\n"),provider};
  }
  return {status:configured?"erreur":"indisponible",texte:configured?"Analyse IA temporairement indisponible. Les indicateurs chiffrés restent disponibles.":"Analyse IA non configurée. Les indicateurs chiffrés restent disponibles."};
}
