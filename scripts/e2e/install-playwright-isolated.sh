#!/usr/bin/env bash
# Keep test tooling outside the locked application dependency tree.
set -euo pipefail
mode="${1:---chromium}"
case "$mode" in --chromium|--with-deps|--modules-only) ;; *) echo "Unknown browser install mode" >&2; exit 2;; esac
test -f package.json
test -f package-lock.json
test -d node_modules
root="$(pwd -P)"
tmp="$(mktemp -d "${RUNNER_TEMP:-/tmp}/naxa-playwright.XXXXXXXX")"
before="$(sha256sum package-lock.json package.json)"
# Exact tool version; its only mandatory dependency is the same-version core.
# Never run npm install against the application root, even on failure.
npm install --prefix "$tmp" --no-save --package-lock=false --ignore-scripts --omit=optional --no-audit --no-fund playwright@1.65.1 playwright-core@1.65.1
for name in playwright playwright-core; do
  node -e 'const p=require(process.argv[1]);if(p.version!=="1.65.1")process.exit(1)' "$tmp/node_modules/$name/package.json"
  if [ -e "$root/node_modules/$name" ] || [ -L "$root/node_modules/$name" ]; then
    echo "Unexpected existing application module $name; refusing overwrite" >&2
    exit 1
  fi
  ln -s "$tmp/node_modules/$name" "$root/node_modules/$name"
done
test "$before" = "$(sha256sum package-lock.json package.json)"
node -e 'const assert=require("node:assert/strict");assert.ok(require("playwright").chromium);console.log("PLAYWRIGHT_ISOLATED_MODULES_OK")'
case "$mode" in
  --modules-only) ;;
  --chromium) node "$tmp/node_modules/playwright/cli.js" install chromium ;;
  --with-deps) node "$tmp/node_modules/playwright/cli.js" install --with-deps chromium ;;
esac
test "$before" = "$(sha256sum package-lock.json package.json)"
echo "PLAYWRIGHT_ISOLATED_INSTALL_OK $mode"
