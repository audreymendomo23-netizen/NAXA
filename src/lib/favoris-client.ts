"use client";

import { supabaseBrowser } from "@/lib/supabase/client";

export type FavoriNAXA = {
  id: string;
  nom: string;
  dosage: string;
  photo_url: string | null;
  prix: number;
  pharmacie: string;
  demo: boolean;
  savedAt: number;
};

// The old unscoped v1 key is intentionally never imported: it may contain
// another account's medicines. Guest items stay on this browser in v2.
const GUEST = "naxa-favoris-v2:invité";
const EVENEMENT = "naxa:favoris-change";
let scope: string | undefined;
let visible: FavoriNAXA[] = [];
let generation = 0;
let subscribed = false;
let queue: Promise<unknown> = Promise.resolve();
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function read(key: string): FavoriNAXA[] {
  try {
    const list: unknown = JSON.parse(window.localStorage.getItem(key) ?? "[]");
    return Array.isArray(list) ? list.filter(x => x && typeof x.id === "string" &&
      typeof x.nom === "string" && typeof x.dosage === "string" && typeof x.prix === "number" &&
      typeof x.pharmacie === "string" && typeof x.demo === "boolean" &&
      typeof x.savedAt === "number" && (x.photo_url === null || typeof x.photo_url === "string")) : [];
  } catch { return []; }
}

function setVisible(items: FavoriNAXA[], persist = true): FavoriNAXA[] {
  visible = items;
  if (scope && persist) {
    try { window.localStorage.setItem(scope, JSON.stringify(items)); } catch {}
  }
  window.dispatchEvent(new CustomEvent(EVENEMENT));
  return items;
}

function sessionChanged() {
  generation++;
  scope = undefined;
  setVisible([], false);
  void synchroniserFavorisCompte().catch(() => {});
}

export function lireFavoris(): FavoriNAXA[] { return typeof window === "undefined" ? [] : visible; }

function serial<T>(fn: () => Promise<T>): Promise<T> {
  const result = queue.then(fn);
  queue = result.catch(() => {});
  return result;
}

async function identity() {
  const sb = supabaseBrowser();
  if (!subscribed) {
    subscribed = true;
    sb.auth.onAuthStateChange((event, session) => {
      const next = session ? "naxa-favoris-v2:" + session.user.id : GUEST;
      if ((event === "SIGNED_IN" || event === "SIGNED_OUT") && next !== scope) {
        sessionChanged();
      }
    });
  }
  const ticket = generation;
  const {data: {user}, error} = await sb.auth.getUser();
  if (ticket !== generation) throw new Error("La session a changé.");
  if (error && error.name !== "AuthSessionMissingError") throw error;
  const key = user ? "naxa-favoris-v2:" + user.id : GUEST;
  if (scope !== key) {
    scope = key;
    setVisible(read(key), false);
  }
  return { sb, user, ticket };
}

async function loadAccount(sb: ReturnType<typeof supabaseBrowser>, id: string, ticket: number) {
  const {data, error} = await sb.from("favoris_client")
    .select("produit_ref,nom,dosage,photo_url,prix,pharmacie,demo,saved_at")
    .eq("user_id", id).order("saved_at", {ascending:false}).limit(100);
  if (ticket !== generation) throw new Error("La session a changé.");
  if (error) throw error;
  return setVisible((data ?? []).map(row => ({
    id: row.produit_ref, nom: row.nom, dosage: row.dosage ?? "", photo_url: row.photo_url ?? null,
    prix: Number(row.prix ?? 0), pharmacie: row.pharmacie ?? "", demo: Boolean(row.demo),
    savedAt: row.saved_at ? new Date(row.saved_at).getTime() : 0
  })));
}

export function synchroniserFavorisCompte(): Promise<FavoriNAXA[]> {
  if (typeof window === "undefined") return Promise.resolve([]);
  return serial(async () => {
    const {sb, user, ticket} = await identity();
    return user ? loadAccount(sb, user.id, ticket) : setVisible(lireFavoris(), false);
  });
}

type FavoriteInput = Omit<FavoriNAXA, "savedAt">;
function alter(id: string, item?: FavoriteInput, desired?: boolean): Promise<FavoriNAXA[]> {
  const previousGeneration = generation;
  return serial(async () => {
    if (previousGeneration !== generation) throw new Error("La session a changé.");
    const {sb, user, ticket} = await identity();
    const current = user ? await loadAccount(sb, user.id, ticket) : lireFavoris();
    const exists = current.some(f => f.id === id);
    const add = !!item && (desired ?? !exists);
    if (add === exists) return current;
    const savedAt = Date.now();
    if (user) {
      if (item?.demo) throw new Error("Ce produit de démonstration ne peut pas être synchronisé.");
      const sent = add
        && item ? await sb.from("favoris_client").upsert({
            user_id: user.id, produit_ref: id, produit_id: uuid.test(id) ? id : null,
            nom: item.nom.slice(0,200), dosage: item.dosage.slice(0,100), photo_url: item.photo_url,
            prix: Math.max(0,Math.trunc(item.prix)), pharmacie: item.pharmacie.slice(0,200),
            demo: false, saved_at: new Date(savedAt).toISOString(), updated_at: new Date(savedAt).toISOString()
          }, { onConflict: "user_id,produit_ref" })
        : await sb.from("favoris_client").delete().eq("user_id", user.id).eq("produit_ref", id);
      if (ticket !== generation) throw new Error("La session a changé.");
      if (sent.error) throw sent.error;
    }
    const next = setVisible(add && item ? [{...item, savedAt}, ...current].slice(0,100) : current.filter(f => f.id !== id));
    if (add && item) window.dispatchEvent(new CustomEvent("naxa:favori-ajoute", { detail: { ids:[id], noms:[item.nom] } }));
    return next;
  });
}

export function basculerFavori(item: FavoriteInput, desired?: boolean): Promise<FavoriNAXA[]> { return alter(item.id,item,desired); }
export function retirerFavori(id: string): Promise<FavoriNAXA[]> { return alter(id); }

export function ecouterFavoris(onChange: () => void): () => void {
  const refresh = () => { void synchroniserFavorisCompte().catch(() => {}); };
  const storage = (event: StorageEvent) => {
    if (scope === GUEST && event.key === GUEST) setVisible(read(GUEST), false);
  };
  window.addEventListener(EVENEMENT, onChange);
  window.addEventListener("storage", storage);
  window.addEventListener("focus", refresh);
  refresh();
  return () => {
    window.removeEventListener(EVENEMENT, onChange);
    window.removeEventListener("storage", storage);
    window.removeEventListener("focus", refresh);
  };
}
