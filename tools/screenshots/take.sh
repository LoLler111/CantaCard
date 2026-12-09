#!/usr/bin/env bash
# Screenshot del Play Store sull'emulatore (avviato da .github/workflows/screenshots.yml):
# installa la variante play di debug, carica le tessere inventate di cards.py e fotografa
# lista, tessera aperta, modulo e impostazioni, in italiano e in inglese (1080×1920).
set -euo pipefail
PKG=io.github.loller111.cantacard
APK=app/build/outputs/apk/play/debug/app-play-debug.apk
OUT=screenshots
FAV=00000000-0000-4000-8000-000000000001
QR=00000000-0000-4000-8000-000000000002
EDIT=00000000-0000-4000-8000-000000000004
mkdir -p "$OUT"

booted() {
  adb wait-for-device
  until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
  sleep 5
}

demo() {
  adb shell settings put global sysui_demo_allowed 1
  b() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
  b enter
  b clock -e hhmm 0930
  b battery -e level 100 -e plugged false
  b network -e wifi show -e level 4 -e fully true
  b network -e mobile show -e datatype none -e level 4 -e fully true
  b notifications -e visible false
}

locale() {
  adb shell setprop persist.sys.locale "$1"
  adb shell setprop ctl.restart zygote
  sleep 5
  booted
  demo
}

shot() {
  sleep 4
  adb exec-out screencap -p > "$OUT/$1.png"
  echo "$OUT/$1.png"
}

start() {
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/dev.cantacard.$1" "${@:2}" >/dev/null
}

adb root >/dev/null; sleep 3; booted
adb install -r "$APK"

# Prima apertura (crea la cartella dei dati), poi le tessere inventate.
start MainActivity; sleep 3; adb shell am force-stop "$PKG"
python3 tools/screenshots/cards.py "$RUNNER_TEMP/cards.json"
adb shell "run-as $PKG sh -c 'mkdir -p files && cat > files/cards.json'" < "$RUNNER_TEMP/cards.json"

for lang in it-IT en-US; do
  locale "$lang"
  p="${lang%%-*}"
  start MainActivity; shot "$p-1-lista"
  start ShowCardActivity --es dev.cantacard.extra.CARD_ID "$FAV"; shot "$p-2-tessera"
  start ShowCardActivity --es dev.cantacard.extra.CARD_ID "$QR"; shot "$p-3-tessera-qr"
  start EditCardActivity --es dev.cantacard.extra.EDIT_CARD_ID "$EDIT"; shot "$p-4-modulo"
  start SettingsActivity; shot "$p-5-impostazioni"
done
