#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."

sql_file="${1:?Pass a SQL file}"
source "${2:-.env.local}"

PGPASSWORD="${DB_PASSWORD:-}" exec psql -X --no-password --set=ON_ERROR_STOP=1 \
    --host "${DB_HOST:?Set DB_HOST}" --port "${DB_PORT:?Set DB_PORT}" \
    --username "${DB_USER:?Set DB_USER}" --dbname "${DB_NAME:?Set DB_NAME}" \
    --file "$sql_file"
