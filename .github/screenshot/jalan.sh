#!/usr/bin/env bash
# Jalankan ketiga aplikasi (versi uji → salinan website berisi data contoh) di emulator
# dan ambil screenshot layar-layar utamanya.
set -uo pipefail
D="$(cd "$(dirname "$0")" && pwd)"
OUT="${OUT:-$PWD/screenshot/mentah}"
mkdir -p "$OUT"
SITUS=http://127.0.0.1:8000

dump()  { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; }
# Tutup dialog yang menutupi layar: ANR sistem (emulator lambat) & pengingat "Satu langkah lagi"
bersih() {
  for _ in 1 2 3; do
    dump
    if grep -q "isn't responding\|tidak merespons" /tmp/ui.xml; then
      xy="$(python3 "$D/cari.py" "Wait" /tmp/ui.xml || python3 "$D/cari.py" "Tunggu" /tmp/ui.xml)" && adb shell input tap $xy; sleep 1
    elif grep -q "Satu langkah lagi" /tmp/ui.xml; then
      xy="$(python3 "$D/cari.py" "Sudah" /tmp/ui.xml)" && adb shell input tap $xy; sleep 1
    else
      return 0
    fi
  done
}
foto()  { sleep "${2:-2}"; bersih; adb exec-out screencap -p > "$OUT/$1.png"; echo "📸 $1"; }
ketuk() { bersih; dump; local xy; xy="$(python3 "$D/cari.py" "$1" /tmp/ui.xml)" || { echo "⚠ '$1' tidak ditemukan"; return 1; }; adb shell input tap $xy; }
geser() { bersih; adb shell input swipe 540 "${2:-1750}" 540 "${1:-800}" 800; }
buka()  { adb shell monkey -p "$1" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
prefs() { # paket berkas isi-xml
  adb shell am force-stop "$1"
  printf '%s' "$3" | adb shell "run-as $1 sh -c 'mkdir -p shared_prefs && cat > shared_prefs/$2.xml'"
}
xml()   { printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>%s</map>" "$1"; }
pasang(){ adb install -r -g "$1" >/dev/null; adb shell dumpsys deviceidle whitelist +"$2" >/dev/null; }

# Emulator di server lambat: sembunyikan dialog "aplikasi tidak merespons" dari sistem
adb shell settings put global hide_error_dialogs 1
adb shell settings put global anr_show_background 0
adb shell input keyevent KEYCODE_HOME

# Status bar rapi: jam 09:41, baterai penuh, sinyal penuh, tanpa notifikasi
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e level 4 -e datatype 4g -e wifi hide >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
adb emu geo fix 116.9782 -0.9956 >/dev/null

login() { curl -s -X POST "$SITUS$1" -H 'Accept: application/json' -H 'Content-Type: application/json' -d "$2"; }
nilai() { python3 -c "import json,sys; d=json.load(sys.stdin); print(eval('d'+sys.argv[1]))" "$1"; }

# ---------------- PWB SUPIR ----------------
P=com.pwb.app
pasang "$APK_SUPIR" $P
adb shell pm grant $P android.permission.ACCESS_BACKGROUND_LOCATION 2>/dev/null
buka $P; foto supir-4-login 8
J="$(login /api/supir/login '{"telepon":"08120000002","plat":"KT9012EF"}')"
TOKEN="$(echo "$J" | nilai "['token']")"
prefs $P pwb_session "$(xml "<string name=\"token\">$TOKEN</string><string name=\"nama_supir\">Dedi Kurniawan</string><string name=\"plat\">KT 9012 EF</string>")"
buka $P; foto supir-1-beranda 14
# geser dari bagian kartu (bukan peta, supaya halaman yang bergulir)
geser 250 1350; foto supir-2-peta 3
geser 250 1350; geser 250 1350; foto supir-3-foto-bukti 3
adb shell am force-stop $P

# ---------------- PWB ADMIN ----------------
P=com.pwb.admin
pasang "$APK_ADMIN" $P
J="$(login /api/admin/login '{"identifier":"admin","password":"rahasia123","perangkat":"Pixel"}')"
TOKEN="$(echo "$J" | nilai "['token']")"; ID="$(echo "$J" | nilai "['admin']['id']")"
prefs $P pwb_admin "$(xml "<string name=\"token\">$TOKEN</string><string name=\"nama\">admin</string><int name=\"id\" value=\"$ID\" /><boolean name=\"pemilik\" value=\"false\" /><long name=\"notifikasi_terakhir_id\" value=\"999\" />")"
buka $P; foto admin-1-beranda 12
ketuk "Armada" && foto admin-2-armada 12
ketuk "Pengiriman" && foto admin-3-pengiriman 6
ketuk "PWB-" && foto admin-4-detail 8
adb shell am force-stop $P

# ---------------- PWB CHECKER ----------------
P=com.pwb.checker
pasang "$APK_CHECKER" $P
buka $P; foto checker-4-login 8
J="$(login /api/checker/login '{"telepon":"081311112222","pin":"123456"}')"
TOKEN="$(echo "$J" | nilai "['token']")"
prefs $P pwb_checker "$(xml "<string name=\"token\">$TOKEN</string><string name=\"nama\">Pak Rahmat</string><long name=\"notifikasi_terakhir_id\" value=\"999\" />")"
buka $P; foto checker-1-beranda 10
geser 700; foto checker-2-muatan 3
ketuk "Notifikasi" && foto checker-3-notifikasi 5

ls -la "$OUT"
