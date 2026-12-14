import type { User } from "@supabase/supabase-js";
import { supabaseAdmin } from "@/lib/supabase/server";

// Trusted server-only caller: pass the user returned by verified Auth, never request JSON.
// A recent confirmation prevents retroactive mail on ordinary logins.
export async function queueConfirmedWelcome(user: User | null | undefined) {
  if (!user?.email || !user.email_confirmed_at || user.app_metadata?.naxa_welcome_email_sent_at) return false;
  const age = Date.now() - Date.parse(user.email_confirmed_at);
  if (!Number.isFinite(age) || age < -60_000 || age > 15 * 60_000) return false;
  try {
    const { error } = await supabaseAdmin().rpc("enqueue_naxa_email_event", {
      p_event_key: "account-activated:" + user.id,
      p_event_type: "account.activated",
      p_universe: "client",
      p_recipient_email: user.email,
      p_subject: "NAXA — compte activé",
      p_text_body: "Votre adresse e-mail a été confirmée. Votre courrier de bienvenue est disponible.",
      p_recipient_user_id: user.id,
      p_metadata: {},
    });
    return !error;
  } catch { return false; } // Never break confirmed Auth because e-mail delivery is unavailable.
}
