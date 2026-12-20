#!/usr/bin/env bash

set -e -o pipefail
cd "$(dirname "$0")/.."

action="${1:-}"
case "$action" in
    on) level=INFO ;;
    off) level=WARNING ;;
    tail) ;;
    *) printf 'Usage: %s {on|off|tail} [env-file]\n' "$0" >&2; exit 2 ;;
esac

source "${2:-.env.local}"
if [[ "$action" == tail ]]; then
    domains_dir="${GLASSFISH_DOMAINS_DIR:-$GLASSFISH_HOME/domains}"
    log="$domains_dir/${GLASSFISH_DOMAIN:-domain1}/logs/server.log"
    tail -n 0 -F "$log" | awk '/L2 cache / { print; fflush() }'
else
    logger=itmo.is.lab1.persistence.cache.statistics
    "$GLASSFISH_HOME/bin/asadmin" --port "${AS_ADMIN_PORT:-4848}" set-log-levels "$logger=$level"
fi
