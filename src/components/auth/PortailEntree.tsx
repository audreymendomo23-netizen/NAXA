"use client";

import { MagneticButton } from "@/components/motion/MagneticButton";
import { Suspense, useEffect, useRef, useState } from "react";
import { ConnexionFormulaire } from "@/components/auth/ConnexionFormulaire";
import Link from "next/link";
import { EnTeteAccueil } from "@/components/EnTeteAccueil";
import { HexaMotionBackground } from "@/components/HexaMotionBackground";
import { NaxaBrandMark } from "@/components/NaxaBrandMark";
import Image from "next/image";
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

  return (
    <div className="relative isolate min-h-screen min-h-[100dvh] w-full min-w-0">
    <HexaMotionBackground active={startupReady && !ageGate} langue={langue} inlineControl={startupReady && !ageGate && !selectionEcosystemeVisible} />
    {startupReady && !ageGate && !selectionEcosystemeVisible && <main data-naxa-public-home={signInOnly ? undefined : true} data-naxa-login-page={signInOnly || undefined} className="flex min-h-screen min-h-[100dvh] w-full min-w-0 flex-col naxa-family-portal">
      <EnTeteAccueil langue={langue} setLangue={setLangue} publicWide compact={signInOnly} connexion={signInOnly} />
      {!signInOnly && <nav aria-label={langue === "en" ? "Skip to a section" : "Accès direct"} className="mx-auto flex w-full max-w-[1040px] flex-wrap gap-x-5 px-4 sm:px-8 lg:sr-only lg:focus-within:not-sr-only">
        <a href="#recherche-pharmacie" className="inline-flex min-h-11 items-center text-sm font-semibold text-[#064B2A] underline underline-offset-4">
          {langue === "en" ? "Search medicines" : "Rechercher un médicament"}
        </a>
      </nav>}

      <div data-naxa-centered-workspace className="mx-auto grid w-full max-w-[1040px] min-w-0 flex-1 grid-cols-1 items-start gap-5 px-4 py-5 sm:gap-7 sm:px-8 md:content-center lg:gap-10 lg:px-10 lg:py-8">

      {!signInOnly && <div data-naxa-public-search className="relative z-10 w-full min-w-0" id="recherche-pharmacie" tabIndex={-1}>
        <section aria-label={langue === "en" ? "Public search" : "Recherche publique"} className="min-w-0 py-4 sm:py-6 lg:py-8">
          <div className="mb-3 flex items-start gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center text-[#064B2A]" aria-hidden="true"><svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8"><circle cx="10.8" cy="10.8" r="6.5"/><path d="m16 16 4.5 4.5"/></svg></span>
            <div><h2 className="naxa-family-heading text-[#064B2A]">{langue === "en" ? "What are you looking for?" : "Que recherchez-vous ?"}</h2><p className="mt-1 text-sm font-semibold leading-relaxed text-slate-700">{langue === "en" ? "Medicines, pharmacies and on-duty pharmacies." : "Médicaments, pharmacies et pharmacies de garde."}</p></div>
          </div>
          <Recherche langue={langue} flat />
        </section>
        <div className="flex w-full min-w-0 flex-col gap-2 pb-4">
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={localiser}
            disabled={position === "recherche"}
            className={puce}
          >
            <svg viewBox="0 0 24 24" className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
              <path d="M12 21s-6.5-5.6-6.5-11a6.5 6.5 0 0 1 13 0c0 5.4-6.5 11-6.5 11Z" />
              <circle cx="12" cy="10" r="2.3" />
            </svg>
            {t.presDeMoi}
          </button>
          <Link href="/gardes" className={puce}>
            <svg viewBox="0 0 24 24" className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
              <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" />
            </svg>
            {t.gardes}
          </Link>
        </div>

        <p className="min-h-4 text-xs text-slate-600" aria-live="polite">
          {messagePosition}
        </p>

        </div>
      </div>}

      {signInOnly ? <div data-naxa-public-quick data-naxa-public-login className="relative z-10 w-full min-w-0 py-4 sm:py-6 lg:py-8">
        <section aria-label={langue === "en" ? "Sign in" : "Connexion"} className="mx-auto w-full min-w-0 max-w-lg" id="connexion-naxa" tabIndex={-1}>
          <Suspense fallback={<p role="status">{langue === "en" ? "Loading sign-in…" : "Chargement de la connexion…"}</p>}>
            <ConnexionFormulaire langue={langue} />
          </Suspense>
        </section>
      </div> : <div className="mx-auto w-full max-w-lg pb-5">
        <MagneticButton href="/connexion" data-naxa-sign-in-link className="btn btn-vert inline-flex min-h-11 items-center justify-center">{langue === "en" ? "Sign in" : "Se connecter"}</MagneticButton>
      </div>}

      </div>
      <div className="naxa-family-bottom-note mx-auto flex w-full max-w-[1040px] flex-wrap items-center justify-center gap-x-4 gap-y-2 px-4 pb-2 sm:px-8">
        {!signInOnly && <p className="min-w-0 flex-1 basis-[260px] text-center text-xs font-semibold leading-relaxed text-[#064B2A]">{t.avertissement}</p>}
        <div id="naxa-motion-control" className="flex justify-center" />
      </div>
      <footer className="mt-auto w-full naxa-family-footer" data-naxa-family-footer>
        <div className="naxa-family-footer-product"><NaxaBrandMark taille={34} animate={false} /></div>
        <span>Copyright © 2026 NAXA, All rights reserved</span>
        <Image className="naxa-family-footer-corporate" src="/naxa-sticker-logo.png" alt="NAXA" width={474} height={120} />
      </footer>
    </main>}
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
