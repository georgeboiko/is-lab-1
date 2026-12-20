#!/usr/bin/env bash
set -euo pipefail

port=${1:-8080}
if (( $# > 1 )) || [[ ! $port =~ ^[0-9]{1,5}$ ]] || (( 10#$port < 1 || 10#$port > 65535 )); then
    printf 'Usage: %s [port from 1 to 65535]\n' "$0" >&2
    exit 2
fi

if ! command -v jmeter >/dev/null 2>&1; then
    printf 'JMeter is not available on PATH.\n' >&2
    exit 127
fi

cd "$(dirname "$0")/.."
results_dir="$PWD/build/jmeter"
mkdir -p "$results_dir"
run_dir=$(mktemp -d "$results_dir/lr3-$(date +%Y%m%d-%H%M%S)-XXXXXX")

jmeter -n -t tests/jmeter/transactions-standard.jmx \
    -Jhost=127.0.0.1 "-Jport=$port" -Jbase_path=/lab1/api \
    -Jusers=4 -Jiterations=2 -Jrace_users=4 -Jrace_iterations=3 \
    -l "$run_dir/results.jtl" -e -o "$run_dir/html"

printf 'JMeter results written to %s\n' "$run_dir"
