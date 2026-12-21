#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
if [[ ${1:-} == --existing && ! -e .env.local && -t 0 ]]; then
  if [[ -z ${EB_DB_PASSWORD:-} ]]; then
    read -rs -p 'Original database password: ' EB_DB_PASSWORD
    echo
  fi
  if [[ -z ${EB_IDENTITY_KEY:-} ]]; then
    read -rs -p 'Original EB_IDENTITY_KEY (Base64): ' EB_IDENTITY_KEY
    echo
  fi
  export EB_DB_PASSWORD EB_IDENTITY_KEY
fi
exec node infra/local-config.mjs "$@"
