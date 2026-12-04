"use client";

import { Fragment, useEffect, useRef, useState, type ReactNode } from "react";
import Link from "next/link";
import { EnTeteAccueil } from "@/components/EnTeteAccueil";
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
  recherchesFrequentes,
  textes,
  type Langue,
} from "@/lib/accueil-textes";

type EtatPosition = "inconnue" | "recherche" | "active" | "indisponible";

const puce =
  "inline-flex min-h-11 min-w-0 max-w-full items-center gap-2 rounded-full border border-naxa-green-100 bg-white px-3 text-sm font-semibold text-naxa-green-900 hover:bg-naxa-green-100 lg:px-5 lg:text-base";

const lienPied =
  "inline-flex min-h-11 items-center underline underline-offset-2 hover:text-naxa-canari-dark";

function Svg({ children }: { children: ReactNode }) {
  return (
    <svg
      viewBox="0 0 24 24"
      className="h-7 w-7 shrink-0"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {children}
    </svg>
  );
}

function IconeRecherche() {
  return (
    <Svg>
      <circle cx="11" cy="11" r="6.5" />
      <path d="M16 16l4.5 4.5" />
    </Svg>
  );
}

function IconeTrouve() {
  return (
    <Svg>
      <circle cx="12" cy="12" r="9" />
      <path d="M8 12.5l3 3 5-6" />
    </Svg>
  );
}

function IconeCompare() {
  return (
    <Svg>
      <path d="M4 8h15M15 4l4 4-4 4" />
      <path d="M20 16H5M9 12l-4 4 4 4" />
    </Svg>
  );
}

function IconeReserve() {
  return (
    <Svg>
      <rect x="4" y="5" width="16" height="15" rx="2.5" />
      <path d="M4 10h16M8 3v4M16 3v4" />
    </Svg>
  );
}

const iconesEtapes = [IconeRecherche, IconeTrouve, IconeCompare, IconeReserve];

