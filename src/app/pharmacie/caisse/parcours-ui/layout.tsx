import { notFound } from "next/navigation";
import type { ReactNode } from "react";

export const dynamic = "force-dynamic";

export default function InternalCashierPreviewLayout({ children }: { children: ReactNode }) {
  if (process.env.NAXA_ENABLE_INTERNAL_UI_PREVIEWS !== "true") notFound();
  return children;
}
