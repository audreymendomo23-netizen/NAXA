#!/usr/bin/env bash
# Internal Android build delivery only. Never upload databases, production credentials or public releases.
set -euo pipefail
[[ "${GITHUB_REPOSITORY:-}" == "audreymendomo23-netizen/NAXA" ]]
[[ "${GITHUB_REF:-}" == "refs/heads/main" ]]
[[ "${GITHUB_EVENT_NAME:-}" == "push" || "${GITHUB_EVENT_NAME:-}" == "workflow_dispatch" ]]
[[ "$(gh api "repos/$GITHUB_REPOSITORY" --jq .private)" == true ]] || { echo "::error::Archive interne interdite sur un dépôt public"; exit 1; }
base="repos/$GITHUB_REPOSITORY/releases"
archive_body="Archive technique privée, NON distribuable en production. SHA: $GITHUB_SHA; run: $GITHUB_RUN_ID. Les APK debug ciblent exclusivement Replay."
# Keep draft tag resolution on the default branch. The build SHA is bound in
# the private draft metadata and verified again before each binary upload.
mode="$1"; shift
if [[ "$mode" == prepare ]]; then
  scope="$1"
  [[ "$scope" == android-main || "$scope" == android-emulator || "$scope" == android-payment || "$scope" == support || "$scope" == probe ]]
  tag="naxa-internal-$scope-$GITHUB_RUN_ID-$GITHUB_RUN_ATTEMPT"
  release="$(gh api --method POST "$base" -f tag_name="$tag" -f target_commitish=main -f name="NAXA internal $scope $GITHUB_RUN_ID/$GITHUB_RUN_ATTEMPT" -F draft=true -F prerelease=true -f body="$archive_body")"
  id="$(jq -er --arg tag "$tag" --arg body "$archive_body" 'select(.draft == true and .tag_name == $tag and .target_commitish == "main" and .body == $body) | .id' <<<"$release")"
  echo "release_id=$id" >> "$GITHUB_OUTPUT"
  echo "Archive interne privée: $(jq -r .html_url <<<"$release")"
elif [[ "$mode" == upload ]]; then
  id="$1"; name="$2"; file="$3"
  [[ "$id" =~ ^[0-9]+$ && "$name" =~ ^naxa-[a-zA-Z0-9.-]+$ && -s "$file" ]]
  case "$name" in
    naxa-main-debug.apk|naxa-payment-*-debug.apk|naxa-android-instrumentation.tar.gz|naxa-support-instrumentation.tar.gz|naxa-storage-probe.txt) ;;
    *) echo "::error::Type de fichier non autorisé"; exit 1 ;;
  esac
  release="$(gh api "$base/$id")"
  jq -e --arg body "$archive_body" --arg run "-$GITHUB_RUN_ID-$GITHUB_RUN_ATTEMPT" 'select(.draft == true and .target_commitish == "main" and .body == $body and (.tag_name | endswith($run)))' <<<"$release" >/dev/null
  digest="sha256:$(sha256sum "$file" | cut -d' ' -f1)"
  bytes="$(stat -c '%s' "$file")"
  asset="$(gh api --method POST "https://uploads.github.com/$base/$id/assets?name=$name" -H 'Content-Type: application/octet-stream' --input "$file")"
  aid="$(jq -er --arg name "$name" --argjson bytes "$bytes" 'select(.name == $name and .state == "uploaded" and .size == $bytes) | .id' <<<"$asset")"
  verified="$(gh api "$base/assets/$aid")"
  if [[ "$(jq -r '.digest // empty' <<<"$verified")" != "$digest" ]]; then
    tmp="$(mktemp)"
    trap 'rm -f "$tmp"' EXIT
    gh api "$base/assets/$aid" -H 'Accept: application/octet-stream' > "$tmp"
    [[ "sha256:$(sha256sum "$tmp" | cut -d' ' -f1)" == "$digest" ]] || { echo "::error::Empreinte de l’archive différente"; exit 1; }
  fi
  echo "NAXA_PRIVATE_ASSET_VERIFIED name=$name bytes=$bytes digest=$digest asset=$aid release=$id"
  printf '\n- Archive privée vérifiée : %s (%s octets), %s — %s\n' "$name" "$bytes" "$digest" "$(jq -r .html_url <<<"$release")" >> "$GITHUB_STEP_SUMMARY"
else
  exit 2
fi
