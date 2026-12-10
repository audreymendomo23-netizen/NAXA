"use client";

import type { ReactNode } from "react";
import { PharmacienWorkspaceSidebar } from "@/components/pharmacie/PharmacienWorkspaceSidebar";
import { EspaceNaxaSwitcher } from "@/components/EspaceNaxaSwitcher";

type PharmacienSection = "dashboard" | "consultation" | "prescription" | "ordonnances" | "preparations" | "dispositifs" | "historique" | "rapports" | "profil";

type PharmacienWorkspaceShellProps = {
  children: ReactNode;
  activeTab: PharmacienSection;
  onNavigate: (section: PharmacienSection) => void;
};

/**
 * Coquille visuelle partagée de l'espace Pharmacien, alignée sur l'architecture
 * CaisseWorkspaceShell : navigation responsive séparée du contenu métier.
 * Les données et les opérations restent dans les vues et RPC existantes.
 */
export function PharmacienWorkspaceShell({
  children,
  activeTab,
  onNavigate,
}: PharmacienWorkspaceShellProps) {
  return (
    <main className="naxa-workspace-shell min-h-[100dvh] pb-10 pt-3 sm:pt-4">
      <div className="mx-auto flex w-full max-w-[1680px] flex-col gap-4 lg:flex-row lg:items-start lg:gap-5">
        <PharmacienWorkspaceSidebar activeTab={activeTab} onNavigate={onNavigate} />
        <div className="naxa-workspace-main min-w-0 flex-1 space-y-4"><div className="flex justify-end"><EspaceNaxaSwitcher current="pharmacien" /></div>{children}</div>
      </div>
    </main>
  );
}
