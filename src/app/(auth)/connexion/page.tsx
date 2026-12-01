"use client";

import { Suspense, useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { supabaseBrowser } from "@/lib/supabase/client";
import { Logo } from "@/components/Logo";
import { CocheValidation } from "@/components/CocheValidation";
import {
  ecosystemeDepuisChemin,
  estEcosystemeId,
  ECOSYSTEME_PAR_ID,
  espaceAuthentificationEcosysteme,
  routeProfessionnelleEcosysteme,
} from "@/lib/ecosystemes";

type Bulle = { x: number; y: number; vx: number; vy: number; r: number };
type Particule = { x: number; y: number; vx: number; vy: number; vie: number; rayon: number; couleur: string };
type Halo = { x: number; y: number; vie: number };

const d = (n: number) => ({ "--i": n } as React.CSSProperties);

const ROUTE_PAR_ROLE_ACTIF: Record<string, string> = {
  client: "/client",
  pharmacie: "/pharmacie",
  promoteur: "/pharmacie/promoteur",
  caisse: "/pharmacie/caisse",
  responsable: "/pharmacie",
  comptable: "/pharmacie/comptable",
  pharmacien: "/pharmacie/pharmacien",
  gestionnaire_stock: "/pharmacie/gestionnaire-stock",
  magasinier: "/pharmacie/gestionnaire-stock",
  livreur: "/pharmacie/livreur",
  admin: "/admin",
};

function safeInternalPath(value: string | null) {
  if (!value || !value.startsWith("/")) return "/";
  try {
    const target = new URL(value, "https://naxa.invalid");
    return target.origin === "https://naxa.invalid"
      ? target.pathname + target.search + target.hash
      : "/";
  } catch {
    return "/";
  }
}

function BullesConnexion() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const context = canvas?.getContext("2d", { alpha: true });
    if (!canvas || !context) return;

    const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    let width = 0;
    let height = 0;
    let frame = 0;
    let previous = 0;
    let dernierGeste = 0;
    const bulles: Bulle[] = [];
    const particules: Particule[] = [];
    const halos: Halo[] = [];
    const couleurs = ["rgba(255, 227, 61,", "rgba(10, 107, 58,", "rgba(255, 255, 255,"];

    const redimensionner = () => {
      const rect = canvas.getBoundingClientRect();
      width = rect.width;
      height = rect.height;
      const dpr = Math.min(window.devicePixelRatio || 1, 1.5);
      canvas.width = Math.max(1, Math.floor(width * dpr));
      canvas.height = Math.max(1, Math.floor(height * dpr));
      context.setTransform(dpr, 0, 0, dpr, 0, 0);
      if (bulles.length === 0) {
        for (let i = 0; i < 10; i++) {
          const r = 15 + Math.random() * 45;
          bulles.push({
            x: r + Math.random() * Math.max(1, width - r * 2),
            y: r + Math.random() * Math.max(1, height - r * 2),
            vx: (Math.random() - 0.5) * 0.34,
            vy: (Math.random() - 0.5) * 0.34,
            r,
          });
        }
      } else {
        bulles.forEach((b) => {
          b.x = Math.min(width - b.r, Math.max(b.r, b.x));
          b.y = Math.min(height - b.r, Math.max(b.r, b.y));
        });
      }
      if (reduceMotion) dessiner(performance.now(), false);
    };

    const ajouterInteraction = (clientX: number, clientY: number, nombre: number) => {
      if (reduceMotion) return;
      const rect = canvas.getBoundingClientRect();
      const x = clientX - rect.left;
      const y = clientY - rect.top;
      halos.push({ x, y, vie: 1 });
      for (let i = 0; i < nombre; i++) {
        const angle = Math.random() * Math.PI * 2;
        const vitesse = 0.45 + Math.random() * 1.8;
        particules.push({
          x,
          y,
          vx: Math.cos(angle) * vitesse,
          vy: Math.sin(angle) * vitesse,
          vie: 1,
          rayon: 1 + Math.random() * 1.8,
          couleur: couleurs[Math.floor(Math.random() * couleurs.length)],
        });
      }
      if (particules.length > 140) particules.splice(0, particules.length - 140);
      if (halos.length > 12) halos.splice(0, halos.length - 12);
    };

    const pointerMove = (event: PointerEvent) => {
      if (event.pointerType === "mouse" && event.buttons === 0) {
        const now = performance.now();
        if (now - dernierGeste < 42) return;
        dernierGeste = now;
        ajouterInteraction(event.clientX, event.clientY, 2);
      } else {
        const now = performance.now();
        if (now - dernierGeste < 42) return;
        dernierGeste = now;
        ajouterInteraction(event.clientX, event.clientY, 3);
      }
    };
    const pointerDown = (event: PointerEvent) => ajouterInteraction(event.clientX, event.clientY, 12);

    function dessiner(now: number, animer = true) {
      const delta = Math.min(2, previous ? (now - previous) / 16.67 : 1);
      previous = now;
      context!.clearRect(0, 0, width, height);

      bulles.forEach((b, index) => {
        if (animer && !reduceMotion) {
          b.x += b.vx * delta;
          b.y += b.vy * delta;
          if (b.x < b.r || b.x > width - b.r) b.vx *= -1;
          if (b.y < b.r || b.y > height - b.r) b.vy *= -1;
          b.x = Math.min(width - b.r, Math.max(b.r, b.x));
          b.y = Math.min(height - b.r, Math.max(b.r, b.y));
        }
        const reflet = context!.createRadialGradient(
          b.x - b.r * 0.3, b.y - b.r * 0.35, 1, b.x, b.y, b.r
        );
        reflet.addColorStop(0, "rgba(255,255,255,0)");
        reflet.addColorStop(0.78, index % 2 ? "rgba(10,107,58,0.015)" : "rgba(255,227,61,0.02)");
        reflet.addColorStop(1, index % 2 ? "rgba(10,107,58,0.08)" : "rgba(184,143,0,0.12)");
        context!.beginPath();
        context!.fillStyle = reflet;
        context!.strokeStyle = index % 2 ? "rgba(10,107,58,0.14)" : "rgba(184,143,0,0.19)";
        context!.lineWidth = 1;
        context!.arc(b.x, b.y, b.r, 0, Math.PI * 2);
        context!.fill();
        context!.stroke();
      });

      if (animer && !reduceMotion) {
        halos.forEach((h) => {
          h.vie -= delta / 60;
          const progression = 1 - h.vie;
          const rayon = 8 + progression * 35;
          const gradient = context!.createRadialGradient(h.x, h.y, 0, h.x, h.y, rayon);
          gradient.addColorStop(0, `rgba(255,227,61,${Math.max(0, h.vie) * 0.10})`);
          gradient.addColorStop(1, "rgba(255,227,61,0)");
          context!.beginPath();
          context!.fillStyle = gradient;
          context!.arc(h.x, h.y, rayon, 0, Math.PI * 2);
          context!.fill();
        });
        halos.splice(0, halos.length, ...halos.filter((h) => h.vie > 0));

        particules.forEach((p) => {
          p.x += p.vx * delta;
          p.y += p.vy * delta;
          p.vx *= 0.985;
          p.vy *= 0.985;
          p.vie -= delta / 60;
          context!.beginPath();
          context!.fillStyle = `${p.couleur}${Math.max(0, p.vie) * 0.65})`;
          context!.arc(p.x, p.y, p.rayon, 0, Math.PI * 2);
          context!.fill();
        });
        particules.splice(0, particules.length, ...particules.filter((p) => p.vie > 0));
        frame = window.requestAnimationFrame((t) => dessiner(t, true));
      }
    }

    redimensionner();
    const observer = new ResizeObserver(redimensionner);
    observer.observe(canvas);
    if (!reduceMotion) {
      window.addEventListener("pointermove", pointerMove, { passive: true });
      window.addEventListener("pointerdown", pointerDown, { passive: true });
      frame = window.requestAnimationFrame((t) => dessiner(t, true));
    }

    return () => {
      window.cancelAnimationFrame(frame);
      observer.disconnect();
      window.removeEventListener("pointermove", pointerMove);
      window.removeEventListener("pointerdown", pointerDown);
    };
  }, []);

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      className="pointer-events-none absolute inset-0 h-full w-full"
      style={{ zIndex: 0, background: "transparent" }}
    />
  );
}

