#!/usr/bin/env bash
# The regular tests and Lite's own, on the Java that goes into Lite (after build/adapt.mjs), on a PC.
# LITE_WORK=folder keeps the compiled tests there, to run them on Android 4.4 too (on-android.sh).
set -euo pipefail
unset PING_TRIAL # a trial version never passes updates on, and the regular tests check that they do pass
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="${LITE_WORK:-$(mktemp -d)}"
JSON="${JSON_JAVA_DIR:-$WORK/json-java}"
mkdir -p "$WORK/out"
[ -d "$JSON/src/main/java/org/json" ] || git clone -q --depth 1 https://github.com/stleary/JSON-java.git "$JSON"
node "$ROOT/lite/build/adapt.mjs" "$WORK/java"
J="$WORK/java/com/luachsport/ping"
SRC=()
for c in U Keys Net Env Keep PicFiles Store Chunks Outbox Sync Node Pace Approach Backup Trial Reads Frozen Info Premium Accounts BackupFile Style AdRecord Turns Gcm; do SRC+=("$J/$c.java"); done
[ -f "$J/UpdateFiles.java" ] && SRC+=("$J/UpdateFiles.java") || SRC+=("$ROOT/android-native/UpdateFiles.java")
mkdir -p "$WORK/json" "$WORK/tests"
for t in "$ROOT"/tests/java/*.java; do
  sed -e '/^import java.nio.file.Files;/d' -e 's/java\.nio\.file\.Files\./OldFiles./g; s/\([^A-Za-z]\)Files\.create/\1OldFiles.create/g; s/\(createTempDirectory("[a-z-]*")\)\.toFile()/\1/g; s/\.toPath()//g' "$t" > "$WORK/tests/$(basename "$t")"
done
javac -encoding UTF-8 -nowarn -Xlint:-options -source 8 -target 8 -d "$WORK/json" $(find "$JSON/src/main/java/org/json" -name '*.java') 2>&1 | grep -v '^Note:' || true
javac -encoding UTF-8 -nowarn -Xlint:-options -source 8 -target 8 -cp "$WORK/json" -d "$WORK/out" "${SRC[@]}" "$WORK"/tests/*.java "$ROOT"/lite/tests/*.java 2>&1 | grep -v '^Note:' || true
run() { java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$WORK/out:$WORK/json" "com.luachsport.ping.$1"; }
run LiteTests
run PingTests
