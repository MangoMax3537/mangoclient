#!/usr/bin/env bash
# Monthly: fetch DB-IP's free "IP to Country Lite" (CC BY 4.0) into the backend's state directory.
# The backend notices the new file within an hour and loads it; a failed download keeps the old file.
set -euo pipefail
DEST=/var/lib/mangoclient/dbip-country-lite.mmdb
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
for month in "$(date -u +%Y-%m)" "$(date -u -d 'last month' +%Y-%m)"; do
  if curl -sfL -m 300 -o "$TMP/db.gz" "https://download.db-ip.com/free/dbip-country-lite-$month.mmdb.gz"; then
    gunzip -c "$TMP/db.gz" > "$TMP/db.mmdb"
    # a sane file is several MB; anything tiny is an error page
    [ "$(stat -c %s "$TMP/db.mmdb")" -gt 1000000 ] || { echo "download too small"; exit 1; }
    install -o mangoclient -g mangoclient -m 0640 "$TMP/db.mmdb" "$DEST.new"
    mv -f "$DEST.new" "$DEST"
    echo "geoip: $month installed"
    exit 0
  fi
done
echo "geoip: no download"; exit 1
