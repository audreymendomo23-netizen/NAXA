#!/usr/bin/env bash
# Only for ephemeral, isolated NAXA CI runners. Same digest as run 49894017072.
set -euo pipefail
if docker pull postgres:17; then
  exit 0
fi

digest=sha256:2c8b5bd9fc09bfde001dd6a6f7cd19294a20be098d555b64c945a1de8a233a49
for repository in mirror.gcr.io/library/postgres public.ecr.aws/docker/library/postgres; do
  ref="$repository@$digest"
  if docker pull "$ref"; then
    docker tag "$ref" postgres:17
    echo "PostgreSQL 17 restored from $repository at $digest"
    exit 0
  fi
done
echo "PostgreSQL 17 unavailable for the disposable lab" >&2
exit 1
