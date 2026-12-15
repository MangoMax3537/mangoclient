#!/usr/bin/env bash
# Build the backend for the server (linux/amd64, no cgo), test it, upload it and
# restart the service. The old binary stays as mango-presence.prev for a rollback:
#   ssh mango 'mv /srv/mangoclient/bin/mango-presence.prev /srv/mangoclient/bin/mango-presence && systemctl restart mangoclient'
# Usage (from the repo): server/deploy/deploy-server.sh [ssh-host]   (default: mango)
set -euo pipefail
HOST="${1:-mango}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

cd "$ROOT/server"
go vet ./...
go test ./...
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o "$OUT/mango-presence" .

scp -q "$OUT/mango-presence" "$HOST:/srv/mangoclient/bin/mango-presence.new"
ssh "$HOST" "set -e
  cd /srv/mangoclient/bin
  chown root:root mango-presence.new && chmod 0755 mango-presence.new
  [ -f mango-presence ] && cp -a mango-presence mango-presence.prev
  mv mango-presence.new mango-presence
  systemctl restart mangoclient
  sleep 2
  systemctl is-active mangoclient
  journalctl -u mangoclient -n 15 --no-pager"