export default function Accueil() {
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
    if (confirmed) setSelectionEcosystemeVisible(true);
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

  async function initialiserAccueil() {
    const age = ageStatus();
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

    if (new URLSearchParams(window.location.search).get("choisirEcosysteme") === "1") {
      setSelectionEcosystemeVisible(true);
      return;
    }

    const selected = lireEcosystemeSelectionne();
    if (!selected) {
      setSelectionEcosystemeVisible(true);
      return;
    }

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
    <>
    {startupReady && !ageGate && !selectionEcosystemeVisible && <main data-naxa-public-home className="flex min-h-screen min-h-[100dvh] w-full min-w-0 flex-col">
      <EnTeteAccueil langue={langue} setLangue={setLangue} publicWide />

      <div className="grid w-full min-w-0 flex-1 grid-cols-1 content-start items-start gap-4 px-4 pb-6 pt-4 sm:gap-6 sm:px-8 sm:pb-8 lg:grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)] lg:content-center lg:gap-10 lg:px-12 lg:py-12 xl:px-16">

      <div data-naxa-public-search className="relative z-10 w-full min-w-0">
        <section aria-label="Recherche publique" className="rounded-3xl border border-[#DDF3E6] bg-white p-4 shadow-[0_14px_40px_rgba(6,75,42,0.09)] sm:p-6 lg:p-8">
          <div className="mb-3 flex items-start gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-[#E5F5EB] text-[#064B2A]" aria-hidden="true"><svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8"><circle cx="10.8" cy="10.8" r="6.5"/><path d="m16 16 4.5 4.5"/></svg></span>
            <div><h2 className="font-extrabold text-[#064B2A] sm:text-xl lg:text-2xl">Que recherchez-vous ?</h2><p className="mt-0.5 text-xs leading-5 text-slate-500 sm:text-sm lg:text-base">Médicaments, pharmacies et pharmacies de garde.</p></div>
          </div>
          <Recherche langue={langue} />
        </section>
      </div>

      <div data-naxa-public-quick className="flex w-full min-w-0 flex-col gap-3 sm:gap-5 lg:gap-6 lg:py-2">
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

        <section>
          <h2 className="mb-2 text-xs font-bold uppercase tracking-wide text-naxa-green-900 sm:text-sm lg:text-base">
            {t.recherchesFrequentes}
          </h2>
          <div className="flex flex-wrap gap-2">
            {recherchesFrequentes.map((item) => (
              <Link
                key={item.fr}
                href={`/resultats?q=${encodeURIComponent(item.fr)}`}
                className={puce}
              >
                {item[langue]}
              </Link>
            ))}
          </div>
        </section>

        <ol className="mt-3 flex flex-wrap items-start justify-between gap-1 sm:gap-3">
          {t.etapes.map((etape, i) => {
            const Icone = iconesEtapes[i];
            return (
              <Fragment key={etape}>
                <li className="flex min-w-0 flex-1 flex-col items-center gap-1 text-center text-naxa-green-900">
                  <Icone />
                  <span className="text-xs font-semibold sm:text-sm">{etape}</span>
                </li>
                {i < t.etapes.length - 1 && (
                  <li aria-hidden="true" className="shrink-0 pt-1.5 text-naxa-green-700">
                    <svg viewBox="0 0 24 24" className="h-4 w-4" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M9 6l6 6-6 6" />
                    </svg>
                  </li>
                )}
              </Fragment>
            );
          })}
        </ol>
      </div>

      </div>
      <footer className="mt-auto w-full shrink-0 bg-naxa-green-900 px-4 pb-[calc(0.75rem+env(safe-area-inset-bottom,0px))] pt-4 text-naxa-canari sm:px-8 lg:px-12 lg:pt-6 xl:px-16">
        <div className="flex w-full min-w-0 flex-col gap-2 text-xs lg:text-sm">
          <p>{t.avertissement}</p>
          <div className="flex flex-wrap items-center gap-x-4">
            <a className={lienPied} href="tel:117">Police 117</a>
            <a className={lienPied} href="tel:118">Pompiers 118</a>
            <a className={lienPied} href="tel:119">SAMU 119</a>
            <a
              className={lienPied}
              href={
                "https://wa.me/237681972237?text=" +
                encodeURIComponent("Hello team NAXA\nJe souhaite échanger avec vous.")
              }
              target="_blank"
              rel="noreferrer"
            >
              {t.pharmacienCta}
            </a>
          </div>
          <p className="pt-1 text-center font-semibold text-white">{t.builtWith} <span className="text-red-500">❤️</span> by Team <span className="text-naxa-canari">M</span></p>
        </div>
      </footer>
    </main>}
    {selectionEcosystemeVisible && !ageGate && (
      <SelectionEcosysteme onSelect={choisirEcosysteme} />
    )}
    {ageGate && <div className="fixed inset-0 z-[2147483645] flex overflow-y-auto bg-[#064B2A] p-4" role="dialog" aria-modal="true" aria-labelledby="naxa-age-gate-title">
      <section className="m-auto w-full max-w-md rounded-3xl border border-white/15 bg-white p-6 shadow-2xl sm:p-8">
        <div className="mb-5 flex h-12 w-12 items-center justify-center rounded-2xl bg-[#F2FAF5] text-[#064B2A]" aria-hidden="true">
          <svg viewBox="0 0 24 24" className="h-7 w-7" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M12 3 20 6v5c0 5-3.4 8.5-8 10-4.6-1.5-8-5-8-10V6l8-3Z"/><path d="m8.5 12 2.3 2.3 4.8-5"/></svg>
        </div>
        <p className="text-xs font-extrabold uppercase tracking-[0.18em] text-[#0A6B3A]">NAXA · Santé & proximité</p>
        <h2 id="naxa-age-gate-title" className="mt-2 text-2xl font-extrabold leading-tight text-[#064B2A]">{ageGate === "minor" ? "Accès non autorisé" : "Avant d’accéder à NAXA"}</h2>
        <p className="mt-3 text-sm leading-6 text-slate-600">{ageGate === "minor" ? "Vous avez déclaré avoir moins de 18 ans. L’accès à NAXA est bloqué. Cette décision est mémorisée sur cet appareil pendant 30 jours." : "NAXA est destiné aux personnes âgées de 18 ans ou plus. Confirmez votre âge pour choisir un espace et accéder aux services de la plateforme."}</p>
        {ageGate === "required" && <div className="mt-6 grid gap-3">
          <button type="button" className="btn btn-canari w-full" onClick={() => declarerAge(true)}>J’ai 18 ans ou plus</button>
          <button type="button" className="btn btn-clair w-full" onClick={() => declarerAge(false)}>J’ai moins de 18 ans</button>
        </div>}
        {ageGate === "minor" && <p className="mt-5 rounded-xl bg-amber-50 p-3 text-sm font-semibold text-amber-900">La recherche publique et les actions de la plateforme ne sont pas accessibles après cette déclaration.</p>}
        <p className="mt-5 text-xs leading-5 text-slate-500">Cette déclaration est une indication fournie par l’utilisateur et ne constitue pas, à elle seule, une vérification d’identité ou d’âge.</p>
      </section>
    </div>}
    </>
  );
}
