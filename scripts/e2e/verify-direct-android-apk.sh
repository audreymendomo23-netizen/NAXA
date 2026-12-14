#!/usr/bin/env bash
# Verify a direct-distribution APK against the known app certificate and previous version.
set -euo pipefail
apk="$1"
expected_cert="$2"
previous="$3"
expected_code="$4"
expected_name="$5"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
tools="$sdk/build-tools/35.0.0"
[[ "$expected_cert" =~ ^[A-Fa-f0-9]{64}$ ]]
[[ "$previous" =~ ^[0-9]+$ && "$expected_code" =~ ^[1-9][0-9]*$ ]]
(( expected_code > previous && expected_code <= 2100000000 ))
test -s "$apk"
size="$(wc -c < "$apk")"
(( size >= 1024 && size <= 250*1024*1024 ))
report="$("$tools/apksigner" verify --verbose --print-certs "$apk")"
grep -Eq 'Verified using v2 scheme .*: true|Verified using v3 scheme .*: true' <<<"$report"
mapfile -t certs < <(sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p' <<<"$report")
test "${#certs[@]}" = 1
test "${certs[0],,}" = "${expected_cert,,}"
badging="$("$tools/aapt" dump badging "$apk")"
package_line="$(grep '^package: ' <<<"$badging")"
[[ "$package_line" == "package: name='cm.naxa.app' versionCode='$expected_code' versionName='$expected_name'"* ]]
if grep -q '^application-debuggable' <<<"$badging"; then
  echo 'Debug APK is not a direct distribution release.' >&2
  exit 1
fi
digest="$(sha256sum "$apk" | cut -d' ' -f1)"
echo "APK_PACKAGE_VERSION_CERTIFICATE_PASS code=$expected_code version=$expected_name size=$size sha256=$digest"
