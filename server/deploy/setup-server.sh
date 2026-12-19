#!/usr/bin/env bash
# One-time move of MangoClient on the server to its own system user "mangoclient".
# Run as root on the server: bash setup-server.sh
#   - creates the user (no login shell) and /srv/mangoclient/{bin,web}
#   - moves the backend's data from /var/lib/private/mango-presence to /var/lib/mangoclient
#   - writes /etc/mangoclient/mangoclient.env from the old env file; MANGO_ADMIN_PASSWORD becomes the start password of the
#     first panel login (ADMIN_LOGIN, default "admin"), which must set its own password and 2FA on first use
#   - replaces the systemd unit (User=mangoclient instead of DynamicUser) and points Caddy's mangoclient.com at /srv/mangoclient/web/current
# Safe to run twice. Leaves /var/www/mangoclient and the old data in place as a backup.
set -euo pipefail

ADMIN_LOGIN="${ADMIN_LOGIN:-admin}"
STAFF="${STAFF:-}"   # in-game ranks set once, e.g. engineer:<uuid>
INTERN_DOMAIN="${INTERN_DOMAIN:-intern.mangoclient.com}"

say() { printf '\n== %s\n' "$*"; }

say "user"
if ! id mangoclient >/dev/null 2>&1; then
  useradd --system --home-dir /srv/mangoclient --shell /usr/sbin/nologin --user-group mangoclient
fi
install -d -o mangoclient -g mangoclient -m 0755 /srv/mangoclient /srv/mangoclient/bin /srv/mangoclient/web /srv/mangoclient/web/releases
# Caddy reads the website: group caddy may read, nobody else writes.
usermod -aG mangoclient caddy

say "data"
OLD=/var/lib/private/mango-presence
NEW=/var/lib/mangoclient
if [ ! -d "$NEW" ]; then
  install -d -o mangoclient -g mangoclient -m 0750 "$NEW"
  if [ -d "$OLD" ]; then
    cp -a "$OLD"/. "$NEW"/
    chown -R mangoclient:mangoclient "$NEW"
    echo "copied $OLD -> $NEW (old copy kept)"
  fi
fi

say "env"
install -d -o root -g mangoclient -m 0750 /etc/mangoclient
ENV=/etc/mangoclient/mangoclient.env
if [ ! -f "$ENV" ]; then
  DOMAIN=$(grep -E '^MANGO_DOMAIN=' /etc/mango-presence.env | cut -d= -f2- || true)
  {
    echo "MANGO_DOMAIN=${DOMAIN:-stats.mangoclient.com}"
    echo "MANGO_INTERN_DOMAIN=$INTERN_DOMAIN"
    echo "MANGO_API_DOMAIN=api.mangoclient.com"
    echo "MANGO_ADMIN_LOGIN=$ADMIN_LOGIN"
    grep -E '^MANGO_ADMIN_PASSWORD=' /etc/mango-presence.env || true
    if [ -n "$STAFF" ]; then echo "MANGO_STAFF=$STAFF"; fi
  } > "$ENV"
  chown root:mangoclient "$ENV"
  chmod 0640 "$ENV"
fi
echo "variables in $ENV:"; cut -d= -f1 "$ENV"

say "binary"
if [ ! -x /srv/mangoclient/bin/mango-presence ] && [ -x /usr/local/bin/mango-presence ]; then
  install -o root -g root -m 0755 /usr/local/bin/mango-presence /srv/mangoclient/bin/mango-presence
fi

say "systemd"
cat > /etc/systemd/system/mangoclient.service <<'UNIT'
[Unit]
Description=MangoClient backend (presence API, team panel)
After=network-online.target
Wants=network-online.target

[Service]
ExecStart=/srv/mangoclient/bin/mango-presence
User=mangoclient
Group=mangoclient
Restart=always
RestartSec=2
StateDirectory=mangoclient
StateDirectoryMode=0750
EnvironmentFile=/etc/mangoclient/mangoclient.env
AmbientCapabilities=CAP_NET_BIND_SERVICE
CapabilityBoundingSet=CAP_NET_BIND_SERVICE
NoNewPrivileges=yes
ProtectSystem=strict
ProtectHome=yes
PrivateTmp=yes
PrivateDevices=yes
ProtectKernelTunables=yes
ProtectKernelModules=yes
ProtectControlGroups=yes
RestrictSUIDSGID=yes
LockPersonality=yes
RestrictNamespaces=yes
SystemCallArchitectures=native
UMask=0077
MemoryMax=512M

[Install]
WantedBy=multi-user.target
UNIT
systemctl daemon-reload

say "geoip (monthly country database for the panel's new-country check)"
install -o root -g root -m 0755 "$(dirname "$0")/geoip-update.sh" /srv/mangoclient/bin/geoip-update.sh
cat > /etc/systemd/system/mangoclient-geoip.service <<'UNIT'
[Unit]
Description=MangoClient: update the DB-IP country database
After=network-online.target
Wants=network-online.target
[Service]
Type=oneshot
ExecStart=/srv/mangoclient/bin/geoip-update.sh
UNIT
cat > /etc/systemd/system/mangoclient-geoip.timer <<'UNIT'
[Unit]
Description=MangoClient: update the DB-IP country database monthly
[Timer]
OnCalendar=*-*-03 04:00:00
RandomizedDelaySec=2h
Persistent=true
[Install]
WantedBy=timers.target
UNIT
systemctl daemon-reload
systemctl enable --now mangoclient-geoip.timer
[ -f /var/lib/mangoclient/dbip-country-lite.mmdb ] || /srv/mangoclient/bin/geoip-update.sh || echo "geoip: first download failed, the check stays off until it works"

say "caddy"
CF=/etc/caddy/mangoclient.caddy
if grep -q 'root \* /var/www/mangoclient' "$CF"; then
  cp -a "$CF" "$CF.bak-$(date +%Y%m%d%H%M%S)"
  sed -i 's#root \* /var/www/mangoclient#root * /srv/mangoclient/web/current#' "$CF"
fi
caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile >/dev/null && echo "Caddyfile ok"

echo
echo "Ready. Not yet switched over. To switch:"
echo "  1. deploy the website (deploy-web.sh) so /srv/mangoclient/web/current exists, then: systemctl reload caddy"
echo "  2. deploy the backend (deploy-server.sh), then:"
echo "     systemctl disable --now mango-presence && systemctl enable --now mangoclient"
