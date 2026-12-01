"use client";
import { useEffect, useState } from "react";
import { usePathname } from "next/navigation";
import { EnTeteClient } from "@/components/EnTeteClient";
import { NaxaSupportWidget } from "@/components/NaxaSupportWidget";
import { supabaseBrowser } from "@/lib/supabase/client";
function appartientAuParcoursClient(pathname: string) {
  return pathname === "/client" || pathname.startsWith("/client/") || pathname === "/panier"
    || pathname === "/faq" || pathname === "/assistance" || pathname === "/scanner"
    || pathname === "/recherche" || pathname === "/notifications" || pathname === "/resultats"
    || pathname === "/gardes" || pathname.startsWith("/produit/") || pathname.startsWith("/offre/")
    || pathname === "/aide" || pathname === "/commande/nouvelle" || pathname === "/commande/bebe-maman"
    || pathname === "/achats/credit" || pathname.startsWith("/achats/credit/") || pathname === "/achats"
    || pathname.startsWith("/achats/") || pathname === "/favoris" || pathname.startsWith("/favoris/")
    || pathname === "/commandes" || pathname.startsWith("/commandes/") || pathname === "/reservations"
    || pathname.startsWith("/reservations/") || pathname.startsWith("/reservation/")
    || pathname.startsWith("/univers-reservation/") || pathname === "/parapharmacie"
    || pathname.startsWith("/parapharmacie/") || pathname === "/examens" || pathname.startsWith("/examens/")
    || pathname === "/prestations" || pathname.startsWith("/prestations/") || pathname === "/bebe-maman"
    || pathname.startsWith("/bebe-maman/") || pathname === "/suivi"
    || (pathname.startsWith("/suivi/") && !pathname.startsWith("/suivi/professionnel"));
}
function appartientAuParcoursProfessionnel(pathname: string) {
  return pathname.startsWith("/pharmacie") || pathname.startsWith("/partenaire") || pathname.startsWith("/centre-examens");
}
function bottomNavigationVisible(pathname: string) {
  return pathname === "/client" || pathname.startsWith("/client/") || pathname === "/scanner"
    || pathname === "/panier" || pathname === "/notifications" || pathname === "/resultats"
    || pathname.startsWith("/univers-reservation/") || pathname.startsWith("/reservation/");
}
export function ParcoursClientShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const [sessionReady, setSessionReady] = useState(false);
  const [clientConnecte, setClientConnecte] = useState(false);
  const [clientIdActif, setClientIdActif] = useState<string | null>(null);
  const [professionnelIdActif, setProfessionnelIdActif] = useState<string | null>(null);
  useEffect(() => {
    const supabase = supabaseBrowser();
    let actif = true;
    let revision = 0;
    let timer: number | undefined;
    const resetCompte = () => {
      setClientConnecte(false); setClientIdActif(null); setProfessionnelIdActif(null);
    };
    const courant = (version: number) => actif && version === revision;

    async function synchroniserCompte(version: number) {
      try {
        // Revalidate the identity from Auth, not from cached event metadata.
        const { data, error: authError } = await supabase.auth.getUser();
        if (!courant(version) || authError || !data.user) return;
        const user = data.user;
        const [{ data: profile, error }, { data: activeRole, error: activeRoleError }] = await Promise.all([
          supabase.from("profiles").select("role,actif").eq("id", user.id).maybeSingle(),
          supabase.rpc("naxa_business_function"),
        ]);
        if (!courant(version) || error || activeRoleError || !profile || profile.actif !== true) return;
        if (profile.role === "client" && activeRole === "client") {
          setClientConnecte(true); setClientIdActif(user.id); return;
        }
        if (profile.role !== "admin" && activeRole && activeRole !== "admin" && activeRole !== "client") {
          setProfessionnelIdActif(user.id);
        }
      } catch {
        // Fail closed if the session, profile or role cannot be verified.
        if (courant(version)) resetCompte();
      } finally {
        if (courant(version)) setSessionReady(true);
      }
    }
    function programmerSynchronisation(deconnecte = false) {
      const version = ++revision;
      if (timer !== undefined) window.clearTimeout(timer);
      resetCompte();
      setSessionReady(deconnecte);
      if (deconnecte) return;
      // Never call Supabase from inside its auth-event callback/lock.
      timer = window.setTimeout(() => { void synchroniserCompte(version); }, 0);
    }
    const { data: { subscription } } = supabase.auth.onAuthStateChange((event) => {
      if (actif) programmerSynchronisation(event === "SIGNED_OUT");
    });
    programmerSynchronisation();
    return () => {
      actif = false; ++revision;
      if (timer !== undefined) window.clearTimeout(timer);
      subscription.unsubscribe();
    };
  }, []);
  const parcoursClient = appartientAuParcoursClient(pathname);
  const parcoursClientAuthentifie = sessionReady && clientConnecte && parcoursClient;
  const widgetClientVisible = sessionReady && Boolean(clientIdActif) && parcoursClient && pathname !== "/faq";
  const widgetProfessionnelVisible = sessionReady && Boolean(professionnelIdActif) && appartientAuParcoursProfessionnel(pathname);
  const widgetVisible = widgetClientVisible || widgetProfessionnelVisible;
  return <>
    {parcoursClientAuthentifie && <EnTeteClient />}
    {parcoursClient ? (
      <div
        key={pathname}
        className={parcoursClientAuthentifie ? "naxa-immersive-page naxa-immersive-scroll" : undefined}
        style={parcoursClientAuthentifie ? undefined : { display: "contents" }}
        data-naxa-parcours={parcoursClientAuthentifie ? "client-authentifie" : undefined}
      >
        {children}
      </div>
    ) : children}
    {widgetVisible && <NaxaSupportWidget hasBottomNav={widgetClientVisible && bottomNavigationVisible(pathname)} />}
  </>;
}
