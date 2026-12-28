#!/usr/bin/env bash
# Runs chosen test sections in the development game, in a fresh flat world:
#   tools/quick_test.sh menu,phone
# Results: build/run/clientGameTest/aqua-test-only.txt, screenshots in build/run/clientGameTest/screenshots/.
# Several checkouts can call this at once: builds take turns and at most AQUA_GAMES games run together.
set -uo pipefail
cd "$(dirname "$0")/.."
export AQUA_TEST_ONLY="${1:?section names}" ALSOFT_DRIVERS=null LP_NUM_THREADS="${LP_NUM_THREADS:-2}"
# The development container's Chromium, for pages in game (Chromium refuses to run as root with its sandbox on).
[ -x /opt/pw-browsers/chromium ] && [ "$(id -u)" = 0 ] && export AQUA_BROWSER="${AQUA_BROWSER:-/opt/pw-browsers/chromium}" AQUA_BROWSER_TEST_ARGS="${AQUA_BROWSER_TEST_ARGS:---no-sandbox --use-fake-device-for-media-stream --use-fake-ui-for-media-stream}"
LOCKS="${AQUA_LOCKS:-/tmp/aqua-locks}"; mkdir -p "$LOCKS"
DIR=build/run/clientGameTest
mkdir -p "$DIR/config/aqua/music" build/test-fixtures
[ -d build/test-fixtures/music ] || ./tools/make_test_music.sh build/test-fixtures/music >/dev/null
cp -n build/test-fixtures/music/* "$DIR/config/aqua/music/" 2>/dev/null
mkdir -p build; exec 7>build/quick-test.lock; flock -n 7 || { echo "A game test is already running in this checkout"; exit 1; }
build() { ( flock 9; ./gradlew gametestClasses generateDLIConfig configureClientLaunch --console=plain -q 2>&1 | grep -v "^Picked up\|^Note" ; exit "${PIPESTATUS[0]}" ) 9>"$LOCKS/build" || { echo "BUILD FAILED"; exit 1; }; }
build
rm -rf "$DIR/options.txt" "$DIR/screenshots" "$DIR/saves" "$DIR/aqua-test-only.txt" "$DIR/aqua-test-phase2" "$DIR/config/aqua/profiles" "$DIR/config/aqua/social" "$DIR/config/aqua/aqua.json"
printf "renderDistance:5\nsimulationDistance:5\nmaxFps:30\nonboardAccessibility:false\n" > "$DIR/options.txt"
run() { timeout "${AQUA_TIMEOUT:-600}" xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew runClientGameTest --no-daemon --console=plain -Dorg.gradle.jvmargs=-Xmx768m > build/quick-test.log 2>&1; }
got=""
# First come, first served: a ticket per waiting run, named by time and process.
# AQUA_FIRST=1 goes to the front of the queue.
TICKET="$LOCKS/ticket.${AQUA_FIRST:+0}$(date +%s%N).$$"; : > "$TICKET"; trap 'rm -f "$TICKET"' EXIT
first() {
  local t; for t in "$LOCKS"/ticket.*; do
    [ "$t" = "$TICKET" ] && return 0
    kill -0 "${t##*.}" 2>/dev/null && return 1 || rm -f "$t"
  done
}
while [ -z "$got" ]; do
  first || { sleep 2; continue; }
  for i in $(seq 1 "${AQUA_GAMES:-2}"); do
    exec 8>"$LOCKS/game$i"
    if flock -n 8; then got=$i; break; fi
  done
  [ -n "$got" ] || sleep 2
done
rm -f "$TICKET"
build # the code may have changed while this run waited
run; code=$?
# Fabric's test tool ends the game when the computer stalls for ten seconds while the world loads: not a result.
for again in 1 2; do
  [ $code -ne 0 ] && grep -q "Network synchronizer in invalid state" build/quick-test.log && ! grep -q "AquaTest\] FAIL" build/quick-test.log || break
  echo "The test tool stalled; running again"; rm -rf "$DIR/saves" "$DIR/screenshots" "$DIR/aqua-test-only.txt"; run; code=$?
done
cat "$DIR/aqua-test-only.txt" 2>/dev/null
[ $code -eq 0 ] || { echo "GAME EXIT $code"; grep -nE "FAIL|Exception|Error|Caused by|\[Aqua\]" build/quick-test.log | head -40; }
exit $code
