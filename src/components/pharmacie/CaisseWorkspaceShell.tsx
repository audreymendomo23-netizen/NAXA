"use client";

import type { ReactNode } from "react";
import { CaisseSidebar } from "@/components/pharmacie/CaisseSidebar";

type CaisseWorkspaceShellProps = {
  children: ReactNode;
  sessionOpen?: boolean;
  creditsDue?: number;
  pharmacyName?: string;
};

/**
 * Shared visual shell for the cashier workspace.
 * It only owns layout/navigation chrome; all business state and actions stay
 * in the operational pages and existing Supabase/RPC workflows.
 */
export function CaisseWorkspaceShell({
  children,
  sessionOpen = false,
  creditsDue,
  pharmacyName,
}: CaisseWorkspaceShellProps) {
  return (
    <main className="naxa-workspace-shell min-h-[100dvh] pb-10 pt-3 sm:pt-4">
      <div className="mx-auto flex w-full max-w-[1680px] flex-col gap-4 lg:flex-row lg:items-start lg:gap-5">
        <CaisseSidebar
          sessionOpen={sessionOpen}
          creditsDue={creditsDue}
          pharmacyName={pharmacyName}
        />
        <div className="naxa-workspace-main min-w-0 flex-1 space-y-4">{children}</div>
      </div>
    </main>
  );
}
