# AirBridge NFC diagnostic: one run, one tap.
#
#   powershell -ExecutionPolicy Bypass -File scripts\cek_nfc.ps1
#
# It needs adb (platform-tools) and a Xiaomi 17T with USB debugging allowed.
param(
    [int]$Seconds = 10,
    [string]$OutFile = "nfc_diag_result.txt"
)

$ErrorActionPreference = "Continue"

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Write-Host "ADB tidak ditemukan. Pasang Android platform-tools, lalu aktifkan USB debugging." -ForegroundColor Red
    exit 1
}

$devices = adb devices
$devices
$ready = @($devices | Where-Object { $_ -match "^[0-9A-Za-z._:-]+\s+device$" })
if ($ready.Count -eq 0) {
    Write-Host "Tidak ada perangkat berstatus 'device'. Setujui dialog USB debugging di Xiaomi 17T." -ForegroundColor Red
    exit 1
}

$dump = Join-Path $env:TEMP "nfc_dump.txt"
$log = Join-Path $env:TEMP "nfc_tap.txt"

Write-Host "Mengambil dumpsys nfc..." -ForegroundColor Cyan
adb shell dumpsys nfc > $dump 2>&1
adb logcat -c

Write-Host ""
Write-Host "==================================================================" -ForegroundColor Yellow
Write-Host " TEMPELKAN POCO F3 KE XIAOMI 17T SEKARANG (rekam $Seconds detik)..." -ForegroundColor Yellow
Write-Host " NFC Tools di Poco: tab BACA, tempel 3 detik di kamera belakang." -ForegroundColor Yellow
Write-Host "==================================================================" -ForegroundColor Yellow
Write-Host ""

$proc = Start-Process -FilePath "adb" -ArgumentList @("logcat", "-v", "time") `
    -RedirectStandardOutput $log -NoNewWindow -PassThru
Start-Sleep -Seconds $Seconds
Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
Start-Sleep -Milliseconds 400

$pattern = "D27600008501|airbridge|HostEmulation|NfcService|NfcDispatcher|RegisteredAidCache|Routing|Preferred|apdu|libnfc|deactivat|SELECT|NfcMiTouchUtils|MiBeam|NxpNciX|NxpNciR|ce_unroutable_aid"

$lines = @()
$lines += "=== dumpsys nfc (routing) ==="
$lines += @(Select-String -Path $dump -Pattern $pattern -CaseSensitive:$false |
    ForEach-Object { $_.Line })
$lines += ""
$lines += "=== logcat tap ==="
$lines += @(Select-String -Path $log -Pattern $pattern -CaseSensitive:$false |
    ForEach-Object { $_.Line })

# Never copy a session token out of the phone.
$report = $lines | ForEach-Object { $_ -replace "/s/[A-Za-z0-9_-]+", "/s/****" }

$report | Set-Content -Path $OutFile -Encoding UTF8
$report | ForEach-Object { Write-Host $_ }

Write-Host ""
Write-Host "Ringkasan tersimpan di $OutFile - copy-paste isinya ke chat." -ForegroundColor Green
