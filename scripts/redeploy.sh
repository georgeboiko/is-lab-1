#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."
source "${1:-.env.local}"

war=build/libs/lab1.war
if [[ ! -f "$war" ]]; then
    echo 'Missing build/libs/lab1.war. Run ./gradlew war first.' >&2
    exit 1
fi

"$GLASSFISH_HOME/bin/asadmin" --port "${AS_ADMIN_PORT:-4848}" \
    deploy --force=true --name lab1 --contextroot /lab1 "$war"
