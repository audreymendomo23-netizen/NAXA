import { createClient, type SupabaseClient, type User } from "@supabase/supabase-js";

type RequestWithHeaders = Pick<Request, "headers">;

export type SupabaseBearerAuthResult =
  | { ok: true; supabase: SupabaseClient; user: User }
  | {
      ok: false;
      status: 401 | 503;
      code: "AUTH_REQUIRED" | "AUTH_INVALID" | "AUTH_UNAVAILABLE" | "SUPABASE_NOT_CONFIGURED";
    };

/**
 * Read one Authorization: Bearer <access_token> header.
 * The token is never accepted from query parameters, request bodies or cookies.
 */
export function readSupabaseBearerToken(request: RequestWithHeaders): string | null {
  const authorization = request.headers.get("authorization");
  if (!authorization) return null;

  const match = /^Bearer\s+([^\s]+)$/i.exec(authorization.trim());
  return match?.[1] ?? null;
}

/**
 * Authenticate a native/API request with Supabase Auth and return an anon-key
 * client whose PostgREST requests carry the verified user's JWT, so RLS remains
 * in force. This helper deliberately has no service-role or cookie fallback.
 */
export async function authenticateSupabaseBearer(
  request: RequestWithHeaders
): Promise<SupabaseBearerAuthResult> {
  const token = readSupabaseBearerToken(request);
  if (!token) return { ok: false, status: 401, code: "AUTH_REQUIRED" };

  const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL;
  const anonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
  if (!supabaseUrl || !anonKey) {
    return { ok: false, status: 503, code: "SUPABASE_NOT_CONFIGURED" };
  }

  try {
    const supabase = createClient(supabaseUrl, anonKey, {
      auth: {
        persistSession: false,
        autoRefreshToken: false,
        detectSessionInUrl: false,
      },
      global: {
        headers: { Authorization: `Bearer ${token}` },
      },
    });

    // Do not trust decoded JWT claims alone. Supabase Auth validates the token.
    const { data, error } = await supabase.auth.getUser(token);
    if (error) {
      // A rate limit, transport outage or upstream 5xx is not a revoked token.
      // Native clients must preserve encrypted credentials on transient failures.
      if (!error.status || error.status === 429 || error.status >= 500) {
        return { ok: false, status: 503, code: "AUTH_UNAVAILABLE" };
      }
      return { ok: false, status: 401, code: "AUTH_INVALID" };
    }
    if (!data.user) return { ok: false, status: 401, code: "AUTH_INVALID" };

    // Replay opt-in. The RPC reads the same verified JWT, not a supplied user or session ID.
    // Do not change failure handling until this RPC is qualified on the target environment.
    if (process.env.NAXA_IAM_SESSION_GUARD === "1" &&
        supabaseUrl.replace(/\/$/, "") === "https://pwfftcsjyeibxxqhwysw.supabase.co") {
      const guard = await supabase.rpc("naxa_iam_current_session_allowed");
      if (guard.error || typeof guard.data !== "boolean") {
        return { ok: false, status: 503, code: "AUTH_UNAVAILABLE" };
      }
      if (!guard.data) return { ok: false, status: 401, code: "AUTH_INVALID" };
    }

    return { ok: true, supabase, user: data.user };
  } catch {
    return { ok: false, status: 503, code: "AUTH_UNAVAILABLE" };
  }
}
