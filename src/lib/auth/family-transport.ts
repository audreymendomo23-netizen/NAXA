// Shared transport: only known Auth endpoints are routed, never Data API or admin calls.
export function familyOperation(input: RequestInfo | URL, init?: RequestInit): string | null {
  const raw = typeof input === "string" ? input : input instanceof URL ? input.href : input.url;
  const url = new URL(raw);
  const base = process.env.NEXT_PUBLIC_SUPABASE_URL;
  if (!base || url.origin !== new URL(base).origin || (init?.method ?? (input instanceof Request ? input.method : "GET")).toUpperCase() !== "POST") return null;
  if (url.pathname === "/auth/v1/token") {
    const grant = url.searchParams.get("grant_type");
    return grant && ["password", "pkce", "refresh_token"].includes(grant) ? grant : null;
  }
  if (url.pathname === "/auth/v1/verify") return "verify";
  if (url.pathname === "/auth/v1/signup") return "signup";
  if (url.pathname === "/auth/v1/logout") {
    const scope = url.searchParams.get("scope") ?? "global";
    return ["local","global","others"].includes(scope) ? "logout:" + scope : null;
  }
  return null;
}
// For SDK callers that use getUser() before privileged server operations,
// require both provider validation and the family guard. No credentials from cookies,
// user metadata or caller-supplied IDs enter the decision.
export async function familyVerifiedUserFetch(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  const original = new Request(input,init);
  const base = process.env.NEXT_PUBLIC_SUPABASE_URL;
  const url = new URL(original.url);
  if (!base || url.origin !== new URL(base).origin || url.pathname !== "/auth/v1/user" || original.method !== "GET") return fetch(original);
  const provider = await fetch(original);
  if (!provider.ok) return provider;
  const bearer = original.headers.get("authorization");
  const apiKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY;
  const error = (status: number, code: string) => Response.json({code,error_code:code,msg:code},{status,headers:{"Cache-Control":"no-store"}});
  if (!bearer || !apiKey) return error(401,"session_not_found");
  try {
    const gate = await fetch(new URL("/rest/v1/rpc/naxa_family_active",base),{
      method:"POST",headers:{apikey:apiKey,Authorization:bearer,"Content-Type":"application/json"},body:"{}",cache:"no-store",redirect:"error"
    });
    if (gate.status===401 || gate.status===403) return error(401,"session_not_found");
    if (!gate.ok) return error(503,"AUTH_UNAVAILABLE");
    return await gate.json()===true ? provider : error(401,"session_not_found");
  } catch { return error(503,"AUTH_UNAVAILABLE"); }
}
export function familyTransport(origin: string): typeof fetch {
  return async (input, init) => {
    const operation = familyOperation(input,init);
    if (!operation) return familyVerifiedUserFetch(input,init);
    const original = new Request(input,init);
    const headers = new Headers({"Content-Type":"application/json"});
    const authorization = original.headers.get("authorization");
    if (operation.startsWith("logout:") && authorization) headers.set("Authorization",authorization);
    return fetch(new URL("/api/v1/auth/family?operation="+encodeURIComponent(operation),origin),{
      method:"POST",headers,body:await original.text(),cache:"no-store",redirect:"error",credentials:"omit"
    });
  };
}
