#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# Build the actual NAXA+ project on Cloudflare. No deployment from this script.
# The existing Vercel production remains intact until the new host is qualified.
# The two public client values have one source of truth for build and runtime.
# Do not trust stale dashboard build variables. Never load a private key here.
NEXT_PUBLIC_SUPABASE_URL="$(node -e 'process.stdout.write(JSON.parse(require("node:fs").readFileSync("wrangler.jsonc","utf8")).vars.NEXT_PUBLIC_SUPABASE_URL)')"
NEXT_PUBLIC_SUPABASE_ANON_KEY="$(node -e 'const v=JSON.parse(require("node:fs").readFileSync("wrangler.jsonc","utf8")).vars.NEXT_PUBLIC_SUPABASE_ANON_KEY; const p=JSON.parse(Buffer.from(v.split(".")[1],"base64url").toString("utf8")); if(p.role!=="anon"||p.ref!=="eouwtuusnsuxaejsxknf") throw Error("Invalid NAXA public anon key"); process.stdout.write(v)')"
export NEXT_PUBLIC_SUPABASE_URL NEXT_PUBLIC_SUPABASE_ANON_KEY
if [[ "$NEXT_PUBLIC_SUPABASE_URL" != "https://eouwtuusnsuxaejsxknf.supabase.co" ]]; then
  echo "Refusing build: incorrect NAXA+ production project URL in Wrangler configuration." >&2
  exit 1
fi
echo "NAXA+ production public Supabase configuration verified (Wrangler)."
# Never supply server-only secrets to the build environment.
if [[ -n "${FIREBASE_SERVICE_ACCOUNT_JSON:-}" || -n "${SUPABASE_SECRET_KEY:-}" || -n "${SUPABASE_SERVICE_ROLE_KEY:-}" ]]; then
  echo "Refusing build: server-only secrets must not be supplied at build time." >&2
  exit 1
fi

npm install --no-save --package-lock=false @opennextjs/cloudflare@1.20.20 wrangler@4.164.0

# Adapter configuration is local to this disposable build workspace.
# Do not modify the existing Vercel build's TypeScript dependency graph.
if [[ ! -f open-next.config.ts ]]; then
  printf '%s\n' 'import { defineCloudflareConfig } from "@opennextjs/cloudflare";' 'export default defineCloudflareConfig({});' > open-next.config.ts
fi
npx --no-install opennextjs-cloudflare build
npx --no-install wrangler deploy --dry-run --outdir .wrangler/naxa-plus-dry-run
