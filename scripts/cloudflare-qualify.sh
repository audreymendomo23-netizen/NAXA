#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# Build the actual NAXA+ project on Cloudflare. No deployment from this script.
# The existing Vercel production remains intact until the new host is qualified.
: "${NEXT_PUBLIC_SUPABASE_URL:?Configure the NAXA production Supabase URL}"
: "${NEXT_PUBLIC_SUPABASE_ANON_KEY:?Configure the NAXA production public anon key}"
# Accept harmless surrounding whitespace and one trailing slash, never another project.
NEXT_PUBLIC_SUPABASE_URL="$(printf '%s' "$NEXT_PUBLIC_SUPABASE_URL" | sed 's/^[[:space:]]*//;s/[[:space:]]*$//;s:/$::')"
export NEXT_PUBLIC_SUPABASE_URL
if [[ "$NEXT_PUBLIC_SUPABASE_URL" != "https://eouwtuusnsuxaejsxknf.supabase.co" ]]; then
  echo "Refusing build: incorrect NAXA+ production project URL. Expected https://eouwtuusnsuxaejsxknf.supabase.co" >&2
  exit 1
fi
echo "NAXA+ production Supabase URL verified."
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