function GoogleIcon() {
  return (
    <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5 shrink-0">
      <path fill="#4285F4" d="M21.6 12.23c0-.7-.06-1.37-.18-2.02H12v3.83h5.38a4.6 4.6 0 0 1-1.99 3.02v2.51h3.22c1.89-1.74 2.99-4.3 2.99-7.34Z" />
      <path fill="#34A853" d="M12 22c2.7 0 4.96-.9 6.61-2.43l-3.22-2.51c-.9.6-2.05.96-3.39.96-2.61 0-4.82-1.76-5.61-4.13H3.06v2.59A10 10 0 0 0 12 22Z" />
      <path fill="#FBBC05" d="M6.39 13.89A6 6 0 0 1 6.08 12c0-.66.11-1.3.31-1.89V7.52H3.06A10 10 0 0 0 2 12c0 1.61.39 3.13 1.06 4.48l3.33-2.59Z" />
      <path fill="#EA4335" d="M12 5.98c1.47 0 2.79.51 3.83 1.51l2.87-2.87C16.95 2.9 14.7 2 12 2a10 10 0 0 0-8.94 5.52l3.33 2.59C7.18 7.74 9.39 5.98 12 5.98Z" />
    </svg>
  );
}

function TitreEspace() {
  const search = useSearchParams();
  const retour = safeInternalPath(search.get("retour"));
  const queryEcosysteme = search.get("ecosysteme");
  const ecosysteme = estEcosystemeId(queryEcosysteme) ? queryEcosysteme : ecosystemeDepuisChemin(retour);
  const titre = search.get("professionnel") === "1"
    ? "Accès pro · " + ECOSYSTEME_PAR_ID[ecosysteme].shortLabel
    : ecosysteme === "pharmacie" ? "Espace pharmacie" : "Espace " + ECOSYSTEME_PAR_ID[ecosysteme].shortLabel;

  return (
    <p
      className="reveal inline-flex max-w-[46vw] items-center gap-2 truncate whitespace-nowrap rounded-full border-[1.5px] border-naxa-green-100 bg-white/70 px-3 py-2 text-sm font-extrabold tracking-tight text-[#064B2A] shadow-sm sm:max-w-none sm:px-4 sm:text-xl"
      style={d(0)}
    >
      <span
        aria-hidden="true"
        className="h-2 w-2 shrink-0 rounded-full bg-[#FFE33D] ring-[3px] ring-[#FFE33D]/40"
      />
      {titre}
    </p>
  );
}


