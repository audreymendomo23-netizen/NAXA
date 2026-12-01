import { createBrowserClient } from "@supabase/ssr";
import { familyTransport } from "@/lib/auth/family-transport";

export function supabaseBrowser() {
  return createBrowserClient(
    process.env.NEXT_PUBLIC_SUPABASE_URL!,
    process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY!,
    process.env.NEXT_PUBLIC_NAXA_FAMILY_AUTH_ENABLED === "true" && typeof window !== "undefined" ? { global: { fetch: familyTransport(window.location.origin) } } : {}
  );
}