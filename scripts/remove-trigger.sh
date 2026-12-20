#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."

exec ./scripts/run-sql.sh migrations/drop-trigger.sql "${1:-.env.local}"
