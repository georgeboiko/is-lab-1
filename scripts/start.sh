#!/usr/bin/env bash

set -e -o pipefail
cd "$(dirname "$0")/.."

unset DOCKER_DEFAULT_PLATFORM
compose=(docker-compose --env-file "${1:-.env.local}" --profile storage)
"${compose[@]}" up -d --wait db garage

cat migrations/schema.sql migrations/functions.sql | "${compose[@]}" exec -T db sh -c '
    attempt=0
    until pg_isready -q -h 127.0.0.1; do
        attempt=$((attempt + 1))
        if [ "$attempt" -ge 30 ]; then
            echo "PostgreSQL is not ready" >&2
            exit 1
        fi
        sleep 1
    done
    exec psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"
'
