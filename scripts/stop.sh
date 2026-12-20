#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."

env_file="${1:-.env.local}"
source "$env_file"
"$GLASSFISH_HOME/bin/asadmin" stop-domain \
    --domaindir "${GLASSFISH_DOMAINS_DIR:-$GLASSFISH_HOME/domains}" "${GLASSFISH_DOMAIN:-domain1}"
docker-compose --env-file "$env_file" --profile storage stop garage db
