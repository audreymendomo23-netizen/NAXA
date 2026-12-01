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
export function familyTransport(origin: string): typeof fetch {
  return async (input, init) => {
    const operation = familyOperation(input,init);
    if (!operation) return fetch(input,init);
    const original = new Request(input,init);
    const headers = new Headers({"Content-Type":"application/json"});
    const authorization = original.headers.get("authorization");
    if (operation.startsWith("logout:") && authorization) headers.set("Authorization",authorization);
    return fetch(new URL("/api/v1/auth/family?operation="+encodeURIComponent(operation),origin),{
      method:"POST",headers,body:await original.text(),cache:"no-store",redirect:"error",credentials:"omit"
    });
  };
}
