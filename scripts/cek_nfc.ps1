# AirBridge NFC diagnostic: one run, one tap.
#
#   powershell -ExecutionPolicy Bypass -File scripts\cek_nfc.ps1
#
# It needs adb (platform-tools) and an Android phone with USB debugging allowed.
param(
    [int]$Seconds = 10,
    [string]$OutFile = "nfc_diag_result.txt"
)

$ErrorActionPreference = "Continue"

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Write-Host "ADB not found. Install Android platform-tools and enable USB debugging." -ForegroundColor Red
    exit 1
}

$devices = adb devices
$devices
$ready = @($devices | Where-Object { $_ -match "^[0-9A-Za-z._:-]+\s+device$" })
if ($ready.Count -eq 0) {
    Write-Host "No device in the 'device' state. Accept the USB debugging dialog on the phone." -ForegroundColor Red
    exit 1
}

$dump = Join-Path $env:TEMP "nfc_dump.txt"
$log = Join-Path $env:TEMP "nfc_tap.txt"

Write-Host "Taking a dumpsys nfc snapshot..." -ForegroundColor Cyan
adb shell dumpsys nfc > $dump 2>&1
adb logcat -c

Write-Host ""
Write-Host "==================================================================" -ForegroundColor Yellow
Write-Host " TAP THE OTHER PHONE ON THIS ONE NOW (recording $Seconds seconds)..." -ForegroundColor Yellow
Write-Host " NFC Tools on the other phone: READ tab, hold 3 seconds on the back camera." -ForegroundColor Yellow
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
Write-Host "Summary saved to $OutFile - attach it to your issue report." -ForegroundColor Green
