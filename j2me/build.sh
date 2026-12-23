#!/bin/bash
# Compiles the phone's Java library and puts it, with the Java machine
# (jvm.js) and the phone around it (phone.js), into the OS page. Needs a JDK that still knows -source 8.
set -e
cd "$(dirname "$0")"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
mkdir "$T/empty" "$T/out"
javac -nowarn -source 8 -target 8 -g:none -bootclasspath "$T/empty" -extdirs "" \
  -d "$T/out" $(find src -name '*.java') 2> "$T/log" || { cat "$T/log"; exit 1; }
[ -n "$1" ] && cp -r "$T/out/." "$1"   # for compiling test apps against it
python3 - "$T/out" <<'P'
import base64, os, re, sys, zlib
root, page = sys.argv[1], '../app/src/main/assets/quant-os.html'
blob = b''
for d, dirs, files in os.walk(root):
    dirs.sort()
    for f in sorted(files):
        data = open(os.path.join(d, f), 'rb').read()
        blob += len(data).to_bytes(4, 'big') + data
c = zlib.compressobj(9, zlib.DEFLATED, -15)
lib = base64.b64encode(c.compress(blob) + c.flush()).decode()
js = open('jvm.js').read() + open('phone.js').read()
assert js.count('@LIBRARY@') == 1 and '</script' not in js
s = open(page).read()
a, b = '<!-- j2me:begin (made by j2me/build.sh) -->\n', '<!-- j2me:end -->\n'
i, j = s.index(a) + len(a), s.index(b)
s = s[:i] + '<script>\n' + js.replace('@LIBRARY@', lib) + '</script>\n' + s[j:]
open(page, 'w').write(s)
print('library', len(blob), 'bytes, packed', len(lib))
P
