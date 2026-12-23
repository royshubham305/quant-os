#!/bin/bash
# Fetches EasyList and EasyPrivacy and packs what Filters.java understands into
# app/src/main/assets/blocklist.txt. Run it before a release for fresh lists.
set -e
cd "$(dirname "$0")"
OUT=../app/src/main/assets/blocklist.txt
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
for f in easylist easyprivacy; do
  curl -fsSL -m 60 -o "$T/$f.txt" "https://raw.githubusercontent.com/uBlockOrigin/uAssetsCDN/main/thirdparties/$f.txt"
  [ "$(wc -l < "$T/$f.txt")" -gt 20000 ] || { echo "$f looks cut off"; exit 1; }
done
python3 -I - "$T/easylist.txt" "$T/easyprivacy.txt" > "$T/out" <<'P'
import re, sys
skip = re.compile(r'#\?#|#\$#|#%#|##\^|##\+js|:-abp-|:has-text|:upward|:xpath|:matches-|:style\(|:remove'
                  r'|\$(.*,)?(redirect|redirect-rule|rewrite|csp|removeparam|badfilter|method|permissions|replace)\b')
print('! EasyList and EasyPrivacy, https://easylist.to/')
print('! (c) The EasyList authors. Dual licence: GPL-3.0-or-later or CC BY-SA 3.0-or-later.')
print('! Shortened by adblock/update.sh: rules Quant OS cannot use are left out.')
seen = set()
for name in sys.argv[1:]:
    for line in open(name, encoding='utf-8'):
        line = line.strip()
        if re.match(r'! (Last modified|Title):', line): print(line)
        if not line or line[0] in '![' or line in seen or skip.search(line): continue
        if re.search(r'\$popup(,third-party|,domain=[^,]*)?$', line): continue
        seen.add(line)
        print(line)
P
mv "$T/out" "$OUT"
wc -lc "$OUT"
