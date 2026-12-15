#!/usr/bin/env bash
# Build the website and put it live: a new release folder on the server, then the
# "current" link swings over in one step (no half-uploaded site). Keeps the last 5.
# Usage (from the repo): server/deploy/deploy-web.sh [ssh-host]   (default: mango)
set -euo pipefail
HOST="${1:-mango}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
REL="$(date -u +%Y%m%d-%H%M%S)"

cd "$ROOT/web"
npm run release
npm run stats
npx astro build

rsync -a --delete --chmod=D0750,F0640 dist/ "$HOST:/srv/mangoclient/web/releases/$REL/"
ssh "$HOST" "set -e
  chown -R mangoclient:mangoclient /srv/mangoclient/web/releases/$REL
  ln -sfn releases/$REL /srv/mangoclient/web/current.new && mv -T /srv/mangoclient/web/current.new /srv/mangoclient/web/current
  ls -1dt /srv/mangoclient/web/releases/* | tail -n +6 | xargs -r rm -rf
  echo live: \$(readlink /srv/mangoclient/web/current)"
