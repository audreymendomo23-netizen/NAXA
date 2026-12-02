import { accountingPeriod, accountingSourceIncomplete } from "@/lib/compta/accounting-period";
import Link from "next/link";
import { redirect } from "next/navigation";
import { supabaseServer } from "@/lib/supabase/server";

export const dynamic = "force-dynamic";

const fcfa = (value: number) => new Intl.NumberFormat("fr-CM", {
  style: "currency", currency: "XAF", maximumFractionDigits: 0,
}).format(value);


export default async function RapportsExportsPage({ searchParams }: { searchParams?: Promise<{ debut?: string; fin?: string }> }) {
  const filters = await searchParams;
  const sb = supabaseServer();
  const { data: auth } = await sb.auth.getUser();
  if (!auth.user) redirect("/connexion?retour=/pharmacie/comptable/rapports-exports");
  const [{ data: profile, error: profileError }, { data: activeRole, error: roleError }, { data: pharmacieId, error: pharmacyError }] = await Promise.all([
    sb.from("profiles").select("actif").eq("id", auth.user.id).maybeSingle(),
    sb.rpc("naxa_business_function"),
    sb.rpc("naxa_active_role_pharmacy"),
  ]);
  if (profileError || roleError || pharmacyError || !profile || profile.actif !== true
    || activeRole !== "comptable" || typeof pharmacieId !== "string" || !pharmacieId) redirect("/pharmacie");
  const { data: allowed, error: permissionError } = await sb.rpc("compta_scope_autorise", { p_pharmacie: pharmacieId });
  if (permissionError || allowed !== true) redirect("/pharmacie");

  const period = accountingPeriod(filters?.debut, filters?.fin);
  const debut = period.debut ?? "";
  const fin = period.fin ?? "";
  const invalidPeriod = period.invalid;
  const fromTimestamp = period.from;
  const toTimestamp = period.until;

  let salesQuery = sb.from("ventes").select("statut,total_net,created_at,paid_at", { count: "exact" })
    .eq("pharmacie_id", pharmacieId).order("created_at", { ascending: false }).limit(5000);
  let expensesQuery = sb.from("depenses").select("montant,date_depense,statut", { count: "exact" })
    .eq("pharmacie_id", pharmacieId).order("date_depense", { ascending: false }).limit(5000);
  let cashQuery = sb.from("tresorerie_mouvements").select("montant,date_operation,nature", { count: "exact" })
    .eq("pharmacie_id", pharmacieId).order("date_operation", { ascending: false }).limit(5000);
  let entriesQuery = sb.from("compta_ecriture").select("id,date_ecriture", { count: "exact" })
    .eq("pharmacie_id", pharmacieId).order("date_ecriture", { ascending: false }).limit(5000);
  if (fromTimestamp) {
    salesQuery = salesQuery.gte("created_at", fromTimestamp);
    expensesQuery = expensesQuery.gte("date_depense", debut);
    cashQuery = cashQuery.gte("date_operation", fromTimestamp);
    entriesQuery = entriesQuery.gte("date_ecriture", debut);
  }
  if (toTimestamp) {
    salesQuery = salesQuery.lt("created_at", toTimestamp);
    expensesQuery = expensesQuery.lte("date_depense", fin!);
    cashQuery = cashQuery.lt("date_operation", toTimestamp);
    entriesQuery = entriesQuery.lte("date_ecriture", fin!);
  }
  const [salesResult, expensesResult, cashResult, entriesResult] = invalidPeriod
    ? [{ data: null, error: { message: "Période invalide" }, count: null }, { data: null, error: { message: "Période invalide" }, count: null }, { data: null, error: { message: "Période invalide" }, count: null }, { data: null, error: { message: "Période invalide" }, count: null }] as const
    : await Promise.all([salesQuery, expensesQuery, cashQuery, entriesQuery]);
  const { data: scheduledReports, error: scheduledReportsError } = await sb.from("rapports")
    .select("id,periode,du,au,texte,created_at,contenu")
    .eq("scope_type", "PHARMACIE").eq("scope_pharmacie_id", pharmacieId)
    .not("contenu->compta_naxa", "is", null)
    .order("created_at", { ascending: false }).limit(12);
  const { data: exportHistory, error: exportHistoryError } = await sb.from("compta_audit")
    .select("sequence_no,acteur_id,action,objet_type,objet_id,resultat,motif,horodatage")
    .eq("pharmacie_id", pharmacieId).eq("action", "export_generation")
    .order("horodatage", { ascending: false }).limit(50);

  const sales = salesResult.data ?? [];
  const expenses = expensesResult.data ?? [];
  const movements = cashResult.data ?? [];
  const entries = entriesResult.data ?? [];
  const hasErrors = Boolean(salesResult.error || expensesResult.error || cashResult.error || entriesResult.error);
  const paidSales = sales.filter(row => row.statut === "payee");
  const totalPaid = paidSales.reduce((sum, row) => sum + Number(row.total_net ?? 0), 0);
  const expenseTotal = expenses.reduce((sum, row) => sum + Number(row.montant ?? 0), 0);
  const movementTotal = movements.reduce((sum, row) => sum + Number(row.montant ?? 0), 0);
  const truncated = [salesResult, expensesResult, cashResult, entriesResult].some(result => accountingSourceIncomplete(result.count, result.data?.length ?? 0));
  const qs = (type: string, format: string) => {
    const params = new URLSearchParams({ type, format });
    if (debut) params.set("debut", debut);
    if (fin) params.set("fin", fin);
    return "/api/pharmacie/comptable/exports?" + params.toString();
  };

  return <main className="mx-auto max-w-7xl space-y-5 px-4 py-5 pb-16">
    <header className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-naxa-green-900 p-5 text-white">
      <div><p className="text-xs font-semibold uppercase tracking-wide text-emerald-100">NAXA · Comptable</p><h1 className="mt-1 text-2xl font-extrabold">Rapports & exports</h1><p className="mt-1 text-sm text-emerald-100">Synthèses issues des sources métier, sans données de santé nominatives</p></div>
      <Link href="/pharmacie/comptable" className="rounded-full border border-white/70 px-4 py-2 text-sm font-semibold">Retour au tableau de bord</Link>
    </header>
    <form className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 sm:grid-cols-3">
      <label className="text-sm font-medium text-slate-700">Début de période<input name="debut" type="date" defaultValue={debut} className="mt-1 block min-h-11 w-full rounded-xl border border-slate-300 px-3" /></label>
      <label className="text-sm font-medium text-slate-700">Fin de période<input name="fin" type="date" defaultValue={fin} className="mt-1 block min-h-11 w-full rounded-xl border border-slate-300 px-3" /></label>
      <div className="flex items-end gap-2"><button className="min-h-11 rounded-xl bg-naxa-green-900 px-4 font-semibold text-white">Appliquer</button><Link href="/pharmacie/comptable/rapports-exports" className="rounded-xl border border-slate-300 px-4 py-3 text-sm">Réinitialiser</Link></div>
    </form>
    {invalidPeriod && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">Période invalide : vérifiez les dates et leur ordre.</p>}
    {hasErrors && !invalidPeriod && <p role="alert" className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">Certaines sources ne sont pas accessibles. Les indicateurs concernés ne doivent pas être interprétés comme des zéros ou comme un état complet.</p>}
    <section className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      <article className="rounded-2xl border border-slate-200 bg-white p-4"><p className="text-sm text-slate-600">Ventes payées chargées</p><p className="mt-2 text-2xl font-extrabold">{salesResult.error ? "—" : paidSales.length}</p><p className="mt-1 text-sm text-slate-600">{salesResult.error ? "—" : fcfa(totalPaid)}</p><p className="text-xs text-slate-500">Total net des ventes payées chargées</p></article>
      <article className="rounded-2xl border border-slate-200 bg-white p-4"><p className="text-sm text-slate-600">Dépenses enregistrées</p><p className="mt-2 text-2xl font-extrabold">{expensesResult.error ? "—" : expenses.length}</p><p className="mt-1 text-sm text-slate-600">{expensesResult.error ? "—" : fcfa(expenseTotal)}</p><p className="text-xs text-slate-500">Toutes les dépenses chargées, sans déduction de statut</p></article>
      <article className="rounded-2xl border border-slate-200 bg-white p-4"><p className="text-sm text-slate-600">Mouvements de trésorerie</p><p className="mt-2 text-2xl font-extrabold">{cashResult.error ? "—" : movements.length}</p><p className="mt-1 text-sm text-slate-600">{cashResult.error ? "—" : fcfa(movementTotal)}</p><p className="text-xs text-slate-500">Somme brute des mouvements, entrées et sorties non compensées</p></article>
      <article className="rounded-2xl border border-slate-200 bg-white p-4"><p className="text-sm text-slate-600">Écritures comptables</p><p className="mt-2 text-2xl font-extrabold">{entriesResult.error ? "—" : entries.length}</p><p className="mt-1 text-xs text-slate-500">Écritures enregistrées sur la période</p></article>
    </section>
    {truncated && <p className="rounded-xl bg-amber-50 p-3 text-sm text-amber-900">Au moins une source est incomplète ou son nombre total est indisponible. Les indicateurs affichés sont partiels ; resserrez la période et vérifiez l’en-tête de l’export avant de l’utiliser.</p>}
    <section className="rounded-2xl border border-slate-200 bg-white p-4">
      <h2 className="text-lg font-bold">Générer un rapport</h2>
      <p className="mt-1 text-sm text-slate-600">Choisissez une source et un format. Les téléchargements recontrôlent la session, le privilège et la pharmacie côté serveur. L’empreinte SHA-256 est renvoyée dans l’en-tête de réponse et conservée dans le journal d’audit.</p>
      <div className="mt-4 grid gap-3 md:grid-cols-2">
        {[
          {type:"ventes", title:"Journal des ventes", description:"Références, statuts, brut, remises, net et paiement."},
          {type:"depenses", title:"Dépenses", description:"Dates, références, montants et statuts enregistrés."},
          {type:"tresorerie", title:"Trésorerie", description:"Mouvements et références sources, sans libellé libre."},
          {type:"ecritures", title:"Journal comptable", description:"Dates, journaux et références d’écritures comptables."},
          {type:"grand_livre", title:"Grand livre", description:"Détail par écriture et compte, avec débit/crédit exacts."},
          {type:"balance", title:"Balance comptable", description:"Totaux et soldes par compte ; la classe et le statut du référentiel restent visibles."},
        ].map(item => <article key={item.type} className="rounded-xl border border-slate-200 p-4">
          <h3 className="font-semibold">{item.title}</h3><p className="mt-1 text-sm text-slate-600">{item.description}</p>
          <div className="mt-3 flex flex-wrap gap-2"><a href={qs(item.type,"csv")} className="inline-flex min-h-11 items-center rounded-xl border border-slate-300 px-4 text-sm font-semibold">CSV</a><a href={qs(item.type,"xlsx")} className="inline-flex min-h-11 items-center rounded-xl border border-slate-300 px-4 text-sm font-semibold">Excel</a><a href={qs(item.type,"pdf")} className="inline-flex min-h-11 items-center rounded-xl bg-naxa-green-900 px-4 text-sm font-semibold text-white">PDF</a></div>
        </article>)}
      </div>
    </section>
    <section className="rounded-2xl border border-slate-200 bg-white p-4">
      <h2 className="text-lg font-bold">États indisponibles — sources à confirmer</h2>
      <p className="mt-1 text-sm text-slate-600">Ces exports ne sont volontairement pas générés tant que les sources et règles comptables/fiscales ne sont pas validées. Une réponse API 409 bloque aussi toute génération directe.</p>
      <div className="mt-3 grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        {[
          { title: "Bilan", reason: "Classification et règles de présentation du plan comptable à valider." },
          { title: "Compte de résultat", reason: "Mapping des comptes de charges/produits à valider." },
          { title: "État de TVA", reason: "Aucune source de TVA enregistrée confirmée ; aucun taux n’est supposé." },
          { title: "État de paie", reason: "Aucune source de paie confirmée ; aucune donnée salariale n’est inventée." },
        ].map(item => <article key={item.title} className="rounded-xl border border-dashed border-amber-300 bg-amber-50/50 p-4">
          <h3 className="font-semibold">{item.title}</h3><p className="mt-1 text-sm text-slate-600">{item.reason}</p><span className="mt-3 inline-flex rounded-full border border-amber-300 px-3 py-1 text-xs font-semibold text-amber-900">Non généré</span>
        </article>)}
      </div>
    </section>
    <section className="rounded-2xl border border-slate-200 bg-white p-4">
      <h2 className="text-lg font-bold">Rapports mensuels planifiés</h2>
      <p className="mt-1 text-sm text-slate-600">Le job est défini dans la migration additive et doit être installé sur la base cible. Cette liste n’affiche que les rapports comptables marqués par le schéma NAXA.</p>
      {scheduledReportsError ? <p role="alert" className="mt-3 rounded-xl bg-amber-50 p-3 text-sm text-amber-900">Les rapports planifiés ne sont pas accessibles.</p>
        : !scheduledReports?.length ? <p className="mt-3 text-sm text-slate-600">Aucun rapport planifié disponible pour ce périmètre.</p>
        : <div className="mt-3 overflow-x-auto"><table className="w-full min-w-[640px] text-left text-sm"><thead><tr className="border-b bg-slate-50 text-xs uppercase text-slate-500">{["Généré le","Période","Ventes payées FCFA","Dépenses FCFA","Mouvements bruts FCFA"].map(h=><th key={h} className="px-3 py-3">{h}</th>)}</tr></thead><tbody>{scheduledReports.map(report=>{const data=(report.contenu as {compta_naxa?:{ventes_payees_total_net_fcfa?:number;depenses_enregistrees_fcfa?:number;mouvements_tresorerie_bruts_fcfa?:number}})?.compta_naxa;return <tr key={report.id} className="border-b"><td className="px-3 py-3">{new Date(report.created_at).toLocaleDateString("fr-CM")}</td><td className="px-3 py-3">{report.du} — {report.au}</td><td className="px-3 py-3">{fcfa(data?.ventes_payees_total_net_fcfa??0)}</td><td className="px-3 py-3">{fcfa(data?.depenses_enregistrees_fcfa??0)}</td><td className="px-3 py-3">{fcfa(data?.mouvements_tresorerie_bruts_fcfa??0)}</td></tr>})}</tbody></table></div>}
    </section>
    <section className="rounded-2xl border border-slate-200 bg-white p-4">
      <h2 className="text-lg font-bold">Historique récent des exports</h2>
      <p className="mt-1 text-sm text-slate-600">Journal comptable append-only, limité aux 50 dernières générations. Aucun contenu exporté ni donnée patient n’est conservé ici.</p>
      {exportHistoryError ? <p role="alert" className="mt-3 rounded-xl bg-amber-50 p-3 text-sm text-amber-900">Le journal d’export n’est pas accessible dans cet environnement. Aucun historique n’est inventé.</p>
        : !exportHistory?.length ? <p className="mt-3 text-sm text-slate-600">Aucun export journalisé pour le moment.</p>
        : <div className="mt-3 overflow-x-auto"><table className="w-full min-w-[720px] text-left text-sm"><thead><tr className="border-b bg-slate-50 text-xs uppercase text-slate-500">{["Date","Type","Fichier logique","Résultat","Détails techniques"].map(h=><th key={h} className="px-3 py-3">{h}</th>)}</tr></thead><tbody>{exportHistory.map(event=><tr key={event.sequence_no} className="border-b last:border-0"><td className="whitespace-nowrap px-3 py-3">{new Intl.DateTimeFormat("fr-CM",{dateStyle:"medium",timeStyle:"short"}).format(new Date(event.horodatage))}</td><td className="px-3 py-3">{event.objet_type}</td><td className="px-3 py-3">{event.objet_id ?? "—"}</td><td className="px-3 py-3">{event.resultat}</td><td className="px-3 py-3">{event.motif ?? "—"}</td></tr>)}</tbody></table></div>}
    </section>
    <section className="rounded-2xl border border-slate-200 bg-slate-50 p-4 text-sm leading-6 text-slate-700">
      <h2 className="font-bold">Périmètre et limites</h2>
      <p className="mt-1">Les rapports utilisent les dates et montants effectivement enregistrés dans NAXA. Aucune TVA n’est calculée ou supposée. La somme de trésorerie est brute et ne représente pas un solde net. Les exports sont limités à 5 000 lignes par source ; l’en-tête indique si la limite est atteinte.</p>
      <p className="mt-1">Les générations d’exports sont journalisées dans la table comptable append-only existante. L’historique affiché est limité aux 50 événements récents et n’enregistre pas le contenu des fichiers. Mention d’usage : « État préparé par NAXA, à contrôler par votre expert-comptable ».</p>
    </section>
  </main>;
}
