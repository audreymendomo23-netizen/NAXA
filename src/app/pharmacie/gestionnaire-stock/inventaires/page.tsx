import { GestionnaireStockSidebar } from "@/components/pharmacie/GestionnaireStockSidebar";
import { loadStockWorkflowScope } from "@/lib/pharmacie/stock-workflow-scope";
import {
  ajouterLigneInventaireStock,
  annulerInventaireStock,
  cloturerInventaireStock,
  compterLigneInventaire,
  creerInventaireStock,
} from "./actions";

const confirmations: Record<string, string> = {
  cree: "Inventaire créé.",
  ligne: "Référence ajoutée au comptage.",
  cloture: "Inventaire clôturé et écarts appliqués au stock.",
  annule: "Inventaire annulé sans ajustement du stock.",
};

const errors: Record<string, string> = {
  perimetre: "Périmètre pharmacie indisponible.",
  validation: "Vérifiez la pharmacie et les informations saisies.",
  creation: "Impossible de créer l’inventaire. Vérifiez les droits et la cohérence du stock.",
  preparation: "Préparation interrompue. Vérifiez l’état de l’inventaire avant de poursuivre.",
  cloture: "Clôture refusée. Vérifiez que toutes les lignes sont comptées et que les lots sont cohérents.",
  comptage: "Comptage refusé. Vérifiez la quantité et l’état de l’inventaire.",
  ligne: "Référence non ajoutée. Vérifiez son stock et si elle est déjà présente.",
  annulation: "Annulation refusée. Vérifiez le statut et les droits du compte.",
};

const statusLabels: Record<string, string> = {
  brouillon: "Brouillon",
  en_cours: "En cours",
  cloture: "Clôturé",
  annule: "Annulé",
};

const dateTime = new Intl.DateTimeFormat("fr-CM", {
  dateStyle: "medium",
  timeStyle: "short",
  timeZone: "Africa/Douala",
});

const fieldClass = "mt-1 min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2";
const primaryClass = "min-h-11 rounded-lg bg-[#0B3D26] px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-900 disabled:opacity-50";
const secondaryClass = "min-h-11 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold hover:bg-slate-50 disabled:opacity-50";

type Product = { nom: string; dosage: string | null };
type StockRow = { pharmacie_id: string; produit_id: string; produits: Product | null };
type InventoryLine = {
  id: string;
  produit_id: string;
  quantite_theorique: number;
  quantite_comptee: number | null;
  ecart: number;
  produits: Product | null;
  stocks_lots: {
    numero_lot: string;
    date_peremption: string | null;
    bloque: boolean;
    emplacement: string | null;
  } | null;
};
type Inventory = {
  id: string;
  pharmacie_id: string;
  type: string;
  statut: string;
  reference: string | null;
  created_at: string;
  closed_at: string | null;
  inventaire_lignes: InventoryLine[];
};

