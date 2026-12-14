#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# Qualification only. No deployment or provisioning of paid resources.
# Install adapter tooling in the disposable build workspace; preserve the
# existing application manifest and lockfile until a full lock update is tested.
npm install --no-save --package-lock=false @opennextjs/cloudflare@1.20.20 wrangler@4.164.0

# The Next.js build uses these public values at compile time.
: "${NEXT_PUBLIC_SUPABASE_URL:?Configure the isolated Replay Supabase URL}"
: "${NEXT_PUBLIC_SUPABASE_ANON_KEY:?Configure the isolated Replay Supabase public key}"
# Require an explicit test URL matching the public URL; never infer production.
: "${NAXA_CF_REPLAY_URL:?Configure the approved Replay project URL}"
if [[ "$NEXT_PUBLIC_SUPABASE_URL" != "$NAXA_CF_REPLAY_URL" ]]; then
  echo "Refusing build: Supabase URL differs from the approved Replay URL." >&2
  exit 1
fi
# No service-account private key is required in the build environment.
if [[ -n "${FIREBASE_SERVICE_ACCOUNT_JSON:-}" || -n "${SUPABASE_SECRET_KEY:-}" || -n "${SUPABASE_SERVICE_ROLE_KEY:-}" ]]; then
  echo "Refusing build: server-only secrets must not be supplied at build time." >&2
  exit 1
fi
npx --no-install opennextjs-cloudflare build
npx --no-install wrangler deploy --dry-run --outdir .wrangler/naxa-plus-dry-run
