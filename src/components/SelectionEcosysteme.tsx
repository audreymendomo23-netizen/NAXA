"use client";

import { useEffect, useState } from "react";
import {
  ECOSYSTEMES,
  type EcosystemeId,
} from "@/lib/ecosystemes";

type Props = {
  onSelect: (id: EcosystemeId) => void;
};

type Availability = Partial<Record<EcosystemeId, boolean>>;

export function SelectionEcosysteme({ onSelect }: Props) {
  const [availability, setAvailability] = useState<Availability>({ pharmacie: true });
  const [loading, setLoading] = useState(true);
  const [availabilityError, setAvailabilityError] = useState(false);
  const [lockedNotice, setLockedNotice] = useState("");

  useEffect(() => {
    const lockedSlug = new URLSearchParams(window.location.search).get("universVerrouille");
    if (lockedSlug) {
      const ecosystemeId = lockedSlug === "suivi" ? "dispositifs" : lockedSlug;
      const lockedItem = ECOSYSTEMES.find((item) => item.id === ecosystemeId);
      if (lockedItem) setLockedNotice(`L’espace ${lockedItem.label} est actuellement verrouillé par l’administration NAXA.`);
    }
  }, []);

  useEffect(() => {
    let active = true;
    void fetch("/api/universes/status", { cache: "no-store" })
      .then(async (response) => {
        if (!response.ok) throw new Error("status_unavailable");
        return response.json() as Promise<{ universes?: Availability }>;
      })
      .then((result) => {
        if (!active) return;
        setAvailability({ pharmacie: true, ...(result.universes ?? {}) });
        setAvailabilityError(false);
      })
      .catch(() => {
        if (!active) return;
        // En cas d'indisponibilité du contrôle central, ne pas ouvrir par défaut
        // les univers dont l'Admin peut avoir suspendu l'accès.
        setAvailability({ pharmacie: true });
        setAvailabilityError(true);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => { active = false; };
  }, []);

  return (
    <main data-naxa-public-selector className="flex min-h-screen min-h-[100dvh] w-full min-w-0 flex-col justify-center px-4 pb-20 pt-[max(24px,env(safe-area-inset-top,0px))] text-slate-900 sm:px-8 lg:px-12 lg:pt-10 lg:pb-20 xl:px-16">
      <div className="mx-auto flex w-full min-w-0 flex-1 flex-col justify-center">
        <div className="mb-7 text-center lg:mb-10">
          <p className="text-xs font-extrabold uppercase tracking-[0.2em] text-[#0A6B3A]">NAXA · Un seul compte, plusieurs espaces</p>
          <h1 className="mt-2 text-3xl font-black tracking-tight text-[#123D2C] sm:text-4xl lg:text-5xl">Choisissez votre écosystème</h1>
          <p className="mx-auto mt-3 max-w-xl text-sm leading-6 text-slate-600">
            Quatre écosystèmes autonomes et deux espaces connectés. Les six choix restent visibles ; le cadenas indique qu’un accès n’est pas activé.
          </p>
        </div>

        {lockedNotice && (
          <p role="alert" className="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
            {lockedNotice}
          </p>
        )}
        {availabilityError && (
          <p role="status" className="mb-4 rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm text-amber-950">
            Les six choix restent affichés. Seul l’espace Pharmacie reste accessible tant que le contrôle central ne répond pas.
          </p>
        )}

        <div data-naxa-universe-grid className="grid w-full min-w-0 grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 lg:gap-6">
          {ECOSYSTEMES.map((item) => {
            const enabled = availability?.[item.id] === true;
            const waiting = loading && item.id !== "pharmacie";
            const locked = !enabled && !waiting;
            return (
              <button
                key={item.id}
                data-universe-id={item.id}
                type="button"
                disabled={waiting || locked}
                onClick={() => onSelect(item.id)}
                className="group relative flex min-h-[112px] min-w-0 items-start gap-3 border-b border-[#064B2A]/30 px-2 py-4 text-left text-[#064B2A] lg:min-h-[140px] lg:px-3 focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 enabled:hover:bg-white/50 disabled:cursor-not-allowed"
              >
                <span
                  aria-hidden="true"
                  className="flex h-12 w-12 shrink-0 items-center justify-center text-3xl font-black"
                  style={{ color: item.color }}
                >
                  {item.symbol}
                </span>
                <span className="min-w-0 flex-1">
                  <span className="flex flex-wrap items-center gap-2 font-extrabold text-[#064B2A] lg:text-lg">
                    {item.label}
                    <span className="text-[10px] font-semibold text-slate-700">
                      {item.nature === "connecte" ? "Espace connecté" : "Autonome"}
                    </span>
                    {locked && <span className="text-[10px] font-bold text-slate-700">Verrouillé</span>}
                    {waiting && <span className="text-[10px] font-semibold text-slate-700">Vérification…</span>}
                  </span>
                  <span className="mt-1 block text-sm font-medium leading-5 text-slate-800 lg:text-base">{item.description}</span>
                  {locked && <span className="mt-2 block text-xs font-semibold text-slate-700">Accès fermé par l’administration NAXA</span>}
                  {enabled && <span className="mt-2 block text-xs font-bold text-[#064B2A]">Accéder à cet espace <span aria-hidden="true">→</span></span>}
                </span>
              </button>
            );
          })}
        </div>

        <p className="mt-6 text-center text-xs leading-5 text-slate-700">
          NAXA est réservé aux personnes âgées de 18 ans ou plus. Les espaces professionnels disposent de leurs propres contrôles d’accès.
        </p>
      </div>
    </main>
  );
}