export default async function InventairesPage({
  searchParams,
}: {
  searchParams?: Promise<{ ok?: string; erreur?: string }>;
}) {
  const filters = await searchParams;
  const { sb, ids } = await loadStockWorkflowScope("/pharmacie/gestionnaire-stock/inventaires");

  if (!ids.length) {
    return <main className="p-5">Impossible de déterminer le périmètre pharmacie.</main>;
  }

  const [pharmaciesResult, stockResult, inventoryResult] = await Promise.all([
    sb.from("pharmacies").select("id,nom").in("id", ids),
    sb.from("stocks").select("pharmacie_id,produit_id,produits(nom,dosage)").in("pharmacie_id", ids).limit(1000),
    sb.from("inventaires")
      .select("id,pharmacie_id,type,statut,reference,created_at,closed_at,inventaire_lignes(id,produit_id,quantite_theorique,quantite_comptee,ecart,produits(nom,dosage),stocks_lots(numero_lot,date_peremption,bloque,emplacement))")
      .in("pharmacie_id", ids)
      .order("created_at", { ascending: false })
      .limit(50),
  ]);
  const pharmacies = pharmaciesResult.data ?? [];
  const pharmacyNames = new Map(pharmacies.map((pharmacy) => [pharmacy.id, pharmacy.nom]));
  const stock = (stockResult.data ?? []) as unknown as StockRow[];
  const inventories = (inventoryResult.data ?? []) as unknown as Inventory[];

  return (
    <main className="min-h-screen bg-[#F4F8F5] px-4 py-5 text-slate-950 sm:px-6">
      <div className="mx-auto grid max-w-7xl items-start gap-5 lg:grid-cols-[16rem_minmax(0,1fr)]">
        <GestionnaireStockSidebar active="/pharmacie/gestionnaire-stock/inventaires" />
        <div className="min-w-0 space-y-6">
          <header className="border-b border-emerald-950/15 pb-4">
            <h1 className="text-3xl font-bold tracking-tight text-[#0B3D26]">Inventaires</h1>
            <p className="mt-1 text-sm text-slate-600">Préparez les lignes, comptez le stock et appliquez les écarts à la clôture.</p>
          </header>
          {filters?.ok && <p role="status" className="border-l-4 border-emerald-700 bg-emerald-50 p-3 text-sm">{confirmations[filters.ok] || "Opération enregistrée."}</p>}
          {filters?.erreur && <p role="alert" className="border-l-4 border-red-700 bg-red-50 p-3 text-sm">{errors[filters.erreur] || "Opération refusée. Vérifiez les données et les droits."}</p>}
          <p className="border-l-4 border-amber-600 bg-amber-50 p-3 text-sm text-amber-950">
            Suspendez les mouvements de stock de la pharmacie pendant le comptage. Les ventes et les réceptions externes ne sont pas toutes bloquées automatiquement.
          </p>
          <section aria-labelledby="nouvel-inventaire" className="rounded-xl border border-slate-200 bg-white p-4 sm:p-5">
            <h2 id="nouvel-inventaire" className="text-lg font-bold">Démarrer un inventaire</h2>
            {pharmaciesResult.error || !pharmacies.length ? (
              <p role="alert" className="mt-3 text-sm text-red-900">La liste des pharmacies autorisées est indisponible.</p>
            ) : (
              <form action={creerInventaireStock} className="mt-3 grid items-end gap-3 sm:grid-cols-2">
                <label className="text-sm font-semibold">Pharmacie
                  <select name="pharmacie_id" required className={fieldClass}>
                    {pharmacies.map((pharmacy) => <option key={pharmacy.id} value={pharmacy.id}>{pharmacy.nom || pharmacy.id}</option>)}
                  </select>
                </label>
                <label className="text-sm font-semibold">Type
                  <select name="type" className={fieldClass}><option value="complet">Complet</option><option value="cible">Ciblé</option></select>
                </label>
                <label className="text-sm font-semibold">Référence facultative
                  <input name="reference" maxLength={80} className={fieldClass} />
                </label>
                <button className={primaryClass}>Créer et préparer les lignes</button>
              </form>
            )}
          </section>
          <section aria-labelledby="liste-inventaires" className="space-y-3">
            <h2 id="liste-inventaires" className="text-lg font-bold">Inventaires récents</h2>
            {inventoryResult.error && <p role="alert" className="text-sm text-red-900">La lecture des inventaires est indisponible.</p>}
            {!inventories.length && !inventoryResult.error && <p className="text-sm text-slate-600">Aucun inventaire enregistré.</p>}
            {inventories.map((inventory) => {
              const editable = inventory.statut === "brouillon" || inventory.statut === "en_cours";
              const counted = inventory.inventaire_lignes.filter((line) => line.quantite_comptee !== null).length;
              const products = stock.filter((product) => product.pharmacie_id === inventory.pharmacie_id);
              const title = inventory.reference || "Inventaire " + inventory.id.slice(0, 8).toUpperCase();
              return (
                <article key={inventory.id} aria-labelledby={inventory.id} className="space-y-4 rounded-xl border border-slate-200 bg-white p-4 sm:p-5">
                  <header>
                    <h3 id={inventory.id} className="break-words text-base font-bold">{title}</h3>
                    <p className="mt-1 text-sm text-slate-600">
                      {pharmacyNames.get(inventory.pharmacie_id) || "Pharmacie"} · {inventory.type === "cible" ? "Ciblé" : "Complet"} · {statusLabels[inventory.statut] || inventory.statut} · {dateTime.format(new Date(inventory.created_at))}
                    </p>
                    <p className="mt-2 text-sm font-semibold text-[#0B3D26]">{counted} / {inventory.inventaire_lignes.length} lignes comptées</p>
                  </header>
                  {editable && (stockResult.error ? (
                    <p role="alert" className="text-sm text-red-900">Les références de stock sont indisponibles.</p>
                  ) : products.length > 0 ? (
                    <form action={ajouterLigneInventaireStock} className="grid items-end gap-2 border-y border-slate-200 py-3 sm:grid-cols-[minmax(0,1fr)_auto]">
                      <input type="hidden" name="inventaire_id" value={inventory.id} />
                      <label className="text-sm font-semibold">Ajouter une référence ciblée
                        <select name="produit_id" required className={fieldClass}>
                          <option value="">Sélectionnez une référence</option>
                          {products.map((product) => <option key={product.produit_id} value={product.produit_id}>{product.produits?.nom || product.produit_id} {product.produits?.dosage}</option>)}
                        </select>
                      </label>
                      <button className={secondaryClass}>Ajouter au comptage</button>
                    </form>
                  ) : <p className="text-sm text-slate-600">Aucune référence disponible pour cette pharmacie.</p>)}
                  {!inventory.inventaire_lignes.length && <p className="text-sm text-slate-600">Aucune ligne à compter.</p>}
                  <ul className="divide-y divide-slate-200">
                    {inventory.inventaire_lignes.map((line) => {
                      const name = line.produits?.nom || line.produit_id;
                      const lot = line.stocks_lots;
                      return (
                        <li key={line.id} className="grid gap-2 py-3 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-center">
                          <div className="min-w-0">
                            <p className="break-words text-sm font-semibold">{name} {line.produits?.dosage}</p>
                            <p className="text-sm text-slate-600">Théorique {line.quantite_theorique} · {line.quantite_comptee === null ? "À compter" : `Compté ${line.quantite_comptee} · Écart ${line.ecart}`}</p>
                            {lot && <p className="break-words text-xs text-slate-600">Lot {lot.numero_lot} · Péremption {lot.date_peremption || "inconnue"}{lot.bloque ? " · Bloqué" : ""}{lot.emplacement ? ` · ${lot.emplacement}` : ""}</p>}
                          </div>
                          {editable && <form action={compterLigneInventaire} className="flex flex-wrap items-end gap-2">
                            <input type="hidden" name="ligne_id" value={line.id} />
                            <label className="w-32 text-xs font-semibold">Quantité comptée
                              <input aria-label={`Quantité comptée pour ${name}${lot ? `, lot ${lot.numero_lot}` : ""}`} type="number" min="0" step="1" required name="quantite_comptee" defaultValue={line.quantite_comptee ?? ""} className={fieldClass} />
                            </label>
                            <button className={secondaryClass}>Enregistrer</button>
                          </form>}
                        </li>
                      );
                    })}
                  </ul>
                  {editable && <footer className="flex flex-wrap items-end gap-3 border-t border-slate-200 pt-4">
                    <form action={cloturerInventaireStock}>
                      <input type="hidden" name="inventaire_id" value={inventory.id} />
                      <button className={primaryClass}>Clôturer et appliquer les écarts</button>
                    </form>
                    <form action={annulerInventaireStock} className="flex flex-wrap items-center gap-2">
                      <input type="hidden" name="inventaire_id" value={inventory.id} />
                      <label className="flex min-h-11 items-center gap-2 text-sm text-red-900"><input type="checkbox" name="confirmation" value="oui" required /> Confirmer l’annulation</label>
                      <button className={secondaryClass}>Annuler</button>
                    </form>
                  </footer>}
                  {inventory.statut === "cloture" && inventory.closed_at && <p className="text-sm text-emerald-900">Clôturé le {dateTime.format(new Date(inventory.closed_at))}</p>}
                </article>
              );
            })}
          </section>
        </div>
      </div>
    </main>
  );
}
