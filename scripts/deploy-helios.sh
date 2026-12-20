#!/usr/bin/env bash

set -e
cd "$(dirname "$0")/.."

export JAVA_HOME="${HELIOS_JAVA_HOME:-/usr/local/openjdk17}"
if [[ ! -x "$JAVA_HOME/bin/java" ]]; then
    printf 'JDK not found: %s/bin/java\n' "$JAVA_HOME" >&2
    exit 1
fi
export AS_JAVA="$JAVA_HOME"
export PATH="$JAVA_HOME/bin:$PATH"
export _JAVA_OPTIONS="${_JAVA_OPTIONS:--Xmx512m -XX:MaxMetaspaceSize=256m -XX:ActiveProcessorCount=2}"
export GLASSFISH_DOMAIN="${GLASSFISH_DOMAIN:-lab3}"
export AS_ADMIN_PORT="${AS_ADMIN_PORT:-24048}"
export SKIP_BUILD="${SKIP_BUILD:-1}"
exec ./scripts/deploy-glassfish.sh "${1:-.env.prod}"