function AccesProfessionnel() {
  const search = useSearchParams();
  const retour = safeInternalPath(search.get("retour"));
  const queryEcosysteme = search.get("ecosysteme");
  const ecosysteme = estEcosystemeId(queryEcosysteme) ? queryEcosysteme : ecosystemeDepuisChemin(retour);
  if (search.get("espace") === "pharmacie" || search.get("professionnel") === "1") return null;
  const target = routeProfessionnelleEcosysteme(ecosysteme);
  const authSpace = espaceAuthentificationEcosysteme(ecosysteme);
  const href = `/connexion?espace=${authSpace}&retour=${encodeURIComponent(target)}&professionnel=1&ecosysteme=${ecosysteme}`;
  return (
    <Link
      href={href}
      aria-label={`Accès professionnel ${ECOSYSTEME_PAR_ID[ecosysteme].label}`}
      title={`Accès professionnel · ${ECOSYSTEME_PAR_ID[ecosysteme].label}`}
      className="inline-flex min-h-10 shrink-0 items-center gap-1.5 rounded-full border border-[#0B5D36]/15 bg-white/90 px-2.5 text-[11px] font-extrabold text-[#064B2A] shadow-sm transition hover:bg-white sm:px-3 sm:text-xs"
    >
      <svg viewBox="0 0 24 24" className="h-5 w-5 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
        <circle cx="12" cy="8" r="3.2"/>
        <path d="M5 20c.5-3.4 2.8-5.2 7-5.2s6.5 1.8 7 5.2"/>
        <path d="M18.5 4.5h3M20 3v3"/>
      </svg>
      <span className="sm:hidden">Accès pro</span>
      <span className="hidden sm:inline">Accès professionnel</span>
    </Link>
  );
}

