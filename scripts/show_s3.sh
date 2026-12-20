#!/usr/bin/env bash
set -eo pipefail

if (( $# > 1 )); then
    printf 'Usage: %s [env-file]\n' "$0" >&2
    exit 2
fi

env_file=${1:-"$(dirname "$0")/../.env.local"}
if [[ $env_file != /* ]]; then
    env_file="$PWD/$env_file"
fi
if [[ -f $env_file ]]; then
    source "$env_file"
elif (( $# == 1 )); then
    printf 'S3 environment file not found: %s\n' "$env_file" >&2
    exit 2
fi

aws_command=(aws)
if [[ -n ${S3_ACCESS_KEY:-} || -n ${S3_SECRET_KEY:-} ]]; then
    if [[ -z ${S3_ACCESS_KEY:-} || -z ${S3_SECRET_KEY:-} ]]; then
        printf 'Set both S3_ACCESS_KEY and S3_SECRET_KEY.\n' >&2
        exit 2
    fi
    aws_command=(env "AWS_ACCESS_KEY_ID=$S3_ACCESS_KEY" "AWS_SECRET_ACCESS_KEY=$S3_SECRET_KEY" aws)
fi

"${aws_command[@]}" --endpoint-url "${S3_ENDPOINT:-http://127.0.0.1:3900}" \
    --region "${S3_REGION:-garage}" \
    s3 ls "s3://${S3_BUCKET:-ticket-imports}/" --recursive \
    | sort -r | sed -n '1,10p'
