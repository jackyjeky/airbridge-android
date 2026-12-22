#!/usr/bin/env bash
# AirBridge NFC diagnostic: one run, one tap.
#
#   ./scripts/cek_nfc.sh [seconds]
#
# Needs adb (platform-tools) and a Xiaomi 17T with USB debugging allowed.
set -u

SECONDS_TO_RECORD="${1:-10}"
OUT="nfc_diag_result.txt"

if ! command -v adb >/dev/null 2>&1; then
  echo "ADB tidak ditemukan. Pasang Android platform-tools, lalu aktifkan USB debugging."
  exit 1
fi

adb devices
if ! adb devices | grep -Eq "[[:space:]]device$"; then
  echo "Tidak ada perangkat berstatus 'device'. Setujui dialog USB debugging di Xiaomi 17T."
  exit 1
fi

DUMP="$(mktemp)"
LOG="$(mktemp)"
trap 'rm -f "$DUMP" "$LOG"' EXIT

echo "Mengambil dumpsys nfc..."
adb shell dumpsys nfc > "$DUMP" 2>&1
adb logcat -c

echo
echo "=================================================================="
echo " TEMPELKAN POCO F3 KE XIAOMI 17T SEKARANG (rekam ${SECONDS_TO_RECORD} detik)..."
echo " NFC Tools di Poco: tab BACA, tempel 3 detik di kamera belakang."
echo "=================================================================="
echo

# Record for exactly N seconds, then stop by itself (no Ctrl+C needed).
if command -v timeout >/dev/null 2>&1; then
  timeout "${SECONDS_TO_RECORD}s" adb logcat -v time > "$LOG" 2>&1 || true
else
  adb logcat -v time > "$LOG" 2>&1 &
  ADB_PID=$!
  sleep "$SECONDS_TO_RECORD"
  kill "$ADB_PID" 2>/dev/null || true
fi

PATTERN='D27600008501|airbridge|HostEmulation|NfcService|NfcDispatcher|RegisteredAidCache|Routing|Preferred|apdu|libnfc|deactivat|SELECT|NfcMiTouchUtils|MiBeam|NxpNciX|NxpNciR|ce_unroutable_aid'

{
  echo "=== dumpsys nfc (routing) ==="
  grep -Ei "$PATTERN" "$DUMP" || true
  echo
  echo "=== logcat tap ==="
  grep -Ei "$PATTERN" "$LOG" || true
} | sed -E 's#/s/[A-Za-z0-9_-]+#/s/****#g' | tee "$OUT"

echo
echo "Ringkasan tersimpan di $OUT - copy-paste isinya ke chat."
