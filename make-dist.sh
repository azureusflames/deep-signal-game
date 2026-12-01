#!/usr/bin/env bash
# Builds a folder (and zip) you can send to a tester: distribute/DeepSignal/ and distribute/DeepSignal-test-<date>.zip
#
# Contents: DeepSignal.jar, launchers for Linux/macOS/Windows, fresh starter mission files,
# the documented API source, and a tester README. Never included: reference solutions,
# your saves, your own player code.
set -euo pipefail
cd "$(dirname "$0")"

command -v javac >/dev/null && command -v jar >/dev/null || { echo "Needs a JDK (javac and jar)."; exit 1; }

OUT=distribute
NAME=DeepSignal
DIR="$OUT/$NAME"
STAMP=$(date +%Y-%m-%d)
VERSION=$(git describe --always --dirty 2>/dev/null || echo unknown)

rm -rf "$DIR" "$OUT/classes"
mkdir -p "$DIR" "$OUT/classes"

echo "Compiling..."
javac -encoding UTF-8 --release 17 -d "$OUT/classes" $(find src -name '*.java')

echo "Packaging DeepSignal.jar..."
jar --create --file "$DIR/DeepSignal.jar" --main-class deepsignal.Main -C "$OUT/classes" .
rm -rf "$OUT/classes"

cp packaging/play.sh packaging/play.command "$DIR/"
chmod +x "$DIR/play.sh" "$DIR/play.command"
sed 's/$/\r/' packaging/play.bat > "$DIR/play.bat"          # Windows wants CRLF line endings
cp packaging/README.txt "$DIR/README.txt"

mkdir -p "$DIR/player"
cp -r starter/. "$DIR/player/"                              # fresh mission files, not yours
mkdir -p "$DIR/api-reference"
cp src/deepsignal/api/*.java "$DIR/api-reference/"

cat > "$DIR/VERSION.txt" <<EOF
Deep Signal test build
Built:   $STAMP
Version: $VERSION
Needs:   Java JDK 17 or newer
EOF

# sanity: nothing that shouldn't ship
if find "$DIR" -name 'Ref*.java' | grep -q . || [ -d "$DIR/saves" ] || [ -d "$DIR/dev" ]; then
  echo "Refusing to package: spoilers or saves found in $DIR"; exit 1
fi

ZIP="$OUT/$NAME-test-$STAMP.zip"
rm -f "$ZIP"
python3 - "$OUT" "$NAME" "$ZIP" <<'PY'
import os, stat, sys, zipfile
out, name, zpath = sys.argv[1:4]
with zipfile.ZipFile(zpath, "w", zipfile.ZIP_DEFLATED) as z:
    for root, _, files in os.walk(os.path.join(out, name)):
        for f in sorted(files):
            full = os.path.join(root, f)
            arc = os.path.relpath(full, out)
            info = zipfile.ZipInfo.from_file(full, arc)
            mode = os.stat(full).st_mode
            info.external_attr = (stat.S_IMODE(mode) | stat.S_IFREG) << 16   # keep the launchers executable
            info.compress_type = zipfile.ZIP_DEFLATED
            with open(full, "rb") as fh:
                z.writestr(info, fh.read())
PY

echo
echo "Done:"
echo "  folder: $DIR"
echo "  zip:    $ZIP ($(du -h "$ZIP" | cut -f1))"