function Formulaire() {
  const router = useRouter();
  const search = useSearchParams();
  const retour = safeInternalPath(search.get("retour"));
  const professionnel = search.get("professionnel") === "1";
  const [username, setUsername] = useState("");
  const [usernameRecognition, setUsernameRecognition] = useState<"idle" | "checking" | "recognized">("idle");
  const [password, setPassword] = useState("");
  const [show, setShow] = useState(false);
  const [remember, setRemember] = useState(true);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const showLoginButton = username.trim().length > 0 || password.length > 0 || busy || Boolean(error);

  useEffect(() => {
    const value = username.trim().toLowerCase();
    if (!/^[a-z0-9][a-z0-9._-]{2,29}$/.test(value)) {
      setUsernameRecognition("idle");
      return;
    }

    const controller = new AbortController();
    setUsernameRecognition("checking");
    const timer = window.setTimeout(async () => {
      try {
        const response = await fetch("/api/auth/username-recognition", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ username: value }),
          signal: controller.signal,
        });
        const result = await response.json();
        if (!controller.signal.aborted) {
          setUsernameRecognition(result.recognized ? "recognized" : "idle");
        }
      } catch {
        if (!controller.signal.aborted) setUsernameRecognition("idle");
      }
    }, 300);

    return () => {
      window.clearTimeout(timer);
      controller.abort();
    };
  }, [username]);

  useEffect(() => {
    if (search.get("redirectionRole") !== "1") return;

    let annule = false;
    void (async () => {
      try {
        const sb = supabaseBrowser();
        const { data: auth } = await sb.auth.getUser();
        if (!auth.user) {
          if (!annule) router.replace("/");
          return;
        }

        const { data: activeRole, error: activeRoleError } = await sb.rpc("naxa_business_function");
        if (annule) return;
        if (!activeRoleError && typeof activeRole === "string") {
          router.replace(ROUTE_PAR_ROLE_ACTIF[activeRole] ?? "/");
        } else {
          const { data: supportAgent } = await sb.from("support_agents")
            .select("status")
            .eq("user_id", auth.user.id)
            .maybeSingle();
          if (annule) return;
          router.replace(supportAgent?.status === "active" ? "/equipe-support" : "/");
        }
        router.refresh();
      } catch {
        if (!annule) router.replace("/");
      }
    })();

    return () => {
      annule = true;
    };
  }, [router, search]);

  async function login(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");

    try {
      const r = await fetch("/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password, remember, espace: search.get("espace") === "pharmacie" ? "pharmacie" : search.get("espace") === "client" ? "client" : null }),
      });
      const d = await r.json();

      if (!r.ok) {
        setError(d.error || "Identifiants incorrects.");
        return;
      }

      // Une erreur de stockage local ne doit pas annuler une authentification réussie.
      try {
        window.localStorage.setItem("naxa-remember", remember ? "1" : "0");
      } catch {
        // Le choix ne pourra pas être mémorisé sur cet appareil.
      }

      if (d.espace === "support_agent") {
        router.replace(d.must_change_password === true ? "/activation-agent" : "/equipe-support");
        router.refresh();
        return;
      }

      let destination = retour;

      // En l'absence d'une destination explicite, respecter l'espace choisi.
      if (!search.get("retour") || retour === "/") {
        destination = search.get("espace") === "pharmacie" ? "/pharmacie" : "/client";
        try {
          const sb = supabaseBrowser();
          const { data: auth } = await sb.auth.getUser();
          if (auth.user) {
            const { data: activeRole, error: activeRoleError } = await sb.rpc("naxa_business_function");
            if (!activeRoleError && typeof activeRole === "string") {
              let partenaireActif = false;
              if (activeRole === "client" && search.get("espace") !== "client") {
                const { data: memberships } = await sb.from("partner_members")
                  .select("partner_id,partners!inner(status)")
                  .eq("user_id", auth.user.id)
                  .in("member_role", ["owner", "manager"]);
                partenaireActif = (memberships ?? []).some((membership: any) => membership.partners?.status === "active");
              }
              destination = partenaireActif
                ? "/partenaire/catalogue"
                : ROUTE_PAR_ROLE_ACTIF[activeRole] ?? "/";
            }
          }
        } catch {
          // La connexion est déjà réussie : conserver la destination de repli.
        }
      }

      // The login route sets SSR cookies; remount session-dependent providers.
      window.location.replace(destination);
    } catch {
      setError("Connexion impossible. Vérifiez votre connexion internet et réessayez.");
    } finally {
      setBusy(false);
    }
  }

  async function google() {
    setError("");
    setBusy(true);
    const next =
      search.get("retour") && retour !== "/"
        ? retour
        : "/connexion?redirectionRole=1";
    // Le parcours serveur conserve le cookie PKCE nécessaire au callback OAuth.
    window.location.assign(`/api/auth/google?next=${encodeURIComponent(next)}`);
  }

  return (
    <form
      onSubmit={login}
      className="carte w-full max-w-sm space-y-3 !max-w-none !rounded-none !border-0 !bg-transparent !p-0 !shadow-none !space-y-3 text-naxa-green-900"
    >
      <div className="connexion-titre text-center">
        <h1
          className="reveal !m-0 !p-0 text-center text-4xl font-extrabold text-naxa-green-900 !leading-[1.05]"
          style={d(1)}
        >
          Connexion
        </h1>
        <p
          className="reveal !mb-0 !mt-1 !p-0 text-center text-sm font-semibold !leading-[1.3]"
          style={{ ...d(2), color: "#9B7A00" }}
        >
          Entrez votre Nom d'utilisateur et votre Mot de passe
        </p>
      </div>

      <div className="reveal relative !mt-6" style={d(3)}>
        <input
          id="username"
          placeholder=" "
          className="champ peer w-full pr-12 !min-h-[62px] !pt-6 !pb-1 !border-naxa-green-100"
          required
          value={username}
          onChange={(e) => setUsername(e.target.value.toLowerCase())}
          autoComplete="username"
        />
        <label
          htmlFor="username"
          className="pointer-events-none absolute left-5 top-2 text-xs font-semibold !text-[#9B7A00] transition-all duration-200 ease-out peer-placeholder-shown:top-1/2 peer-placeholder-shown:-translate-y-1/2 peer-placeholder-shown:text-base peer-placeholder-shown:font-normal peer-placeholder-shown:!text-[#9B7A00] peer-focus:top-2 peer-focus:translate-y-0 peer-focus:text-xs peer-focus:font-semibold peer-focus:!text-[#9B7A00]"
        >
          Nom d'utilisateur
        </label>
        <CocheValidation visible={usernameRecognition === "recognized"} label="Nom d’utilisateur reconnu" right="14px" />
      </div>

      <div className="reveal relative" style={d(4)}>
        <input
          id="password"
          placeholder=" "
          className="champ peer w-full pr-20 !min-h-[62px] !pt-6 !pb-1 !border-naxa-green-100"
          required
          type={show ? "text" : "password"}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          autoComplete="current-password"
        />
        <label
          htmlFor="password"
          className="pointer-events-none absolute left-5 top-2 text-xs font-semibold !text-[#9B7A00] transition-all duration-200 ease-out peer-placeholder-shown:top-1/2 peer-placeholder-shown:-translate-y-1/2 peer-placeholder-shown:text-base peer-placeholder-shown:font-normal peer-placeholder-shown:!text-[#9B7A00] peer-focus:top-2 peer-focus:translate-y-0 peer-focus:text-xs peer-focus:font-semibold peer-focus:!text-[#9B7A00]"
        >
          Mot de passe
        </label>
        <button
          type="button"
          className="absolute right-2 top-1/2 -translate-y-1/2 px-2 text-xs font-bold text-naxa-green-900"
          onClick={() => setShow(!show)}
        >
          {show ? "Masquer" : "Afficher"}
        </button>
      </div>

      <div
        className="reveal flex items-center justify-between gap-2 whitespace-nowrap text-base text-naxa-green-900"
        style={d(5)}
      >
        <label className="flex items-center gap-1.5 whitespace-nowrap font-bold">
          <input
            type="checkbox"
            className="accent-naxa-canari h-5 w-5"
            checked={remember}
            onChange={(e) => setRemember(e.target.checked)}
          />
          Rester connecté
        </label>
        <Link
          href={`/mot-de-passe-oublie?retour=${encodeURIComponent(retour)}`}
          className="whitespace-nowrap text-base font-semibold underline text-naxa-green-900"
        >
          Mot de passe oublié ?
        </Link>
      </div>

      <div
        aria-hidden={!showLoginButton}
        className={`overflow-hidden transition-all duration-200 ease-out ${showLoginButton ? "max-h-24 translate-y-0 opacity-100" : "max-h-0 -translate-y-1 opacity-0"}`}
      >
        <button
          className="reveal btn btn-canari w-full !min-h-[54px] !mt-5"
          data-naxa-ambulance="true"
          style={d(6)}
          disabled={busy || !showLoginButton}
          tabIndex={showLoginButton ? 0 : -1}
        >
          {busy ? "Connexion..." : "Connexion"}
        </button>
      </div>

      <div
        className="reveal relative py-0.5 text-center text-xs text-slate-600 !text-naxa-green-700"
        style={d(7)}
      >
        <span className="bg-white !bg-transparent px-2">ou</span>
      </div>

      <button
        type="button"
        onClick={google}
        className="reveal btn btn-clair w-full !min-h-[54px]"
        style={d(8)}
        disabled={busy}
      >
        <GoogleIcon />
        Connexion via Gmail
      </button>

      {error && (
        <p role="alert" className="text-sm text-red-700">
          {error}
        </p>
      )}

      {!professionnel && (
        <p
          className="reveal text-center text-base text-slate-600 !text-naxa-green-900"
          style={d(9)}
        >
          Vous n'avez pas de compte ?{" "}
          <Link
            href={`/creation-compte?retour=${encodeURIComponent(retour)}`}
            className="font-bold underline text-naxa-green-900"
          >
            Créer un compte
          </Link>
        </p>
      )}
      {professionnel && (
        <p className="text-center text-xs leading-5 text-slate-500">
          Utilisez les identifiants professionnels qui vous ont été attribués. Les accès restent soumis aux habilitations de votre organisation.
        </p>
      )}
    </form>
  );
}

