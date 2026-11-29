#!/bin/bash
# NOW TV kanali icin imzali HLS URL'sini nowtv.com.tr'den cekip
# Kodi pvr.iptvsimple playlist'ini (kanallar.m3u) TV uzerinde gunceller.
# Token ~4 saatlik oldugu icin 2 saatte bir calistirilmali.
set -uo pipefail

TV="${TV:-192.168.0.199:5555}"
M3U="/sdcard/Android/data/org.xbmc.kodi/files/.kodi/userdata/addon_data/pvr.iptvsimple/kanallar.m3u"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

URL="$(curl -sL --max-time 20 'https://www.nowtv.com.tr/canli-yayin' \
    -A 'Mozilla/5.0' \
    | grep -oE 'https://nowtv\.daioncdn\.net[^"'"'"' <>)]*' | head -1)"

if [ -z "$URL" ]; then
    echo "$(date '+%F %T') stream URL alinamadi" >&2
    exit 1
fi

adb connect "$TV" >/dev/null 2>&1
adb -s "$TV" shell "cat '$M3U'" > "$WORK/kanallar.m3u" 2>/dev/null
if [ ! -s "$WORK/kanallar.m3u" ]; then
    echo "$(date '+%F %T') TV'den playlist alinamadi" >&2
    exit 1
fi

URL="$URL" python3 - "$WORK/kanallar.m3u" "$WORK/kanallar-new.m3u" <<'PY'
import os, sys
url = os.environ['URL']
lines = open(sys.argv[1]).read().splitlines()
out = [url if 'nowtv' in l and l.strip().startswith('http') else l for l in lines]
open(sys.argv[2], 'w').write('\n'.join(out) + '\n')
PY

adb -s "$TV" push "$WORK/kanallar-new.m3u" "$M3U" >/dev/null 2>&1 \
    && echo "$(date '+%F %T') NOW TV URL guncellendi" \
    || { echo "$(date '+%F %T') push basarisiz" >&2; exit 1; }
