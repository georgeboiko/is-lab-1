#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."

set -a
source "${1:-.env.prod}"
set +a

garage_bin="${GARAGE_BIN:-$HOME/.local/garage-freebsd14-amd64/garage}"
garage_config="${GARAGE_CONFIG:-$PWD/garage.helios.toml}"
if [[ ! -x "$garage_bin" || ! -r "$garage_config" ]]; then
    printf 'Check the Garage binary and configuration: %s %s\n' "$garage_bin" "$garage_config" >&2
    exit 1
fi

export GARAGE_DEFAULT_ACCESS_KEY="${S3_ACCESS_KEY:?Set S3_ACCESS_KEY}"
export GARAGE_DEFAULT_SECRET_KEY="${S3_SECRET_KEY:?Set S3_SECRET_KEY}"
export GARAGE_DEFAULT_BUCKET="${S3_BUCKET:-ticket-imports}"
exec "$garage_bin" -c "$garage_config" server --single-node --default-bucket
