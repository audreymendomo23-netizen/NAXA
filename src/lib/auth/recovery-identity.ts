import { supabaseAdmin } from "@/lib/supabase/server";
import { isFinalizedNaxaProfile } from "@/lib/auth/finalized-profile";

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME = /^[a-z0-9][a-z0-9._-]{2,29}$/;

export function recoveryIdentity(body: { email?: unknown; username?: unknown } | null): string | null {
  if (!body || typeof body !== "object") return null;
  const email = String(body.email ?? "").trim().toLowerCase();
  const username = String(body.username ?? "").trim().toLowerCase();
  if (email && username) return null;
  if (email) return email.length <= 254 && EMAIL.test(email) ? email : null;
  return USERNAME.test(username) ? username : null;
}

// Server-only; never return a lookup result to an unauthenticated client.
// Retains the existing bounded Auth lookup strategy until a separately audited
// server-only index is available. No fallback to an unfinalized Auth account.
export async function resolveRecoveryEmail(identity: string): Promise<string | null> {
  const admin = supabaseAdmin();
  if (!identity.includes("@")) {
    const { data: profile, error } = await admin.from("profiles")
      .select("id,username").eq("username", identity).maybeSingle();
    if (error) throw error;
    if (!profile) return null;
    const { data, error: lookupError } = await admin.auth.admin.getUserById(profile.id);
    if (lookupError) return null;
    return data.user?.email && isFinalizedNaxaProfile(profile, data.user) ? data.user.email : null;
  }
  for (let page = 1; page <= 100; page++) {
    const { data, error } = await admin.auth.admin.listUsers({ page, perPage: 1000 });
    if (error) throw error;
    const user = data.users.find(item => item.email?.trim().toLowerCase() === identity);
    if (user) {
      const { data: profile, error: profileError } = await admin.from("profiles")
        .select("id,username").eq("id", user.id).maybeSingle();
      if (profileError) throw profileError;
      return profile && isFinalizedNaxaProfile(profile, user) ? user.email ?? null : null;
    }
    if (data.users.length < 1000) return null;
  }
  return null;
}
