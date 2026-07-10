#!/bin/sh
set -eu

if ! command -v op >/dev/null 2>&1; then
  printf '%s\n' "1Password CLI is required" >&2
  exit 127
fi

if [ "$#" -eq 0 ]; then
  printf '%s\n' "usage: $0 command [args...]" >&2
  exit 64
fi

exec op run --env-file="${FORGE_ENV_FILE:-.env}" -- "$@"
