"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { supabaseBrowser } from "@/lib/supabase/client";
import { CocheValidation } from "@/components/CocheValidation";
import { textes, type Langue } from "@/lib/accueil-textes";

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

export function ConnexionFormulaire({ langue }: { langue: Langue }) {
  const router = useRouter();
  const search = useSearchParams();
  const retour = safeInternalPath(search.get("retour"));
  const t = textes[langue];
  function espaceHref(espace: "client" | "pharmacie") {
    const params = new URLSearchParams(search.toString());
    params.delete("redirectionRole");
    params.delete("retourAge");
    params.delete("choisirEcosysteme");
    params.set("espace", espace);
    if (espace === "pharmacie") params.set("professionnel", "1");
    else params.delete("professionnel");
    return `/connexion?${params.toString()}`;
  }
  const professionnel = search.get("professionnel") === "1" || search.get("espace") === "pharmacie";
  const [username, setUsername] = useState("");
  const [usernameRecognition, setUsernameRecognition] = useState<"idle" | "checking" | "recognized">("idle");
  const [password, setPassword] = useState("");
  const [show, setShow] = useState(false);
  const [remember, setRemember] = useState(true);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const showLoginButton = true;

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
      className="w-full min-w-0 space-y-3 text-naxa-green-900"
    >
      <nav aria-label={langue === "en" ? "Sign-in area" : "Espace de connexion"} className="flex flex-wrap justify-center gap-2 pb-2">
        {(["client", "pharmacie"] as const).map(espace => <Link key={espace} href={espaceHref(espace)} aria-current={search.get("espace") === espace ? "page" : undefined} className={`inline-flex min-h-11 items-center rounded-full border border-naxa-green-100 px-3 text-sm font-semibold ${search.get("espace") === espace ? "bg-naxa-green-900 text-white" : "bg-white text-naxa-green-900"}`}>{espace === "client" ? t.espaceClient : t.espacePharmacie}</Link>)}
      </nav>
      <div className="connexion-titre text-center">
        <h1
          className="naxa-family-heading !m-0 !p-0 text-center text-naxa-green-900"
          style={d(1)}
        >
          {langue === "en" ? "Sign in" : "Me connecter"}
        </h1>
        <p
          className="!mb-0 !mt-1 !p-0 text-center text-sm font-semibold !leading-[1.3]"
          style={{ ...d(2), color: "#064B2A" }}
        >
          {langue === "en" ? "Access your NAXA+ workspace" : "Retrouvez votre espace NAXA+"}
        </p>
      </div>

      <div className="relative !mt-6" style={d(3)}>
        <input
          id="username"
          placeholder=" "
          className="champ peer w-full pr-12 !min-h-[60px] !pt-6 !pb-1 !border-naxa-green-100"
          required
          value={username}
          onChange={(e) => setUsername(e.target.value.toLowerCase())}
          autoComplete="username"
        />
        <label
          htmlFor="username"
          className="pointer-events-none absolute left-5 top-2 text-xs font-semibold !text-[#064B2A] transition-all duration-200 ease-out peer-placeholder-shown:top-1/2 peer-placeholder-shown:-translate-y-1/2 peer-placeholder-shown:text-base peer-placeholder-shown:font-normal peer-placeholder-shown:!text-[#064B2A] peer-focus:top-2 peer-focus:translate-y-0 peer-focus:text-xs peer-focus:font-semibold peer-focus:!text-[#064B2A]"
        >
          Nom d'utilisateur
        </label>
        <CocheValidation visible={usernameRecognition === "recognized"} label="Nom d’utilisateur reconnu" right="14px" />
      </div>

      <div className="relative" style={d(4)}>
        <input
          id="password"
          placeholder=" "
          className="champ peer w-full pr-20 !min-h-[60px] !pt-6 !pb-1 !border-naxa-green-100"
          required
          type={show ? "text" : "password"}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          autoComplete="current-password"
        />
        <label
          htmlFor="password"
          className="pointer-events-none absolute left-5 top-2 text-xs font-semibold !text-[#064B2A] transition-all duration-200 ease-out peer-placeholder-shown:top-1/2 peer-placeholder-shown:-translate-y-1/2 peer-placeholder-shown:text-base peer-placeholder-shown:font-normal peer-placeholder-shown:!text-[#064B2A] peer-focus:top-2 peer-focus:translate-y-0 peer-focus:text-xs peer-focus:font-semibold peer-focus:!text-[#064B2A]"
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
        className="flex flex-wrap items-center justify-between gap-x-3 gap-y-2 text-sm text-naxa-green-900"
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
          className="text-sm font-semibold underline text-naxa-green-900"
        >
          Mot de passe oublié ?
        </Link>
      </div>

      <div
        aria-hidden={!showLoginButton}
        className={`overflow-hidden transition-all duration-200 ease-out ${showLoginButton ? "max-h-24 translate-y-0 opacity-100" : "max-h-0 -translate-y-1 opacity-0"}`}
      >
        <button
          className="btn btn-canari w-full !min-h-[60px] !mt-5"
          data-naxa-ambulance="true"
          style={d(6)}
          disabled={busy || !showLoginButton}
          tabIndex={showLoginButton ? 0 : -1}
        >
          {busy ? "Connexion..." : "Connexion"}
        </button>
      </div>

      <div
        className="relative py-0.5 text-center text-xs text-slate-600 !text-naxa-green-700"
        style={d(7)}
      >
        <span className="bg-white !bg-transparent px-2">ou</span>
      </div>

      <button
        type="button"
        onClick={google}
        className="btn btn-clair w-full !min-h-[60px]"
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
          className="text-center text-base text-slate-600 !text-naxa-green-900"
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

