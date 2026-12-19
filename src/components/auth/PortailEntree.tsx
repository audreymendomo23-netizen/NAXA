"use client";

import { Suspense, useEffect, useRef, useState } from "react";
import { ConnexionFormulaire } from "@/components/auth/ConnexionFormulaire";
import Link from "next/link";
import Image from "next/image";
import { NaxaBrandMark } from "@/components/NaxaBrandMark";
import { supabaseBrowser } from "@/lib/supabase/client";
import { Recherche } from "@/components/Recherche";
import { SelectionEcosysteme } from "@/components/SelectionEcosysteme";
import {
  ECOSYSTEME_PAR_ID,
  enregistrerEcosystemeSelectionne,
  lireEcosystemeSelectionne,
  type EcosystemeId,
} from "@/lib/ecosystemes";
import {
  textes,
  type Langue,
} from "@/lib/accueil-textes";

type EtatPosition = "inconnue" | "recherche" | "active" | "indisponible";

const puce =
  "inline-flex min-h-11 min-w-0 max-w-full items-center gap-2 rounded-full border border-naxa-green-100 bg-white px-3 text-sm font-semibold text-naxa-green-900 hover:bg-naxa-green-100 lg:px-5 lg:text-base";

export function PortailEntree({ vue }: { vue: "public" | "connexion" }) {
  const signInOnly = vue === "connexion";
  const [langue, setLangue] = useState<Langue>("fr");
  const [startupReady, setStartupReady] = useState(false);
  const startupStarted = useRef(false);
  const [ageGate, setAgeGate] = useState<"required" | "minor" | null>(null);
  const [selectionEcosystemeVisible, setSelectionEcosystemeVisible] = useState(false);

  function ageStatus(): "adult" | "minor" | "missing" {
    try {
      const raw = window.localStorage.getItem("naxa-home-age-declaration-v1");
      if (!raw) return "missing";
      const declaration = JSON.parse(raw) as { confirmed?: boolean; at?: number };
      if (typeof declaration.at !== "number" || Date.now() - declaration.at < 0 || Date.now() - declaration.at >= 30 * 24 * 60 * 60 * 1000) return "missing";
      return declaration.confirmed === true ? "adult" : "minor";
    } catch { return "missing"; }
  }

  function enregistrerCookieAge(confirmed: boolean) {
    // Le middleware utilise ce cookie pour bloquer aussi les accès directs aux autres pages.
    document.cookie = `naxa-age-status-v2=${confirmed ? "adult" : "minor"}; Max-Age=2592000; Path=/; SameSite=Lax`;
  }

  function destinationApresAge(): string | null {
    try {
      const raw = new URLSearchParams(window.location.search).get("retourAge");
      if (!raw || !raw.startsWith("/") || raw.startsWith("//")) return null;
      const destination = new URL(raw, window.location.origin);
      if (destination.origin !== window.location.origin) return null;
      return destination.pathname + destination.search + destination.hash;
    } catch {
      return null;
    }
  }

  function declarerAge(confirmed: boolean) {
    try { window.localStorage.setItem("naxa-home-age-declaration-v1", JSON.stringify({ confirmed, at: Date.now() })); } catch { /* La déclaration reste valable pour cette visite. */ }
    enregistrerCookieAge(confirmed);
    if (confirmed) {
      const destination = destinationApresAge();
      if (destination) {
        window.location.replace(destination);
        return;
      }
    }
    setAgeGate(confirmed ? null : "minor");
    if (confirmed) void initialiserAccueil(true).finally(() => setStartupReady(true));
  }

  const langueInitialisee = useRef(false);
  const [position, setPosition] = useState<EtatPosition>("inconnue");
  const t = textes[langue];

  useEffect(() => {
    try {
      const sauvegardee = window.localStorage.getItem("naxa-langue");
      if (sauvegardee === "fr" || sauvegardee === "en") {
        setLangue(sauvegardee);
      } else if (window.navigator.language?.toLowerCase().startsWith("en")) {
        setLangue("en");
      }
    } catch {
      // La page reste utilisable si le stockage local est indisponible.
    } finally {
      langueInitialisee.current = true;
    }
  }, []);

  useEffect(() => {
    if (!langueInitialisee.current) return;
    try {
      window.localStorage.setItem("naxa-langue", langue);
    } catch {
      // La langue reste active pendant la session.
    }
    document.documentElement.lang = langue;
  }, [langue]);

  async function choisirEcosysteme(id: EcosystemeId) {
    enregistrerEcosystemeSelectionne(id);
    setSelectionEcosystemeVisible(false);
    if (id !== "pharmacie") {
      window.location.assign(ECOSYSTEME_PAR_ID[id].href);
      return;
    }
    try {
      const { data: { session } } = await supabaseBrowser().auth.getSession();
      if (session) {
        const { data: profile } = await supabaseBrowser()
          .from("profiles")
          .select("role")
          .eq("id", session.user.id)
          .maybeSingle();
        if (profile?.role === "client") {
          window.location.assign("/client");
          return;
        }
      }
    } catch {
      // En cas de session illisible, garder l'accès public Pharmacie.
    }
  }

  async function initialiserAccueil(confirmed = false) {
    const age = confirmed ? "adult" : ageStatus();
    if (age === "missing") {
      setAgeGate("required");
      return;
    }
    if (age === "minor") {
      enregistrerCookieAge(false);
      setAgeGate("minor");
      return;
    }
    enregistrerCookieAge(true);

    const destination = destinationApresAge();
    if (destination) {
      window.location.replace(destination);
      return;
    }

    // /connexion is an explicit authentication entry; keep its return/role/OAuth query intact.
    if (signInOnly) {
      setStartupReady(true);
      return;
    }

    if (new URLSearchParams(window.location.search).get("choisirEcosysteme") === "1") {
      setSelectionEcosystemeVisible(true);
      return;
    }

    // Pharmacie is the default public ERP entry; legacy explicit universe links remain guarded.
    const selected = lireEcosystemeSelectionne() ?? "pharmacie";

    if (selected !== "pharmacie") {
      try {
        const response = await fetch("/api/universes/status", { cache: "no-store" });
        if (!response.ok) throw new Error("universe_status");
        const result = await response.json() as { universes?: Partial<Record<EcosystemeId, boolean>> };
        if (result.universes?.[selected] === true) {
          window.location.replace(ECOSYSTEME_PAR_ID[selected].href);
          return;
        }
      } catch {
        // Le sélecteur reste le point de repli si l'état Admin est indisponible.
      }
      setSelectionEcosystemeVisible(true);
      return;
    }

    // La pharmacie publique est immédiatement accessible après le contrôle local.
    setStartupReady(true);
    try {
      const sb = supabaseBrowser();
      const { data: { session } } = await sb.auth.getSession();
      if (session?.user) {
        const { data: profile } = await sb
          .from("profiles")
          .select("role")
          .eq("id", session.user.id)
          .maybeSingle();
        if (profile?.role === "client") {
          window.location.replace("/client");
        }
      }
    } catch {
      // L'accueil public Pharmacie reste accessible en cas de lecture de session indisponible.
    }
  }

  useEffect(() => {
    if (startupStarted.current) return;
    startupStarted.current = true;
    // Aucun splash ni délai artificiel : le contrôle d'âge et le routage restent obligatoires.
    void initialiserAccueil().finally(() => setStartupReady(true));
  }, []);

  function localiser() {
    if (!navigator.geolocation) {
      setPosition("indisponible");
      return;
    }
    setPosition("recherche");
    navigator.geolocation.getCurrentPosition(
      () => setPosition("active"),
      () => setPosition("indisponible"),
      { maximumAge: 300000, timeout: 8000 }
    );
  }

  const messagePosition =
    position === "active"
      ? t.positionDetectee
      : position === "indisponible"
        ? t.localisationIndisponible
        : position === "recherche"
          ? t.localisationEnCours
          : null;

  const en = langue === "en";
  return (
    <div className="min-h-screen w-full min-w-0 bg-[#F2F8F3] text-[#10271B]">
    {startupReady && !ageGate && !selectionEcosystemeVisible && (
      <main data-naxa-public-home={signInOnly ? undefined : true} data-naxa-login-page={signInOnly || undefined}
        className="mx-auto flex min-h-screen w-full min-w-0 max-w-[1360px] flex-col gap-5 px-4 sm:px-8 lg:gap-10 lg:px-12">
        <header className="flex min-h-[4.5rem] items-center justify-between gap-3 border-b border-[#159447]/20 py-2">
          <Link href="/" aria-label={en ? "NAXA home" : "Accueil NAXA"} className="inline-flex min-h-11 items-center gap-2 rounded-sm text-[#096D35] focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-4">
            <NaxaBrandMark taille={34} animate={false} />
          </Link>
          <nav className="flex flex-wrap items-center justify-end gap-2" aria-label={en ? "Navigation and language" : "Navigation et langue"}>
            <button aria-label="Français" aria-pressed={!en} className="min-h-11 min-w-11 rounded-full border border-[#159447]/30 bg-white text-sm font-bold aria-pressed:bg-[#E2F5E9]" onClick={() => setLangue("fr")} type="button">FR</button>
            <button aria-label="English" aria-pressed={en} className="min-h-11 min-w-11 rounded-full border border-[#159447]/30 bg-white text-sm font-bold aria-pressed:bg-[#E2F5E9]" onClick={() => setLangue("en")} type="button">EN</button>
            <Link href={signInOnly ? "/" : "/connexion"} data-naxa-sign-in-link={signInOnly ? undefined : true}
              className="inline-flex min-h-11 items-center rounded-full bg-[#096D35] px-3 text-center text-sm font-bold text-white focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 sm:px-5">
              {signInOnly ? (en ? "Home" : "Accueil") : (en ? "Sign in" : "Se connecter")}
            </Link>
          </nav>
        </header>
        <div data-naxa-centered-workspace className={`grid min-w-0 flex-1 gap-6 lg:items-center ${signInOnly ? "lg:grid-cols-[.84fr_1fr]" : "lg:grid-cols-[1fr_1.12fr]"}`}>
          <section aria-labelledby="entree-titre" className={`flex min-w-0 flex-col justify-center ${signInOnly ? "lg:min-h-[28rem] lg:rounded-[2rem] lg:bg-[#096D35] lg:px-12 lg:py-12 lg:text-white" : "lg:px-4"}`}>
            <p className={`mb-3 text-xs font-black uppercase tracking-[.2em] ${signInOnly ? "text-[#096D35] lg:text-[#FFDF00]" : "text-[#096D35]"}`}>{en ? "NAXA+ · Pharmacy" : "NAXA+ · Pharmacie"}</p>
            <h1 id="entree-titre" className="max-w-[13ch] text-4xl font-black leading-[1.04] tracking-[-.04em] sm:text-5xl lg:text-6xl">{signInOnly ? (en ? "Your NAXA+ account" : "Votre espace NAXA+") : (en ? "Find a pharmacy near you." : "Trouvez une pharmacie près de vous.")}</h1>
            <span aria-hidden="true" className="mt-5 h-1 w-12 rounded-full bg-[#FFDF00]" />
            <p className="mt-4 max-w-[38ch] text-base font-medium leading-relaxed lg:text-lg">
              {signInOnly ? (en ? "Sign in to find your records and activity." : "Connectez-vous pour retrouver vos dossiers et vos démarches.") :
                (en ? "Search for a medicine or find an on-duty pharmacy." : "Recherchez un médicament ou retrouvez une pharmacie de garde.")}
            </p>
          </section>
          {signInOnly ? (
            <section id="connexion-naxa" aria-label={en ? "Sign in" : "Connexion"} data-naxa-public-quick data-naxa-public-login
              className="w-full min-w-0 rounded-[1.5rem] bg-white p-4 shadow-sm ring-1 ring-[#159447]/15 sm:p-8 lg:mx-auto lg:max-w-lg">
              <Suspense fallback={<p role="status">{en ? "Loading sign-in…" : "Chargement de la connexion…"}</p>}><ConnexionFormulaire langue={langue} /></Suspense>
              <Link href="/" className="mt-5 inline-flex min-h-11 items-center text-sm font-bold text-[#096D35] underline underline-offset-4">{en ? "Continue as a visitor" : "Continuer en visiteur"}</Link>
            </section>
          ) : (
            <section id="recherche-pharmacie" tabIndex={-1} aria-label={en ? "Public search" : "Recherche publique"} data-naxa-public-search
              className="min-w-0 rounded-[1.5rem] bg-white p-4 shadow-sm ring-1 ring-[#159447]/15 sm:p-8 lg:p-10">
              <h2 className="mb-5 text-2xl font-black tracking-tight text-[#096D35]">{en ? "What are you looking for?" : "Que recherchez-vous ?"}</h2>
              <Recherche langue={langue} flat />
              <div className="mt-5 flex flex-wrap gap-2">
                <button type="button" onClick={localiser} disabled={position === "recherche"} className={puce}>{t.presDeMoi}</button>
                <Link href="/gardes" className={puce}>{t.gardes}</Link>
              </div>
              <p className="mt-2 min-h-4 text-sm text-[#43574A]" aria-live="polite">{messagePosition}</p>
            </section>
          )}
        </div>
        <nav aria-label={en ? "Choose a sign-in space" : "Choisir un espace de connexion"} className="flex flex-wrap gap-3">
          <Link href="/connexion?espace=client" className={puce}>{t.espaceClient}</Link>
          <Link href="/connexion?espace=pharmacie" className={puce}>{t.espacePharmacie}</Link>
        </nav>
        <footer data-naxa-family-footer className="flex min-w-0 flex-wrap items-center justify-between gap-2 border-t border-[#159447]/20 py-4 text-xs text-[#43574A]">
          <NaxaBrandMark taille={34} animate={false} /><span>© 2026 NAXA</span><Image src="/naxa-sticker-logo.png" alt="NAXA" width={118} height={30} className="h-auto w-[118px]" />
          {!signInOnly && <p className="min-w-0 max-w-prose">{t.avertissement}</p>}
        </footer>
      </main>
    )}
    {selectionEcosystemeVisible && !ageGate && (
      <SelectionEcosysteme onSelect={choisirEcosysteme} />
    )}
    {ageGate && <div className="fixed inset-0 z-[2147483645] flex overflow-y-auto bg-white/80 p-4" role="dialog" aria-modal="true" aria-labelledby="naxa-age-gate-title">
      <section className="m-auto w-full max-w-md p-4 sm:p-8">
        <div className="mb-5 flex h-12 w-12 items-center justify-center text-[#064B2A]" aria-hidden="true">
          <svg viewBox="0 0 24 24" className="h-7 w-7" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M12 3 20 6v5c0 5-3.4 8.5-8 10-4.6-1.5-8-5-8-10V6l8-3Z"/><path d="m8.5 12 2.3 2.3 4.8-5"/></svg>
        </div>
        <p className="text-xs font-extrabold uppercase tracking-[0.18em] text-[#0A6B3A]">NAXA · Santé & proximité</p>
        <h2 id="naxa-age-gate-title" className="mt-2 text-2xl font-extrabold leading-tight text-[#064B2A]">{ageGate === "minor" ? "Accès non autorisé" : "Avant d’accéder à NAXA"}</h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">{ageGate === "minor" ? "Vous avez déclaré avoir moins de 18 ans. L’accès à NAXA est bloqué. Cette décision est mémorisée sur cet appareil pendant 30 jours." : "NAXA est destiné aux personnes âgées de 18 ans ou plus. Confirmez votre âge pour choisir un espace et accéder aux services de la plateforme."}</p>
        {ageGate === "required" && <div className="mt-6 grid gap-3">
          <button type="button" className="btn btn-canari w-full" onClick={() => declarerAge(true)}>J’ai 18 ans ou plus</button>
          <button type="button" className="btn btn-clair w-full" onClick={() => declarerAge(false)}>J’ai moins de 18 ans</button>
        </div>}
        {ageGate === "minor" && <p className="mt-5 border-l-2 border-amber-600 pl-3 text-sm font-semibold text-amber-900">La recherche publique et les actions de la plateforme ne sont pas accessibles après cette déclaration.</p>}
        <p className="mt-5 text-xs leading-5 text-slate-500">Cette déclaration est une indication fournie par l’utilisateur et ne constitue pas, à elle seule, une vérification d’identité ou d’âge.</p>
      </section>
    </div>}
    </div>
  );
}