export default function Connexion() {
  return (
    <main
      className="auth-ecran relative isolate flex min-h-[100dvh] flex-col overflow-hidden bg-naxa-green-900 px-[30px] !h-auto !min-h-[100dvh] !overflow-y-auto"
      style={{ backgroundColor: "#F2FAF5" }}
    >
      <BullesConnexion />
      <div
        className="relative z-10 w-full shrink-0 pt-3"
        style={{ paddingTop: "calc(env(safe-area-inset-top, 0px) + 12px)" }}
      >
        <div className="flex w-full items-center justify-between gap-2">
          <div className="logo-pastille reveal shrink-0" style={d(0)}>
            <Logo taille={30} />
          </div>
          <div className="flex min-w-0 items-center gap-2">
            <Suspense fallback={<span aria-hidden="true" className="h-6 w-24" />}>
              <TitreEspace />
            </Suspense>
            <Suspense fallback={<span aria-hidden="true" className="h-10 w-10" />}>
              <AccesProfessionnel />
            </Suspense>
          </div>
        </div>
      </div>
      <div className="relative z-10 flex w-full flex-1 items-center justify-center py-8">
        <div className="mt-[-60px] w-full max-w-[360px]">
          <Suspense>
            <Formulaire />
          </Suspense>
          <div className="mt-5 text-center">
            <Link href="/?choisirEcosysteme=1" className="text-xs font-semibold text-[#0A6B3A] underline underline-offset-4">
              Changer d’écosystème
            </Link>
          </div>
        </div>
      </div>
    </main>
  );
}
