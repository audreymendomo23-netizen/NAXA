"use client";

import { SkeletonReveal } from "@/components/motion/SkeletonReveal";
import { Suspense, useCallback, useEffect, useMemo, useRef, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { supabaseBrowser } from "@/lib/supabase/client";
import { usePanier } from "@/lib/panier";
import type { ItemStock, ResultatPharmacie } from "@/lib/types";
import { EnTeteClient } from "@/components/EnTeteClient";
import { IconeNAXA } from "@/components/IconeNAXA";
import { LiquidHeart } from "@/components/motion/LiquidHeart";
import { basculerFavori, ecouterFavoris, lireFavoris } from "@/lib/favoris-client";
import { notifierNAXA } from "@/components/NotificationGlobale";
import { CENTRES_VILLES, obtenirPositionGPS, villeDepuisPosition } from "@/lib/geolocation";

const DOUALA=CENTRES_VILLES.Douala;
const CENTRE_CAPITALE=CENTRES_VILLES.Yaoundé;
const CENTRE_CAMEROUN={lat:6,lng:12.5};
type Meta={id:string;ville:string|null;horaires:string|null;photo_url:string|null;photo_verified_at:string|null;slug:string|null;est_demo:boolean;visible_recherche:boolean;archivee_le:string|null};
type Row=ResultatPharmacie&{ville:string;horaires:string|null;assureurIds:string[];demo?:boolean};
type Assureur={id:string;nom:string;code:string|null};
type LocaliteCandidate={id:string;label:string;type:string;region:string|null;departement:string|null;arrondissement:string|null;commune:string|null;lat:number;lng:number;precision:string;source:string};
type CatalogPhoto={url:string;sourceUrl:string;licence:string;attribution?:string|null;title?:string;kind:"boite"|"comprime";provider?:"cima_aemps"|"wikimedia_commons"|"open_products_facts"|"catalogue_local_verifie";updatedAt?:string|null};
type CatalogItem={id:string;name:string;brand:string|null;activeIngredient:string|null;barcode?:string|null;form:string|null;definition:string|null;indications:string|null;imageUrl:string|null;imageSource:string|null;imageSourceUrl?:string|null;imageLicense?:string|null;imageAttribution?:string|null;imageVariants?:{boite:CatalogPhoto|null;comprime:CatalogPhoto|null};sourceDetails?:{name:string;role:string;url:string;updatedAt?:string|null}[];source?:string[];availability:"disponible"|"indisponible"|"non_verifiee";partnerPharmacyCount:number|null;lowestPartnerPrice:number|null;cameroonRegulatoryReference?:string};
type Filters={stock:boolean;open:boolean;delivery:boolean;prescription:boolean;price:string;distance:string;rating:string};
const fcfa=(n:number)=>new Intl.NumberFormat("fr-FR").format(n).replace(/\u202f/g,"\u00a0")+" FCFA";
const normaliserTermeRecherche=(value:string)=>value.normalize("NFD").replace(/[\u0300-\u036f]/g,"").toLowerCase().replace(/[^a-z0-9]+/g," ").trim();
function calculerDistanceKm(lat1:number,lng1:number,lat2:number,lng2:number){const rad=(value:number)=>value*Math.PI/180;const dLat=rad(lat2-lat1),dLng=rad(lng2-lng1);const h=Math.sin(dLat/2)**2+Math.cos(rad(lat1))*Math.cos(rad(lat2))*Math.sin(dLng/2)**2;return 6371*2*Math.asin(Math.min(1,Math.sqrt(h)));}
function quantiteRecherchee(item:ItemStock,index:number,basketMode:boolean,pValues:string[],bulkTerms:string[],bulkQuantities:number[]){
 if(basketMode){const value=pValues.find(entry=>entry.split(":")[0]===item.produit_id);return Math.max(1,Math.min(10,Number(value?.split(":")[1])||1));}
 if(typeof item.quantite_demandee==="number"&&Number.isFinite(item.quantite_demandee))return Math.max(1,Math.min(10,item.quantite_demandee));
 if(!bulkTerms.length)return 1;
 const termIndex=bulkTerms.findIndex(term=>{const a=normaliserTermeRecherche(term),b=normaliserTermeRecherche(item.nom);return a===b||a.includes(b)||b.includes(a)});
 return bulkQuantities[termIndex>=0?termIndex:index]??1;
}
function totalRecherche(r:ResultatPharmacie,basketMode:boolean,pValues:string[],bulkTerms:string[],bulkQuantities:number[]){
 return r.items.reduce((sum,item,index)=>sum+Number(item.prix||0)*quantiteRecherchee(item,index,basketMode,pValues,bulkTerms,bulkQuantities),0);
}
function I({name,size=20}:{name:"back"|"search"|"x"|"filter"|"check"|"sort"|"pin"|"cart"|"pill"|"building"|"clock"|"user"|"star";size?:number}){
 const p={fill:"none",stroke:"currentColor",strokeWidth:1.8,strokeLinecap:"round" as const,strokeLinejoin:"round" as const,"aria-hidden":true as const};
 return <svg width={size} height={size} viewBox="0 0 24 24" {...p}>
 {name==="back"&&<><path d="m15 18-6-6 6-6"/><path d="M9 12h12"/></>}
 {name==="search"&&<><circle cx="10.8" cy="10.8" r="6.8"/><path d="m16 16 5 5"/></>}
 {name==="x"&&<path d="m6 6 12 12M18 6 6 18"/>}
 {name==="filter"&&<path d="M4 5h16l-6.2 7.2v5.3l-3.6 1.8v-7.1L4 5Z"/>}
 {name==="check"&&<path d="m4 12 5 5L20 6"/>}
 {name==="sort"&&<><path d="M8 5v14M4 9l4-4 4 4M16 19V5m-4 4 4-4 4 4"/></>}
 {name==="pin"&&<><path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></>}
 {name==="cart"&&<><path d="M3 4h2l2.2 11.2a2 2 0 0 0 2 1.6h8.7a2 2 0 0 0 1.9-1.5L22 8H6"/><circle cx="10" cy="20" r="1"/><circle cx="18" cy="20" r="1"/></>}
 {name==="pill"&&<><path d="M4.8 4.8a5 5 0 0 1 7.1 0l7.3 7.3a5 5 0 0 1-7.1 7.1l-7.3-7.3a5 5 0 0 1 0-7.1Z"/><path d="m8.5 15.5 7-7"/></>}
 {name==="building"&&<><rect x="4" y="3" width="16" height="18" rx="2"/><path d="M8 7h2M14 7h2M8 11h2M14 11h2M8 15h2M14 15h2M10 21v-3h4v3"/></>}
 {name==="clock"&&<><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>}
 {name==="user"&&<><circle cx="12" cy="8" r="3.3"/><path d="M5 20c.5-3.4 2.9-5.2 7-5.2s6.5 1.8 7 5.2"/></>}
 {name==="star"&&<path d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1-5.4-2.9-5.4 2.9 1-6.1-4.4-4.3 6.1-.9L12 3Z"/>}
 </svg>;
}
function ResultsContent(){
 const router=useRouter(),params=useSearchParams(),pValues=params.getAll("p"),basketMode=pValues.length>0;const bulkTerms=params.get("bulk")==="1"?params.getAll("q").map(value=>value.trim()).filter(Boolean):[];const bulkQuantities=params.getAll("n").map(value=>Math.max(1,Math.min(10,Number(value)||1)));
 const [query,setQuery]=useState(""),[debounced,setDebounced]=useState(""),[rows,setRows]=useState<Row[]|null>(null),[loading,setLoading]=useState(false),[error,setError]=useState(""),[filterOpen,setFilterOpen]=useState(false),[sort,setSort]=useState<"prix"|"distance"|"panier">("prix"),[ascending,setAscending]=useState(true),[added,setAdded]=useState<string|null>(null),[city,setCity]=useState(""),[coords,setCoords]=useState<{lat:number;lng:number}|null>(null),[cheapest,setCheapest]=useState<string|null>(null),[rxIds,setRxIds]=useState<Set<string>>(new Set()),[locationStatus,setLocationStatus]=useState<"pending"|"gps"|"manual"|"fallback">("fallback"),[villeFiltre,setVilleFiltre]=useState(""),[rayonKm,setRayonKm]=useState(""),[assurancesSelectionnees,setAssurancesSelectionnees]=useState<string[]>([]),[assureurs,setAssureurs]=useState<Assureur[]>([]);const [locationQuery,setLocationQuery]=useState(""),[locationCandidates,setLocationCandidates]=useState<LocaliteCandidate[]>([]),[locationSearchBusy,setLocationSearchBusy]=useState(false),[locationSearchError,setLocationSearchError]=useState("");
 const [filters,setFilters]=useState<Filters>({stock:true,open:false,delivery:false,prescription:false,price:"",distance:"",rating:""}),[activeFilters,setActiveFilters]=useState<Filters>({stock:true,open:false,delivery:false,prescription:false,price:"",distance:"",rating:""});
 const {ajouter,changerQuantite,lignes}=usePanier();
 const totalPrix=(r:Row)=>totalRecherche(r,basketMode,pValues,bulkTerms,bulkQuantities);
 const [catalogue,setCatalogue]=useState<CatalogItem[]>([]),[catalogueLoading,setCatalogueLoading]=useState(false);
 const [favoriIds,setFavoriIds]=useState<Set<string>>(new Set());
 const derniereNotification=useRef("");
 useEffect(()=>{const sync=()=>setFavoriIds(new Set(lireFavoris().map(item=>item.id)));sync();return ecouterFavoris(sync)},[]);
 useEffect(()=>{let active=true;void supabaseBrowser().from("marketplace_assureurs").select("id,nom,code").order("nom").then(({data,error})=>{if(active&&!error)setAssureurs((data??[]) as Assureur[])});return()=>{active=false}},[]);
 const toggleFavori=async(item:{id:string;nom:string;dosage?:string|null;photo_url?:string|null;prix?:number|null;pharmacie?:string;demo:boolean})=>{try {const suivants=await basculerFavori({id:item.id,nom:item.nom,dosage:item.dosage??"",photo_url:item.photo_url??null,prix:typeof item.prix==="number"?item.prix:0,pharmacie:item.pharmacie??"Prix et pharmacie à confirmer",demo:item.demo},!favoriIds.has(item.id));setFavoriIds(new Set(suivants.map(f=>f.id)));notifierNAXA(suivants.some(f=>f.id===item.id)?item.nom+" ajouté aux favoris.":item.nom+" retiré des favoris.")} catch { notifierNAXA("Les favoris n’ont pas été modifiés. Réessayez."); }};
 const actualiserPosition=useCallback(async()=>{setLocationStatus("pending");setCoords(null);setCity("");try{const position=await obtenirPositionGPS();setCoords({lat:position.lat,lng:position.lng});const villeGPS=villeDepuisPosition(position.lat,position.lng);setCity(villeGPS);setVilleFiltre(villeGPS==="Douala"||villeGPS==="Yaoundé"?villeGPS:"");setLocationCandidates([]);setLocationSearchError("");setLocationStatus("gps");return true}catch{setLocationStatus("fallback");return false}},[]);
 const choisirLocalite=(candidate:LocaliteCandidate)=>{setCoords({lat:candidate.lat,lng:candidate.lng});setCity(candidate.label);setVilleFiltre("");setRayonKm("");setLocationCandidates([]);setLocationSearchError("");setLocationStatus("manual");};
 const rechercherLocalite=async()=>{const query=locationQuery.trim();if(query.length<2){setLocationSearchError("Saisissez au moins deux caractères.");return;}setLocationSearchBusy(true);setLocationSearchError("");setCoords(null);setCity("");setLocationCandidates([]);setLocationStatus("pending");try{const response=await fetch("/api/geolocalisation/recherche?q="+encodeURIComponent(query),{cache:"no-store"});const payload=await response.json() as {lat?:number;lng?:number;label?:string;error?:string;candidates?:LocaliteCandidate[]};if(response.status===409&&Array.isArray(payload.candidates)){setLocationCandidates(payload.candidates);setLocationStatus("fallback");setLocationSearchError(payload.error||"Choisissez la localité exacte.");return;}if(!response.ok||!Number.isFinite(payload.lat)||!Number.isFinite(payload.lng))throw new Error(payload.error||"Localité introuvable.");setCoords({lat:payload.lat!,lng:payload.lng!});setCity(payload.label||query);setVilleFiltre("");setRayonKm("");setLocationStatus("manual");}catch(cause){setLocationStatus("fallback");setLocationSearchError(cause instanceof Error?cause.message:"Recherche de localité impossible.");}finally{setLocationSearchBusy(false);}};
 useEffect(()=>{
   const q=params.getAll("q").join(" ").trim();
   setQuery(q);setDebounced(q);
   const fromUrl:Filters={
    stock:false,
    open:false,
    delivery:false,
    prescription:false,
    price:"",
    distance:"",
    rating:""
   };
   setFilters(fromUrl);setActiveFilters(fromUrl);
   const urlSort=params.get("sort");
   setSort(urlSort==="distance"?"distance":"prix");
   setAscending(params.get("asc")!=="0");
  },[params]);
 useEffect(()=>{const timer=window.setTimeout(()=>{const q=query.trim();setDebounced(q);const url=new URL(window.location.href);const bulkInitial=url.searchParams.get("bulk")==="1"&&q===url.searchParams.getAll("q").join(" ");if(!bulkInitial){url.searchParams.delete("bulk");url.searchParams.delete("q");if(q)url.searchParams.set("q",q);window.history.replaceState(window.history.state,"",url)}},300);return()=>window.clearTimeout(timer)},[query]);
 // Le GPS n’est demandé qu’à l’activation explicite du filtre Distance.
 useEffect(() => {
  let active = true;
  const term = debounced.trim();
  if (term.length < 2 || basketMode || params.get("bulk") === "1") {
    setCatalogue([]);
    setCatalogueLoading(false);
    return () => { active = false; };
  }
  setCatalogueLoading(true);
  void (async () => {
    try {
      const response = await fetch("/api/medicaments/recherche?q=" + encodeURIComponent(term));
      if (!response.ok) throw new Error("catalogue");
      const payload = await response.json() as { results?: CatalogItem[] };
      let results = Array.isArray(payload.results) ? payload.results : [];

      if (results.length === 0 && /^(?:\\d{8}|\\d{12}|\\d{13}|\\d{14})$/.test(term)) {
        try {
          const barcodeResponse = await fetch("/api/medicaments/photo?q=" + encodeURIComponent(term));
          if (barcodeResponse.ok) {
            const barcodePayload = await barcodeResponse.json() as {
              photo?: CatalogPhoto | null;
              photos?: { boite?: CatalogPhoto | null; comprime?: CatalogPhoto | null };
            };
            const photos = {
              boite: barcodePayload.photos?.boite ?? (barcodePayload.photo?.kind === "boite" ? barcodePayload.photo : null),
              comprime: barcodePayload.photos?.comprime ?? (barcodePayload.photo?.kind === "comprime" ? barcodePayload.photo : null)
            };
            const primary = photos.boite ?? photos.comprime;
            if (primary?.url && primary.sourceUrl && primary.licence) {
              results = [{
                id: "barcode-" + term,
                name: primary.title || "Médicament — code " + term,
                brand: null,
                activeIngredient: null,
                barcode: term,
                form: null,
                definition: null,
                indications: null,
                imageUrl: primary.url,
                imageSource: primary.provider === "catalogue_local_verifie"
                  ? "Catalogue local NAXA vérifié"
                  : primary.provider === "open_products_facts"
                    ? "Open Products Facts"
                    : "Référence photo vérifiée",
                imageSourceUrl: primary.sourceUrl,
                imageLicense: primary.licence,
                imageAttribution: primary.attribution ?? null,
                imageVariants: photos,
                source: [primary.provider ?? "source_image_verifiee"],
                availability: "non_verifiee",
                partnerPharmacyCount: null,
                lowestPartnerPrice: null,
                cameroonRegulatoryReference: "https://dpml.cm/repertoireDesAmm/index.php"
              }];
            }
          }
        } catch {
          // Une fiche code-barres absente n'empêche pas la recherche normale.
        }
      }

      if (active) setCatalogue(results);
      const ciblesPhoto = results.filter((item) =>
        !item.imageUrl || !item.imageVariants?.boite || !item.imageVariants?.comprime
      ).slice(0, 10);
      if (ciblesPhoto.length) {
        const imageUpdates = new Map<string, Partial<CatalogItem>>();
        let indexPhoto = 0;
        const workerPhoto = async () => {
          while (active) {
            const item = ciblesPhoto[indexPhoto++];
            if (!item) return;
            const barcode = (item.barcode ?? "").replace(/\\D/g, "");
            const identity = [item.brand, item.name, item.activeIngredient]
              .find((value): value is string => Boolean(value && value.trim().length >= 3))?.trim();
            const photoQueries = [
              /^(?:\\d{8}|\\d{12}|\\d{13}|\\d{14})$/.test(barcode) ? barcode : null,
              identity
            ].filter((value): value is string => Boolean(value));
            if (!photoQueries.length) continue;

            try {
              const variants = {
                boite: item.imageVariants?.boite ?? null,
                comprime: item.imageVariants?.comprime ?? null
              };
              for (const photoQuery of photoQueries) {
                if (variants.boite && variants.comprime) break;
                const photoResponse = await fetch("/api/medicaments/photo?q=" + encodeURIComponent(photoQuery));
                if (!photoResponse.ok) continue;
                const photoPayload = await photoResponse.json() as {
                  photo?: CatalogPhoto | null;
                  photos?: { boite?: CatalogPhoto | null; comprime?: CatalogPhoto | null };
                };
                variants.boite = variants.boite ?? photoPayload.photos?.boite
                  ?? (photoPayload.photo?.kind === "boite" ? photoPayload.photo : null);
                variants.comprime = variants.comprime ?? photoPayload.photos?.comprime
                  ?? (photoPayload.photo?.kind === "comprime" ? photoPayload.photo : null);
              }
              if (!variants.boite && !variants.comprime) continue;
              const primary = variants.boite ?? variants.comprime;
              if (!primary || !active) continue;
              const photoList = [variants.boite, variants.comprime]
                .filter((photo): photo is CatalogPhoto => Boolean(photo));
              const labelFor = (photo: CatalogPhoto) => photo.provider === "cima_aemps"
                ? "AEMPS / CIMA"
                : photo.provider === "open_products_facts"
                  ? "Open Products Facts"
                  : photo.provider === "catalogue_local_verifie"
                    ? "Catalogue local NAXA"
                    : "Wikimedia Commons";
              const photoSourceDetails = photoList.map((photo) => ({
                name: labelFor(photo),
                role: photo.provider === "cima_aemps"
                  ? "référence étrangère indicative ; ne confirme pas le conditionnement camerounais"
                  : photo.provider === "open_products_facts"
                    ? "photo rattachée au GTIN exact ; licence CC BY-SA"
                    : photo.provider === "catalogue_local_verifie"
                      ? "photo locale dont la source et la licence ont été vérifiées"
                      : "image sous licence vérifiée ; identité contrôlée",
                url: photo.sourceUrl,
                updatedAt: photo.updatedAt ?? null
              }));
              imageUpdates.set(item.id, {
                imageUrl: item.imageUrl ?? primary.url,
                imageSource: item.imageSource ?? [...new Set(photoList.map(labelFor))].join(" + "),
                imageSourceUrl: item.imageSourceUrl ?? primary.sourceUrl,
                imageLicense: item.imageLicense ?? primary.licence,
                imageAttribution: item.imageAttribution ?? primary.attribution ?? null,
                imageVariants: variants,
                source: [...new Set([...(item.source ?? []), ...photoSourceDetails.map((detail) => detail.name)])],
                sourceDetails: [...(item.sourceDetails ?? []), ...photoSourceDetails]
                  .filter((detail, index, all) => all.findIndex((candidate) => candidate.url === detail.url) === index)
              });
            } catch {
              // Une source non disponible n'empêche pas les autres résultats.
            }
          }
        };
        void Promise.all(
          Array.from({ length: Math.min(2, ciblesPhoto.length) }, () => workerPhoto())
        ).then(() => {
          if (!active || !imageUpdates.size) return;
          setCatalogue((current) => current.map((item) => {
            const update = imageUpdates.get(item.id);
            return update ? { ...item, ...update } : item;
          }));
        }).catch(() => undefined);
      }
    } catch {
      if (active) setCatalogue([]);
    } finally {
      if (active) setCatalogueLoading(false);
    }
  })();
  return () => { active = false; };
 },[debounced,basketMode,params,villeFiltre,rayonKm,locationStatus,coords]);
 useEffect(()=>{let active=true;if(!debounced&&!basketMode&&!bulkTerms.length){setRows([]);setLoading(false);setError("");return()=>{active=false}}if(locationStatus==="pending"){setLoading(true);return()=>{active=false}}setLoading(true);setError("");
 void(async()=>{try{const sb=supabaseBrowser();const items=pValues.map(v=>({produit_id:v.split(":")[0],quantite:Math.max(1,Math.min(10,Number(v.split(":")[1])||1))}));const pointRecherche=villeFiltre==="Douala"?DOUALA:villeFiltre==="Yaoundé"?CENTRE_CAPITALE:coords??CENTRE_CAMEROUN;const rayonRecherche=rayonKm&&(locationStatus==="gps"||locationStatus==="manual")?Number(rayonKm):villeFiltre?35:2000;const response=basketMode?await sb.rpc("search_pharmacies_panier",{p_items:items,p_lat:pointRecherche.lat,p_lng:pointRecherche.lng,p_rayon_km:rayonRecherche}):params.get("bulk")==="1"?await sb.rpc("search_pharmacies_bulk",{p_terms:bulkTerms,p_quantities:bulkTerms.map((_,index)=>bulkQuantities[index]??1),p_lat:pointRecherche.lat,p_lng:pointRecherche.lng,p_rayon_km:rayonRecherche}):await sb.rpc("search_pharmacies",{p_terms:[debounced],p_lat:pointRecherche.lat,p_lng:pointRecherche.lng,p_rayon_km:rayonRecherche});if(response.error)throw response.error;const data=(response.data??[]) as ResultatPharmacie[];const ids=data.map(r=>r.pharmacie_id);let meta=new Map<string,Meta>();if(ids.length){const m=await sb.from("pharmacies").select("id,ville,horaires,photo_url,photo_verified_at:photo_verifiee_le,slug,est_demo,visible_recherche,archivee_le").in("id",ids);if(!m.error)meta=new Map(((m.data??[]) as Meta[]).map(x=>[x.id,x]))}const productIds=[...new Set(data.flatMap(r=>r.items.map(i=>i.produit_id)))];let rx=new Set<string>();if(productIds.length){const q=await sb.from("produits").select("id,categorie,precautions").in("id",productIds);rx=q.error?new Set<string>():new Set(((q.data??[]) as Array<{id:string;categorie:string|null;precautions:string|null}>).filter(x=>/\b(ordonnance|prescription)\b/i.test([x.categorie,x.precautions].filter(Boolean).join(" "))).map(x=>x.id))}const conv=ids.length?await sb.from("marketplace_assurance_conventions").select("pharmacie_id,assureur_id,date_debut,date_fin").in("pharmacie_id",ids):{data:[],error:null};if(conv.error)throw conv.error;const today=new Date().toISOString().slice(0,10);const assureurIdsByPharmacy=new Map<string,string[]>();for(const convention of (conv.data??[]) as Array<{pharmacie_id:string;assureur_id:string;date_debut:string|null;date_fin:string|null}>){if((!convention.date_debut||convention.date_debut<=today)&&(!convention.date_fin||convention.date_fin>=today)){const list=assureurIdsByPharmacy.get(convention.pharmacie_id)??[];list.push(convention.assureur_id);assureurIdsByPharmacy.set(convention.pharmacie_id,list);}}const mapped=data.filter(r=>{const pharmacy=meta.get(r.pharmacie_id);return Boolean(pharmacy)&&pharmacy!.est_demo!==true&&pharmacy!.visible_recherche===true&&!pharmacy!.archivee_le}).map(r=>({...r,ville:meta.get(r.pharmacie_id)?.ville||"Localisation non renseignée",horaires:meta.get(r.pharmacie_id)?.horaires??null,distance_km:coords&&(locationStatus==="gps"||locationStatus==="manual")?calculerDistanceKm(coords.lat,coords.lng,r.lat,r.lng):r.distance_km,assureurIds:assureurIdsByPharmacy.get(r.pharmacie_id)??[],photo_path:(meta.get(r.pharmacie_id)?.photo_url && meta.get(r.pharmacie_id)?.photo_verified_at && meta.get(r.pharmacie_id)!.photo_url!.startsWith(`${process.env.NEXT_PUBLIC_SUPABASE_URL}/storage/v1/object/public/pharmacies-photos/`) ? meta.get(r.pharmacie_id)!.photo_url : r.photo_path ?? null)}));if(!active)return;setRxIds(rx);setRows(mapped);setCheapest(mapped.length?[...mapped].sort((a,b)=>totalRecherche(a,basketMode,pValues,bulkTerms,bulkQuantities)-totalRecherche(b,basketMode,pValues,bulkTerms,bulkQuantities))[0].pharmacie_id:null)}catch{if(active){setRows([]);setError("La recherche est momentanément indisponible. Réessayez.")}}finally{if(active)setLoading(false)}})();return()=>{active=false}},[debounced,coords?.lat,coords?.lng,basketMode,pValues.join("|"),bulkTerms.join("|"),bulkQuantities.join("|"),locationStatus,villeFiltre,rayonKm]);
 const sorted=useMemo(()=>{const list=[...(rows??[])];if(sort==="prix")list.sort((a,b)=>{if(basketMode||bulkTerms.length){const completeA=a.trouves>=a.demandes,completeB=b.trouves>=b.demandes;if(completeA!==completeB)return completeA?-1:1;}return(totalRecherche(a,basketMode,pValues,bulkTerms,bulkQuantities)-totalRecherche(b,basketMode,pValues,bulkTerms,bulkQuantities))*(ascending?1:-1)});if(sort==="distance")list.sort((a,b)=>Number(a.distance_km)-Number(b.distance_km));return list},[rows,sort,ascending,basketMode,pValues.join("|"),bulkTerms.join("|"),bulkQuantities.join("|")]);
 const filtered=useMemo(()=>sorted.filter(r=>{if(activeFilters.stock&&r.trouves===0)return false;if(activeFilters.prescription&&!r.items.some(item=>rxIds.has(item.produit_id)))return false;if(activeFilters.price&&totalPrix(r)>Number(activeFilters.price))return false;if(rayonKm&&Number(r.distance_km)>Number(rayonKm))return false;if(villeFiltre&&normaliserTermeRecherche(r.ville)!==normaliserTermeRecherche(villeFiltre))return false;if(assurancesSelectionnees.length&&!assurancesSelectionnees.some(id=>r.assureurIds.includes(id)))return false;if(activeFilters.open&&!r.de_garde&&!/24\s*(?:h|\/\s*7)|24\/7/i.test(r.horaires??""))return false;return true}),[sorted,activeFilters,rxIds,rayonKm,villeFiltre,assurancesSelectionnees]);
 const pharmaciesPanierComplet=(basketMode||bulkTerms.length>0)?filtered.filter(r=>r.trouves>=r.demandes):filtered;
 const meilleureOffre=useMemo(()=>pharmaciesPanierComplet.length?[...pharmaciesPanierComplet].sort((a,b)=>totalPrix(a)-totalPrix(b))[0]:null,[pharmaciesPanierComplet]);
 useEffect(()=>{if(loading||(!debounced.trim()&&!basketMode&&!bulkTerms.length)||!filtered.length)return;const nearest=rayonKm&&(locationStatus==="gps"||locationStatus==="manual")&&coords?[...filtered].sort((a,b)=>Number(a.distance_km)-Number(b.distance_km))[0]:null;const key=[debounced,basketMode,bulkTerms.join(","),pValues.join(","),villeFiltre,rayonKm,assurancesSelectionnees.join(","),filtered.length,meilleureOffre?.pharmacie_id??"aucune-offre-complete",meilleureOffre?totalPrix(meilleureOffre):"",nearest?.pharmacie_id??"",nearest?Math.round(Number(nearest.distance_km)*1000):""].join("|");if(derniereNotification.current===key)return;derniereNotification.current=key;const messages:string[]=[];if((basketMode||bulkTerms.length)&&!meilleureOffre)messages.push("Aucune pharmacie ne dispose de tous les médicaments demandés et quantités au même endroit. Les disponibilités partielles restent consultables.");if(villeFiltre&&meilleureOffre)messages.push("Dans "+villeFiltre+", la meilleure offre complète trouvée est chez "+meilleureOffre.nom+", à "+fcfa(totalPrix(meilleureOffre))+".");if(assurancesSelectionnees.length&&meilleureOffre)messages.push("Parmi les pharmacies compatibles avec votre assurance, la meilleure offre complète est chez "+meilleureOffre.nom+", à "+fcfa(totalPrix(meilleureOffre))+".");if(nearest)messages.push("La pharmacie la plus proche est "+nearest.nom+", à "+Math.round(Number(nearest.distance_km)*1000)+" mètres de votre position GPS.");if(sort==="prix"&&meilleureOffre)messages.push((basketMode||bulkTerms.length?"Le panier complet demandé est le moins cher chez ":"Le médicament est proposé au meilleur prix chez ")+meilleureOffre.nom+", à "+fcfa(totalPrix(meilleureOffre))+".");if(messages.length)notifierNAXA(messages.join(" "));},[loading,debounced,filtered,villeFiltre,rayonKm,locationStatus,sort,meilleureOffre,assurancesSelectionnees,basketMode,bulkTerms.join("|"),pValues.join("|")]);
 const toggleQuickFilter=(key:"stock"|"open"|"prescription")=>{const next={...activeFilters,[key]:!activeFilters[key]};setActiveFilters(next);setFilters(v=>({...v,[key]:next[key]}))};
 const activerDistance=async()=>{if(locationStatus!=="gps"&&locationStatus!=="manual"){if(await actualiserPosition()){setRayonKm("5");setSort("distance");setAscending(true);}else{notifierNAXA("La position GPS est nécessaire pour filtrer par distance. Autorisez la localisation dans votre navigateur puis réessayez.");}return;}setSort("distance");setAscending(true);setRayonKm(current=>current===""?"5":current==="5"?"10":current==="10"?"20":"");};
 const add=(r:Row)=>{
  const items=(basketMode||bulkTerms.length)?r.items:r.items.slice(0,1);
  if(!items.length)return;
  if(items.some(item=>rxIds.has(item.produit_id))){setError("Cette sélection contient un médicament soumis à ordonnance. La pharmacie doit valider la prescription avant sa mise au panier.");return;}
  const ids=new Set(lignes.map(line=>line.produit_id));
  items.forEach(item=>ids.add(item.produit_id));
  if(ids.size>10){setError("Votre panier peut contenir au maximum 10 médicaments. Réduisez la sélection.");return;}
  for(const [index,item] of items.entries()){
   const quantity=quantiteRecherchee(item,index,basketMode,pValues,bulkTerms,bulkQuantities);
   if(lignes.some(line=>line.produit_id===item.produit_id))changerQuantite(item.produit_id,quantity);
   else ajouter({produit_id:item.produit_id,nom:item.nom,dosage:item.dosage||""},quantity);
  }
  setAdded(r.pharmacie_id);notifierNAXA(items.length>1?items.length+" médicaments ajoutés au panier.":items[0].nom+" ajouté au panier.");
  window.setTimeout(()=>setAdded(v=>v===r.pharmacie_id?null:v),1200)
};
 const continuerAvecPharmacie=(r:Row)=>{
  const items=r.items??[];
  if(!items.length){setError("Aucun médicament confirmé pour cette pharmacie.");return;}
  const requestedById=new Map(pValues.map(value=>{const [id,q]=value.split(":");return [id,Math.max(1,Math.min(10,Number(q)||1))] as const;}));
  const planned=items.map((item,index)=>{
   const quantity=basketMode?(requestedById.get(item.produit_id)??1):quantiteRecherchee(item,index,false,pValues,bulkTerms,bulkQuantities);
   return {item,quantity};
  });
  if(planned.some(({item})=>rxIds.has(item.produit_id))){setError("Cette sélection contient un médicament soumis à ordonnance. La pharmacie doit valider la prescription avant sa mise au panier ; aucune validation médicale automatique n’est effectuée par le scan.");return;}
  const ids=new Set(lignes.map(line=>line.produit_id));
  planned.forEach(({item})=>ids.add(item.produit_id));
  if(ids.size>10){setError("Votre panier peut contenir au maximum 10 médicaments. Réduisez la sélection avant de continuer.");return;}
  for(const {item,quantity} of planned){
   const stockCap=Math.min(10,Math.max(0,Math.floor(Number(item.quantite)||0)));
   if(stockCap<1){setError("Ce produit n’est plus disponible dans cette pharmacie.");return;}
   const snapshot={prix_unitaire_fcfa:Number(item.prix)||0,quantite_max:stockCap,pharmacie_id:r.pharmacie_id,pharmacie_nom:r.nom};
   if(quantity>stockCap){setError("La quantité demandée dépasse le stock actuellement disponible dans cette pharmacie.");return;}
   if(lignes.some(line=>line.produit_id===item.produit_id))changerQuantite(item.produit_id,quantity,snapshot);
   else if(!ajouter({produit_id:item.produit_id,nom:item.nom,dosage:item.dosage||"",...snapshot},quantity)){
    setError("Un médicament n’a pas pu être ajouté au panier. Vérifiez les quantités et réessayez.");return;
   }
  }
  router.push("/commande/nouvelle?pharmacie="+r.pharmacie_id);
 };
 const back=()=>{if(window.history.length>1)router.back();else router.push("/")};
 return <main className="min-h-dvh bg-[#F4F8F5] pb-[calc(100px+env(safe-area-inset-bottom,0px))] text-[#0B3D26]">
  <EnTeteClient />
  <section className="relative z-20 mx-auto mt-7 max-w-[480px] rounded-[28px] bg-[#F4F8F5] px-3 pb-8 pt-5 sm:px-4">
   <form className="flex items-center gap-2" onSubmit={e=>{e.preventDefault();setDebounced(query.trim())}}>
    <div className="flex h-14 min-w-0 flex-1 items-center gap-2 rounded-full border border-[#D7E5DC] bg-white px-4 shadow-sm transition focus-within:border-[#0F6B3F] focus-within:ring-4 focus-within:ring-[#0F6B3F]/10"><span className="text-[#0F6B3F]"><I name="search" size={20}/></span><input value={query} onChange={e=>setQuery(e.target.value)} placeholder="Rechercher un médicament" aria-label="Médicament recherché" className="min-w-0 flex-1 bg-transparent text-sm font-semibold outline-none placeholder:font-normal placeholder:text-slate-400"/>{query&&<button type="button" aria-label="Effacer la recherche" onClick={()=>{setQuery("");setDebounced("")}} className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-slate-500 transition-transform active:rotate-90"><I name="x" size={18}/></button>}</div>
    <button type="submit" className="flex h-14 shrink-0 items-center justify-center rounded-2xl bg-[#FFE23D] px-4 text-sm font-extrabold text-[#0B3D26] shadow-sm">Rechercher</button>
   </form>
   <div className="mt-5 flex items-center gap-2 text-sm font-extrabold text-[#0B3D26]"><p aria-live="polite"><span className="text-[#D97706]">{loading?"Recherche…":`${filtered.length} résultat${filtered.length===1?"":"s"}`}</span>{!loading&&<> pour “{query.trim()}” à <span className="text-[#D97706]">{city||"Localisation non renseignée"}</span></>}</p></div>
   <div className="mt-3 flex flex-wrap items-center gap-2 rounded-2xl border border-[#D7E5DC] bg-white px-3 py-2.5 text-xs text-[#53685C]">
    <span aria-live="polite" className="flex min-w-0 flex-1 items-center gap-2">{locationStatus==="gps"?<><span className="h-2 w-2 rounded-full bg-emerald-500"/>Position GPS utilisée</>:locationStatus==="manual"?<><span className="h-2 w-2 rounded-full bg-emerald-500"/>Localité choisie : {city}</>:locationStatus==="pending"?<><span className="h-2 w-2 rounded-full bg-amber-400 motion-safe:animate-pulse"/>Recherche de votre position…</>:<><span className="h-2 w-2 rounded-full bg-amber-500"/>Localisation non renseignée</>}</span>
    <label className="sr-only" htmlFor="naxa-ville">Filtrer une ville</label><select id="naxa-ville" value={villeFiltre} onChange={e=>{const next=e.target.value;setVilleFiltre(next);if(next==="Douala"){setCoords(DOUALA);setCity("Douala");setLocationStatus("manual")}else if(next==="Yaoundé"){setCoords(CENTRE_CAPITALE);setCity("Yaoundé");setLocationStatus("manual")}else{setCoords(null);setCity("");setLocationStatus("fallback")}}} className="max-w-[125px] rounded-lg border border-[#D7E5DC] bg-white px-2 py-2 font-semibold text-[#0B3D26]"><option value="">Toutes les villes</option><option value="Yaoundé">Yaoundé</option><option value="Douala">Douala</option></select>
    <button type="button" onClick={()=>void actualiserPosition()} className="min-h-9 rounded-lg bg-[#0F6B3F] px-3 font-bold text-white disabled:opacity-60" disabled={locationStatus==="pending"}>{locationStatus === "gps" ? "Actualiser GPS" : "Utiliser le GPS"}</button>
   </div>
   <form onSubmit={event=>{event.preventDefault();void rechercherLocalite()}} className="mt-3 flex gap-2 rounded-2xl border border-[#D7E5DC] bg-white p-2">
    <input value={locationQuery} onChange={event=>{setLocationQuery(event.target.value);setCoords(null);setCity("");setLocationCandidates([]);setLocationStatus("fallback")}} aria-label="Ville ou localité au Cameroun" placeholder="Ville ou localité au Cameroun" className="min-w-0 flex-1 rounded-xl px-3 py-2 text-sm outline-none"/>
    <button type="submit" disabled={locationSearchBusy||locationQuery.trim().length<2} className="rounded-xl bg-[#0F6B3F] px-3 py-2 text-xs font-extrabold text-white disabled:opacity-40">{locationSearchBusy?"Recherche…":"Choisir la localité"}</button>
   </form>
   {locationSearchError&&<p role="status" className="mt-2 rounded-xl bg-amber-50 p-3 text-xs text-amber-900">{locationSearchError}</p>}
   {locationCandidates.length>0&&<ul className="mt-2 space-y-2 rounded-xl border border-[#D7E5DC] bg-white p-2" aria-label="Localités correspondantes">{locationCandidates.map(candidate=><li key={candidate.id}><button type="button" onClick={()=>choisirLocalite(candidate)} className="w-full rounded-lg px-3 py-2 text-left hover:bg-[#F2FAF5]"><strong className="block text-sm">{candidate.label}</strong><span className="text-xs text-slate-600">{[candidate.region,candidate.departement,candidate.arrondissement,candidate.commune,candidate.type].filter(Boolean).join(" · ")}</span></button></li>)}</ul>}
   <div className="mt-4 flex flex-wrap gap-2 px-1 pb-1" aria-label="Filtres de recherche">
    <label className="flex min-h-11 items-center gap-2 rounded-full border border-[#B18AFF] bg-white px-3 text-xs font-extrabold text-[#40216F]"><span>Ville</span><select aria-label="Filtrer par ville" value={villeFiltre} onChange={e=>setVilleFiltre(e.target.value)} className="max-w-[112px] bg-transparent py-2 text-xs font-bold outline-none"><option value="">Toutes</option><option value="Yaoundé">Yaoundé</option><option value="Douala">Douala</option></select></label>
    <button type="button" onClick={()=>void activerDistance()} aria-pressed={Boolean(rayonKm)} className={"flex min-h-11 items-center gap-2 rounded-full border border-[#FF9B42] px-4 text-xs font-extrabold "+(rayonKm?"bg-[#FFB45C] text-[#542600]":"bg-white text-[#8A4300]")}><I name="pin" size={15}/>{locationStatus==="gps"?(rayonKm?"Distance ≤ "+rayonKm+" km":"Distance"):"Activer GPS"}</button>
    <button type="button" onClick={()=>{setSort("prix");setAscending(v=>sort==="prix"?!v:true)}} aria-pressed={sort==="prix"} className={"flex min-h-11 items-center gap-2 rounded-full border border-[#78C94B] px-4 text-xs font-extrabold "+(sort==="prix"?"bg-[#B8F58A] text-[#21450E]":"bg-white text-[#32651B]")}>Prix <I name="sort" size={14}/>{sort==="prix"?(ascending?"↑":"↓"):""}</button>
    <button type="button" onClick={()=>setFilterOpen(v=>!v)} aria-expanded={filterOpen} aria-controls="assurance-options" className={"flex min-h-11 items-center gap-2 rounded-full border border-[#67B8FF] px-4 text-xs font-extrabold "+(filterOpen?"bg-[#DDF0FF] text-[#16446A]":"bg-white text-[#16446A]")}>Assurance <span aria-hidden="true">{filterOpen?"⌃":"⌄"}</span></button>
   </div>
   {filterOpen&&<section id="assurance-options" aria-label="Assurances" className="mt-2 rounded-2xl border border-[#67B8FF]/60 bg-white p-3 shadow-sm"><p className="text-xs leading-5 text-[#53685C]">Les pharmacies sont filtrées selon leurs conventions actives et leurs dates de validité. Plusieurs assureurs peuvent être sélectionnés.</p>{assureurs.length===0?<p className="mt-2 text-xs font-semibold text-amber-800">Aucun assureur actif n’est actuellement référencé dans cette base.</p>:<div className="mt-3 grid grid-cols-2 gap-2">{assureurs.map(a=><button key={a.id} type="button" aria-pressed={assurancesSelectionnees.includes(a.id)} onClick={()=>setAssurancesSelectionnees(current=>current.includes(a.id)?current.filter(id=>id!==a.id):[...current,a.id])} className={"min-h-11 rounded-xl border px-3 text-left text-sm font-semibold "+(assurancesSelectionnees.includes(a.id)?"border-[#67B8FF] bg-[#DDF0FF] text-[#16446A]":"border-[#D7E5DC] bg-[#F8FBF9] text-[#344B3D]")}>{assurancesSelectionnees.includes(a.id)?"✓ ":""}{a.nom}</button>)}</div>}{assurancesSelectionnees.length>0&&<button type="button" onClick={()=>setAssurancesSelectionnees([])} className="mt-3 text-xs font-bold text-[#16446A] underline">Effacer les assurances sélectionnées</button>}</section>}
   {rayonKm&&locationStatus==="gps"&&<p className="mt-2 rounded-xl bg-orange-50 px-3 py-2 text-xs font-semibold text-orange-900">Résultats limités à {rayonKm} km de votre position GPS. Appuyez sur Distance pour élargir ou retirer le rayon.</p>}
   {!loading&&!error&&(basketMode||bulkTerms.length>0)&&filtered.length>0&&!meilleureOffre&&<p role="status" className="mt-4 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm font-semibold text-amber-900">Aucune pharmacie ne propose tous les médicaments demandés et leurs quantités. Les offres partielles restent visibles, mais elles ne sont pas présentées comme un panier complet au meilleur prix.</p>}
   {!loading&&!error&&(query.trim()||basketMode||bulkTerms.length>0)&&filtered.length===0&&<p role="status" className="mt-4 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm font-semibold text-amber-900">{assurancesSelectionnees.length?"Aucune pharmacie partenaire ne possède actuellement une convention active correspondant à l’assurance sélectionnée et aux autres filtres.":"Aucune pharmacie partenaire ne correspond à tous les filtres sélectionnés."}</p>}
   {error&&<div role="alert" className="mt-4 rounded-2xl border border-red-200 bg-white p-4 text-sm text-red-800"><p>{error}</p><button type="button" onClick={()=>setDebounced(query.trim())} className="mt-2 font-bold underline">Réessayer</button></div>}
   {loading&&<div className="mt-5 space-y-4" aria-label="Chargement des pharmacies">{[0,1,2].map(n=><div key={n} className="animate-pulse rounded-[20px] bg-white p-4 shadow-sm"><div className="h-5 w-2/3 rounded bg-[#E5EEE8]"/><div className="mt-3 h-4 w-1/2 rounded bg-[#E5EEE8]"/><div className="mt-5 h-9 w-1/3 rounded bg-[#E5EEE8]"/></div>)}</div>}
   {!loading&&!error&&query.trim()&&<section className="mt-5 space-y-3" aria-live="polite"><div className="rounded-[20px] bg-white p-5 shadow-sm"><h2 className="font-extrabold">Catalogue des médicaments</h2><p className="mt-2 text-sm text-[#53685C]">Les fiches restent visibles même lorsqu’aucune pharmacie partenaire ne propose une offre confirmée. Le stock, le prix et la localisation ne sont affichés que pour des offres partenaires vérifiées.</p></div>{catalogueLoading&&<p className="rounded-xl bg-white p-4 text-sm text-[#53685C]">Recherche dans le catalogue…</p>}{!catalogueLoading&&catalogue.length===0&&<div className="rounded-xl bg-white p-4 text-sm text-[#53685C]">Aucune fiche correspondante n’a été trouvée dans les sources interrogées. Essayez le nom de la substance active.</div>}{catalogue.map((m)=> <article key={m.id} className="relative rounded-[20px] border border-[#E4ECE6] bg-white p-4 pr-14 shadow-sm"><button type="button" onClick={()=>toggleFavori({id:m.id,nom:m.name,dosage:m.form,photo_url:m.imageUrl,prix:null,pharmacie:"Prix et pharmacie à confirmer",demo:true})} aria-label={favoriIds.has(m.id)?`Retirer ${m.name} des favoris`:`Ajouter ${m.name} aux favoris`} aria-pressed={favoriIds.has(m.id)} className={`absolute right-3 top-3 flex h-10 w-10 items-center justify-center rounded-full border shadow-sm transition-transform active:scale-95 ${favoriIds.has(m.id)?"border-red-200 bg-red-50 text-red-600":"border-red-200 bg-white text-red-500"}`}><LiquidHeart selected={favoriIds.has(m.id)}/></button><div className="flex items-start gap-3"><div className="flex shrink-0 gap-1.5"><img src={m.imageUrl||"/medicaments/placeholder.svg"} onError={(e)=>{e.currentTarget.onerror=null;e.currentTarget.src="/medicaments/placeholder.svg";if(m.imageUrl)setCatalogue((current)=>current.map((item)=>item.id===m.id?{...item,imageUrl:null,imageSource:null,imageSourceUrl:null,imageLicense:null,imageAttribution:null}:item))}} alt={m.imageUrl?"Image de référence du médicament":"Illustration neutre : photo non disponible"} title={m.imageSource?m.imageSource:"Photo non disponible"} className="h-24 w-24 shrink-0 rounded-xl border border-[#E4ECE6] bg-slate-50 object-contain" loading="lazy"/>{m.imageVariants?.comprime?.url&&m.imageVariants.comprime.url!==m.imageUrl&&<img src={m.imageVariants.comprime.url} onError={(e)=>{e.currentTarget.onerror=null;e.currentTarget.src="/medicaments/placeholder.svg"}} alt="Référence visuelle de la forme pharmaceutique — vérifier le produit local" title={m.imageVariants.comprime.licence} className="h-24 w-24 shrink-0 rounded-xl border border-[#E4ECE6] bg-slate-50 object-contain" loading="lazy"/>}</div><div className="min-w-0"><h3 className="font-extrabold text-[#0B3D26]">{m.name}</h3>{m.brand&&<p className="text-sm text-[#53685C]">{m.brand}</p>}{m.activeIngredient&&<p className="mt-1 text-sm"><strong>Substance active :</strong> {m.activeIngredient}</p>}{m.form&&<p className="text-sm"><strong>Forme :</strong> {m.form}</p>}</div></div>{m.definition&&<p className="mt-3 text-sm text-[#53685C]"><strong>Description :</strong> {m.definition}</p>}{m.indications&&<p className="mt-2 text-sm text-[#53685C]"><strong>Indications générales :</strong> {m.indications}</p>}{m.imageUrl&&<p className="mt-2 text-xs text-[#78621B]">Photo de référence uniquement : le conditionnement peut différer de celui vendu au Cameroun.</p>}{m.imageSourceUrl&&m.imageLicense&&<p className="mt-2 text-xs text-[#53685C]">Image : {m.imageAttribution&&<span>{m.imageAttribution} · </span>}<a href={m.imageSourceUrl} target="_blank" rel="noreferrer" className="underline">source et licence</a> — {m.imageLicense}</p>}{m.imageVariants&&<div className="mt-1 flex flex-wrap gap-x-3 gap-y-1 text-xs text-[#53685C]">{m.imageVariants.boite&&<a href={m.imageVariants.boite.sourceUrl} target="_blank" rel="noreferrer" className="underline">Boîte · {m.imageVariants.boite.licence}{m.imageVariants.boite.attribution?" · "+m.imageVariants.boite.attribution:""}</a>}{m.imageVariants.comprime&&<a href={m.imageVariants.comprime.sourceUrl} target="_blank" rel="noreferrer" className="underline">Forme pharmaceutique · {m.imageVariants.comprime.licence}{m.imageVariants.comprime.attribution?" · "+m.imageVariants.comprime.attribution:""}</a>}</div>}<p className={`mt-3 rounded-lg px-3 py-2 text-xs font-semibold ${m.availability==="disponible"?"bg-emerald-50 text-emerald-800":m.availability==="indisponible"?"bg-slate-100 text-slate-700":"bg-amber-50 text-amber-900"}`}>{m.availability==="disponible"?"Stock confirmé chez "+(m.partnerPharmacyCount??0)+" pharmacie(s) partenaire(s)"+(m.lowestPartnerPrice!==null?" · dès "+fcfa(m.lowestPartnerPrice):""):m.availability==="indisponible"?"Aucune offre disponible dans le réseau partenaire.":"Disponibilité non vérifiée : contactez une pharmacie pour confirmation."}</p>{filtered.length===0&&<p className="mt-2 text-xs text-[#53685C]">Les résultats de pharmacies peuvent aussi être limités par vos filtres ou votre localisation.</p>}{m.cameroonRegulatoryReference&&<a href={m.cameroonRegulatoryReference} target="_blank" rel="noreferrer" className="mt-2 inline-block text-xs font-semibold underline">Vérifier l’autorisation au Cameroun (DPML)</a>}</article>)}</section>}
   {!loading&&!query.trim()&&!basketMode&&<div className="mt-5 rounded-[20px] bg-white p-5 text-sm text-[#53685C]">Saisissez un médicament pour voir les pharmacies partenaires qui l&apos;ont en stock.</div>}
   <div className="mt-5 space-y-4">{filtered.map((r,index)=>{const item=r.items[0],price=totalPrix(r),isCheapest=r.pharmacie_id===cheapest,href=item?`/offre/${r.pharmacie_id}/${item.produit_id}`:"/client",photo=r.photo_path&&(r.photo_path.startsWith(`${process.env.NEXT_PUBLIC_SUPABASE_URL}/storage/v1/object/public/pharmacies-photos/`)||/^\/pharmacies\/[a-zA-Z0-9._-]+$/.test(r.photo_path))?r.photo_path:null;
    return <article key={r.pharmacie_id} style={{animationDelay:`${Math.min(index*80,400)}ms`}} className="naxa-enter relative rounded-[20px] border border-[#E4ECE6] bg-white p-4 shadow-[0_6px_18px_rgba(0,0,0,0.08)] transition-transform active:scale-[0.99]"><button type="button" onClick={()=>item&&toggleFavori({id:item.produit_id,nom:item.nom,dosage:item.dosage,photo_url:null,prix:Number(item.prix)||0,pharmacie:r.nom,demo:false})} disabled={!item} aria-label={item?(favoriIds.has(item.produit_id)?`Retirer ${item.nom} des favoris`:`Ajouter ${item.nom} aux favoris`):"Favori indisponible"} aria-pressed={item?favoriIds.has(item.produit_id):false} className={`absolute right-3 top-3 z-10 flex h-10 w-10 items-center justify-center rounded-full border shadow-sm transition-transform active:scale-95 disabled:opacity-40 ${item&&favoriIds.has(item.produit_id)?"border-red-200 bg-red-50 text-red-600":"border-[#D8E5DC] bg-white text-red-500"}`}><LiquidHeart selected={Boolean(item&&favoriIds.has(item.produit_id))}/></button>
     <div className="flex items-start gap-3"><Link href={href} aria-label={`Ouvrir la fiche de ${r.nom}`} className={`flex h-14 w-14 shrink-0 items-center justify-center rounded-[14px] border ${r.de_garde ? "border-[#0F6B3F] ring-2 ring-[#DFF0E3]" : "border-[#E0EAE3]"} bg-white text-[#0F6B3F]`}>{photo?<img src={photo} alt={`Logo de ${r.nom}`} className="h-full w-full rounded-[14px] object-contain"/>:<span className="flex h-11 w-11 items-center justify-center rounded-xl bg-[#0F6B3F] text-white"><I name={index===0?"pill":"building"} size={23}/></span>}</Link><div className="min-w-0 flex-1"><Link href={href} className="block text-[19px] font-extrabold leading-6 text-[#0B3D26]">{r.nom}</Link><p className="mt-1 flex items-center gap-1.5 text-xs font-semibold text-[#0F6B3F]"><span className="h-2 w-2 rounded-full bg-emerald-500 motion-safe:animate-pulse"/>{bulkTerms.length>0?`${r.trouves}/${r.demandes} médicaments demandés disponibles`:r.trouves>0?`En stock • ${item?.quantite??r.trouves} boîtes disponibles`:"Disponibilité à confirmer"}</p></div></div>
     <div className="mt-4 flex flex-wrap items-center justify-between gap-2"><p className="text-[30px] font-black leading-tight tracking-tight text-[#0B3D26]">{fcfa(price)}</p>{isCheapest&&<span className="inline-flex items-center gap-1 rounded-xl bg-[#FFF3B0] px-2 py-1.5 text-xs font-extrabold text-[#0B3D26]"><I name="star" size={14}/>Le moins cher</span>}</div>
     <div className="mt-3 flex items-start justify-between gap-3"><div className="min-w-0 flex-1 text-sm text-[#64776B]"><p className="flex items-start gap-1.5"><span className="mt-0.5"><I name="pin" size={15}/></span><span>{Number(r.distance_km).toFixed(1)} km • {[r.quartier,r.ville||"Localisation non renseignée"].filter(Boolean).join(", ")}</span></p>{r.de_garde&&<p className="mt-2 inline-flex items-center gap-1.5 rounded-full bg-[#DFF0E3] px-2.5 py-1 text-xs font-bold text-[#0F6B3F]"><I name="clock" size={14}/>Ouvert / pharmacie de garde</p>}{bulkTerms.length>0?<><ul className="mt-2 space-y-1 text-xs text-[#53685C]">{r.items.map(entry=><li key={entry.produit_id}>{entry.nom}{entry.dosage?" · "+entry.dosage:""} — {entry.quantite_demandee??1} demandée(s)</li>)}</ul>{r.trouves!==r.demandes&&<p className="mt-2 rounded-lg bg-amber-50 px-2 py-1.5 text-xs font-semibold text-amber-900">Sélection incomplète : quantité insuffisante ou médicament non trouvé. Aucun ajout groupé possible.</p>}</>:item&&<p className="mt-2 text-xs text-[#53685C]">{item.nom}{item.dosage?" · "+item.dosage:""}</p>}</div><button type="button" onClick={()=>add(r)} disabled={!item||r.trouves===0||added===r.pharmacie_id||(bulkTerms.length>0&&r.trouves!==r.demandes)} className="flex min-h-[50px] min-w-[106px] shrink-0 items-center justify-center gap-2 rounded-[14px] bg-[#FFE23D] px-3 text-sm font-extrabold text-[#0B3D26] shadow-sm transition-transform active:scale-[0.96] disabled:opacity-70">{added===r.pharmacie_id?"Ajouté ✓":<><I name="cart" size={17}/>Ajouter</>}</button></div>
     {(basketMode || bulkTerms.length > 0) && r.trouves===r.demandes && <button type="button" onClick={()=>continuerAvecPharmacie(r)} className="btn btn-vert mt-4 w-full">Continuer avec cette pharmacie</button>}
    </article>})}</div>
  </section>

 </main>;
}
export default function Page(){return <Suspense fallback={<main className="min-h-dvh bg-[#F4F8F5] p-6"><div className="mx-auto max-w-3xl"><SkeletonReveal animate pending reveal={false} label="Chargement de la recherche" variant="threads">{null}</SkeletonReveal></div></main>}><ResultsContent/></Suspense>}
