#!/usr/bin/env bash
set -euo pipefail

if [ "${1:-}" != "mongod" ]; then
    exec /usr/local/bin/docker-entrypoint.sh "$@"
fi

# Private internal member key, not a user password; retained with the local data.
key_file="/data/db/.content-replica-set-key"
if [ ! -s "$key_file" ]; then
    umask 077
    temporary_key="$(mktemp /data/db/.content-replica-key.XXXXXXXX)"
    head -c 512 /dev/urandom | base64 > "$temporary_key"
    chown mongodb:mongodb "$temporary_key"
    chmod 400 "$temporary_key"
    mv "$temporary_key" "$key_file"
fi
chown mongodb:mongodb "$key_file"
chmod 400 "$key_file"

exec /usr/local/bin/docker-entrypoint.sh "$@" \
    --replSet content-replica-set --keyFile "$key_file"
