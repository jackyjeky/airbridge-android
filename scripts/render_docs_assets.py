#!/usr/bin/env python3
"""Regenerate AirBridge visual showcase assets offline with Playwright + FFmpeg.

Outputs:
  - docs/assets/feature-showcase.png (1440x1280)
  - docs/assets/demo.gif (960x540, 15 fps, 12s, palette-optimized)

Requires zero network access: embeds docs/assets/logo.png as base64 and uses
only local system fonts and inline SVG icons.
"""

from __future__ import annotations

import base64
import shutil
import subprocess
import tempfile
from pathlib import Path

from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "docs" / "assets"
LOGO_PATH = ASSETS / "logo.png"


def logo_data_uri() -> str:
    encoded = base64.b64encode(LOGO_PATH.read_bytes()).decode("ascii")
    return f"data:image/png;base64,{encoded}"


def fake_qr_svg(size: int = 128) -> str:
    """Deterministic crisp QR-like SVG matrix with proper finder squares."""
    n = 21
    cells = [[False] * n for _ in range(n)]

    def finder(r0: int, c0: int) -> None:
        for r in range(7):
            for c in range(7):
                edge = r in (0, 6) or c in (0, 6)
                core = 2 <= r <= 4 and 2 <= c <= 4
                cells[r0 + r][c0 + c] = edge or core

    finder(0, 0)
    finder(0, n - 7)
    finder(n - 7, 0)

    seed = 0xA1B2C3
    for r in range(n):
        for c in range(n):
            in_tl = r < 8 and c < 8
            in_tr = r < 8 and c >= n - 8
            in_bl = r >= n - 8 and c < 8
            if in_tl or in_tr or in_bl:
                continue
            if r == 6 or c == 6:
                cells[r][c] = (r + c) % 2 == 0
            else:
                seed = (seed * 1103515245 + 12345) & 0x7FFFFFFF
                cells[r][c] = ((seed >> 16) & 3) in (0, 2)

    rects = []
    for r in range(n):
        for c in range(n):
            if cells[r][c]:
                rects.append(f'<rect x="{c}" y="{r}" width="1.02" height="1.02" rx="0.16"/>')
    return (
        f'<svg viewBox="-1.5 -1.5 {n + 3} {n + 3}" width="{size}" height="{size}" '
        'xmlns="http://www.w3.org/2000/svg">'
        f'<rect x="-1.5" y="-1.5" width="{n + 3}" height="{n + 3}" rx="1.6" fill="#FFFFFF"/>'
        f'<g fill="#0A101A">{"".join(rects)}</g></svg>'
    )


def showcase_html(logo: str) -> str:
    qr = fake_qr_svg(126)
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  html, body {{
    width: 1440px; height: 1280px; overflow: hidden;
    background: #05080f;
    color: #f5f8fc;
    font-family: ui-sans-serif, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .canvas {{
    position: relative;
    width: 1440px; height: 1280px;
    padding: 46px 52px 42px;
    display: flex; flex-direction: column;
    background:
      radial-gradient(640px 440px at 8% 8%, rgba(16,190,139,0.22), transparent 65%),
      radial-gradient(620px 420px at 92% 18%, rgba(10,132,255,0.22), transparent 65%),
      radial-gradient(700px 480px at 50% 96%, rgba(16,190,139,0.14), transparent 66%),
      linear-gradient(155deg, #060911 0%, #0b1322 54%, #09181b 100%);
  }}
  .topbar {{
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 28px;
  }}
  .brand {{ display: flex; align-items: center; gap: 16px; }}
  .brand img {{
    width: 58px; height: 58px; border-radius: 15px;
    box-shadow: 0 12px 30px rgba(16,190,139,0.34);
  }}
  .brand h1 {{ font-size: 36px; letter-spacing: -0.03em; line-height: 1.08; }}
  .brand p {{ font-size: 16px; color: #9ab0c7; margin-top: 3px; }}
  .top-tag {{
    padding: 8px 16px; border-radius: 999px;
    background: rgba(16,190,139,0.14);
    border: 1px solid rgba(22,214,158,0.40);
    color: #63e9be; font-size: 13px; font-weight: 700; letter-spacing: 0.04em;
  }}
  .grid {{
    display: grid;
    grid-template-columns: 1fr 1fr;
    grid-template-rows: 1fr 1fr;
    gap: 24px;
    flex: 1;
  }}
  .card {{
    position: relative;
    padding: 28px 30px;
    border-radius: 28px;
    background: linear-gradient(180deg, rgba(28,34,44,0.86) 0%, rgba(18,23,31,0.86) 100%);
    border: 1px solid rgba(255,255,255,0.14);
    box-shadow: inset 0 1px 0 rgba(255,255,255,0.18), 0 24px 60px rgba(0,0,0,0.42);
    display: flex; flex-direction: column;
    overflow: hidden;
  }}
  .card-head {{ display: flex; align-items: center; gap: 14px; margin-bottom: 10px; }}
  .card-ico {{
    width: 42px; height: 42px; border-radius: 13px;
    display: flex; align-items: center; justify-content: center;
    font-size: 18px; font-weight: 800;
    border: 1px solid rgba(255,255,255,0.14);
  }}
  .ico-blue {{ background: rgba(10,132,255,0.20); color: #7cc0ff; }}
  .ico-em {{ background: rgba(16,190,139,0.22); color: #63e9be; }}
  .ico-green {{ background: rgba(48,209,88,0.20); color: #7cf0a0; }}
  .ico-amber {{ background: rgba(255,159,10,0.18); color: #ffd18a; }}
  .card h2 {{ font-size: 24px; letter-spacing: -0.025em; line-height: 1.15; }}
  .kicker {{
    font-size: 11px; font-weight: 800; letter-spacing: 0.08em;
    color: #63e9be; margin-top: 2px;
  }}
  .kicker.blue {{ color: #7cc0ff; }}
  .kicker.amber {{ color: #ffd18a; }}
  .card-desc {{
    font-size: 14.5px; color: #a7b8cc; line-height: 1.45; margin-bottom: 18px;
  }}
  .stage {{
    flex: 1;
    border-radius: 20px;
    background: rgba(8,12,19,0.72);
    border: 1px solid rgba(255,255,255,0.08);
    padding: 18px 20px;
    display: flex; flex-direction: column; justify-content: center; gap: 12px;
    position: relative;
  }}
  /* Card 1 Android Send */
  .seg {{
    display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
    padding: 4px; border-radius: 999px; background: rgba(255,255,255,0.08);
    font-size: 13px; font-weight: 700; text-align: center;
  }}
  .seg span {{ padding: 7px 10px; border-radius: 999px; color: #96a6ba; }}
  .seg span.active {{ background: #2c2f36; color: #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.35); }}
  .status-pill {{
    align-self: flex-start;
    display: inline-flex; align-items: center; gap: 7px;
    padding: 5px 11px; border-radius: 999px;
    background: rgba(16,190,139,0.14); border: 1px solid rgba(22,214,158,0.34);
    color: #63e9be; font-size: 12px; font-weight: 700;
  }}
  .dot {{ width: 7px; height: 7px; border-radius: 50%; background: #16d69e; display: inline-block; }}
  .fan {{ display: flex; justify-content: center; align-items: center; margin: 4px 0 6px; position: relative; height: 78px; }}
  .thumb-card {{
    width: 64px; height: 64px; border-radius: 14px; position: relative;
    border: 1.5px solid rgba(255,255,255,0.22);
    box-shadow: 0 10px 24px rgba(0,0,0,0.45);
    display: flex; align-items: center; justify-content: center;
    margin: 0 -8px;
  }}
  .tc-1 {{ background: linear-gradient(135deg, #1b6d5a, #0e9f76, #32d296); transform: rotate(-10deg) translateY(3px); z-index: 2; }}
  .tc-2 {{ background: linear-gradient(135deg, #1e429f, #0a84ff, #60a5fa); transform: rotate(0deg); z-index: 3; }}
  .tc-3 {{ background: #202836; transform: rotate(10deg) translateY(3px); z-index: 1; color: #9bc5ff; font-size: 11px; font-weight: 800; }}
  .live-chip {{
    position: absolute; top: 4px; left: 4px;
    padding: 2px 6px; border-radius: 999px;
    background: #16d69e; color: #04261b;
    font-size: 8.5px; font-weight: 900; letter-spacing: 0.05em;
  }}
  .q-row {{
    display: flex; align-items: center; gap: 10px;
    padding: 9px 12px; border-radius: 12px;
    background: rgba(255,255,255,0.06);
    border: 1px solid rgba(255,255,255,0.07);
    font-size: 13px;
  }}
  .q-name {{ flex: 1; font-weight: 600; color: #edf3fa; }}
  .q-size {{ font-size: 12px; color: #93a6bc; }}
  .btn-blue {{
    width: 100%; height: 46px; border-radius: 14px;
    background: linear-gradient(180deg, #1c8fff 0%, #0070ec 100%);
    box-shadow: inset 0 1px 0 rgba(255,255,255,0.34), 0 8px 22px rgba(0,122,255,0.35);
    color: #fff; font-weight: 700; font-size: 14.5px;
    display: flex; align-items: center; justify-content: center;
  }}
  /* Card 2 Safari Liquid Glass + Live Photo */
  .safari-bar {{
    display: flex; align-items: center; gap: 8px;
    padding: 7px 12px; border-radius: 999px;
    background: rgba(255,255,255,0.08); border: 1px solid rgba(255,255,255,0.12);
    font-size: 12px; color: #dbe7f5; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }}
  .btn-em-primary {{
    width: 100%; height: 44px; border-radius: 14px;
    background: linear-gradient(180deg, #13cf97 0%, #0aa577 100%);
    box-shadow: inset 0 1px 0 rgba(255,255,255,0.36), 0 8px 20px rgba(16,190,139,0.32);
    color: #03261b; font-weight: 800; font-size: 14px;
    display: flex; align-items: center; justify-content: center;
  }}
  .offer-row {{
    display: flex; align-items: center; gap: 10px;
    padding: 8px 10px; border-radius: 13px;
    background: rgba(255,255,255,0.06);
    border: 1px solid rgba(255,255,255,0.09);
  }}
  .mini-th {{
    width: 34px; height: 34px; border-radius: 9px; flex: none;
    display: flex; align-items: center; justify-content: center;
    font-size: 9px; font-weight: 800; color: #fff;
  }}
  .mt-live {{ background: linear-gradient(135deg, #0b7c60, #23d99d); }}
  .mt-vid {{ background: linear-gradient(135deg, #1e40af, #3b82f6); }}
  .mt-doc {{ background: rgba(148,163,184,0.22); color: #cbd5e1; }}
  .or-meta {{ flex: 1; min-width: 0; }}
  .or-name {{ font-size: 13px; font-weight: 700; color: #fff; }}
  .or-sub {{ font-size: 11px; color: #95a8bf; display: flex; align-items: center; gap: 6px; margin-top: 2px; }}
  .badge-live {{
    padding: 1.5px 6px; border-radius: 999px;
    background: rgba(22,214,158,0.18); border: 1px solid rgba(22,214,158,0.45);
    color: #63e9be; font-size: 9.5px; font-weight: 800; letter-spacing: 0.05em;
  }}
  .pill-btn {{
    padding: 6px 12px; border-radius: 999px; font-size: 11.5px; font-weight: 700;
    background: rgba(255,255,255,0.10); color: #e2ecf8; white-space: nowrap;
  }}
  .pill-btn.live {{
    background: rgba(22,214,158,0.20); color: #63e9be; border: 1px solid rgba(22,214,158,0.44);
  }}
  .sc-inset {{
    position: absolute; right: 18px; bottom: 16px;
    width: 248px; padding: 10px 12px; border-radius: 15px;
    background: rgba(14,22,28,0.95);
    border: 1px solid rgba(22,214,158,0.48);
    box-shadow: 0 12px 30px rgba(0,0,0,0.55);
    display: flex; align-items: center; gap: 10px;
  }}
  .sc-ico {{
    width: 30px; height: 30px; border-radius: 9px; flex: none;
    background: rgba(22,214,158,0.20); color: #63e9be;
    display: flex; align-items: center; justify-content: center; font-weight: 900; font-size: 13px;
  }}
  .sc-txt b {{ font-size: 11.5px; color: #fff; display: block; }}
  .sc-txt span {{ font-size: 10px; color: #9be8cf; }}
  /* Card 3 QR + NFC */
  .qr-wrap {{ display: flex; align-items: center; gap: 22px; }}
  .qr-box {{
    padding: 10px; border-radius: 18px; background: #fff;
    box-shadow: 0 14px 36px rgba(0,0,0,0.45); flex: none;
  }}
  .qr-info {{ flex: 1; display: flex; flex-direction: column; gap: 8px; }}
  .step-tag {{
    align-self: flex-start;
    padding: 4px 10px; border-radius: 999px;
    background: rgba(10,132,255,0.18); border: 1px solid rgba(10,132,255,0.42);
    color: #8cc8ff; font-size: 11.5px; font-weight: 800; letter-spacing: 0.05em;
  }}
  .qr-info p {{ font-size: 13.5px; color: #c9d7e7; line-height: 1.4; }}
  .nfc-line {{ font-size: 12.5px; color: #63e9be; font-weight: 700; display: flex; align-items: center; gap: 6px; }}
  .chip-row {{ display: flex; gap: 8px; flex-wrap: wrap; margin-top: 2px; }}
  .mini-chip {{
    padding: 4px 10px; border-radius: 999px;
    background: rgba(255,255,255,0.08); border: 1px solid rgba(255,255,255,0.10);
    font-size: 11.5px; color: #d5e1ee; font-weight: 600;
  }}
  /* Card 4 Zero-Copy & Security */
  .flow-group {{ display: flex; flex-direction: column; gap: 12px; align-items: center; }}
  .flow-row {{ display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; align-items: center; }}
  .fpill {{
    padding: 7px 12px; border-radius: 10px;
    font-size: 12.5px; font-weight: 700;
    background: rgba(10,132,255,0.16); border: 1px solid rgba(10,132,255,0.36); color: #9ad0ff;
  }}
  .fpill.em {{ background: rgba(16,190,139,0.16); border-color: rgba(22,214,158,0.42); color: #63e9be; }}
  .fpill.am {{ background: rgba(255,159,10,0.14); border-color: rgba(255,159,10,0.38); color: #ffd18a; }}
  .fpill.gr {{ background: rgba(48,209,88,0.14); border-color: rgba(48,209,88,0.38); color: #7cf0a0; }}
  .arrow-sm {{ color: #6d819a; font-size: 13px; font-weight: 800; }}
  .sec-foot {{ font-size: 12.5px; color: #90a4bb; margin-top: 6px; text-align: center; }}
  .footer {{
    margin-top: 22px; display: flex; justify-content: space-between;
    font-size: 13px; color: #7d92aa;
  }}
</style>
</head>
<body>
<div class="canvas">
  <div class="topbar">
    <div class="brand">
      <img src="{logo}" alt="AirBridge">
      <div>
        <h1>AirBridge</h1>
        <p>Offline, lossless transfer between Android, iPhone Safari, and any browser</p>
      </div>
    </div>
    <div class="top-tag">v2.2.0 · LIQUID GLASS &amp; MATERIAL 3</div>
  </div>

  <div class="grid">
    <!-- Card 1 -->
    <div class="card">
      <div class="card-head">
        <div class="card-ico ico-blue">↑</div>
        <div>
          <h2>Send &amp; Motion Photo Detection</h2>
          <div class="kicker blue">ANDROID → BROWSER</div>
        </div>
      </div>
      <div class="card-desc">Pick mixed photos, videos, and docs. Originals stay untouched while Motion Photos get flagged with a crisp LIVE badge automatically.</div>
      <div class="stage">
        <div class="seg"><span class="active">↑ Send Files</span><span>↓ Receive Files</span></div>
        <div style="display:flex;justify-content:space-between;align-items:center">
          <div class="status-pill"><span class="dot"></span> Ready • Hotspot 5 GHz</div>
          <div class="status-pill" style="background:rgba(10,132,255,0.14);border-color:rgba(10,132,255,0.36);color:#8cc8ff">PIN 4-digit</div>
        </div>
        <div class="fan">
          <div class="thumb-card tc-1"><span class="live-chip">LIVE</span></div>
          <div class="thumb-card tc-2"><span style="font-size:18px">▶</span></div>
          <div class="thumb-card tc-3">PDF</div>
        </div>
        <div class="q-row"><span class="q-name">IMG_4821.jpg <span class="badge-live">LIVE</span></span><span class="q-size">6.8 MB</span></div>
        <div class="q-row"><span class="q-name">sunset-clip.mp4</span><span class="q-size">84.2 MB</span></div>
        <div class="btn-blue">Send 3 Files (91.4 MB)</div>
      </div>
    </div>

    <!-- Card 2 -->
    <div class="card">
      <div class="card-head">
        <div class="card-ico ico-em">◎</div>
        <div>
          <h2>Android Motion Photo → iOS Live Photo</h2>
          <div class="kicker">SAFARI · 100% ORIGINAL</div>
        </div>
      </div>
      <div class="card-desc">One unified list and one primary button. Mixed batches split automatically into normal downloads plus a 1-tap AirBridgeLivePhoto handoff.</div>
      <div class="stage" style="justify-content:flex-start">
        <div class="safari-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
        <div class="btn-em-primary">Save All (3 files • 1 Live)</div>
        <div class="offer-row">
          <div class="mini-th mt-live">JPG</div>
          <div class="or-meta">
            <div class="or-name">IMG_4821.jpg</div>
            <div class="or-sub">6.8 MB • Photo <span class="badge-live">LIVE</span></div>
          </div>
          <div class="pill-btn live">Save Live</div>
        </div>
        <div class="offer-row">
          <div class="mini-th mt-vid">MP4</div>
          <div class="or-meta">
            <div class="or-name">sunset-clip.mp4</div>
            <div class="or-sub">84.2 MB • Video</div>
          </div>
          <div class="pill-btn">Download</div>
        </div>
        <div class="offer-row" style="width:54%">
          <div class="mini-th mt-doc">PDF</div>
          <div class="or-meta">
            <div class="or-name">notes.pdf</div>
            <div class="or-sub">412 KB • Doc</div>
          </div>
        </div>
        <div class="sc-inset">
          <div class="sc-ico">↗</div>
          <div class="sc-txt">
            <b>AirBridgeLivePhoto</b>
            <span>1× iCloud setup · offline after</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Card 3 -->
    <div class="card">
      <div class="card-head">
        <div class="card-ico ico-blue">⊞</div>
        <div>
          <h2>Offline Hotspot QR + NFC HCE</h2>
          <div class="kicker blue">NO ROUTER NEEDED</div>
        </div>
      </div>
      <div class="card-desc">No shared Wi-Fi? AirBridge launches its own 5 GHz LocalOnlyHotspot (with 2.4 GHz fallback): Wi-Fi QR first, then the browser link or NFC tap.</div>
      <div class="stage">
        <div class="qr-wrap">
          <div class="qr-box">{qr}</div>
          <div class="qr-info">
            <div class="step-tag">STEP 1 → 2 · HOTSPOT 5 GHZ</div>
            <p>Scan with Camera or Google Lens. Keep Wi-Fi on — mobile data stays completely off.</p>
            <div class="nfc-line">◉ Tap the top edge of the phone (HCE)</div>
            <div class="chip-row">
              <span class="mini-chip">Switch to 2.4 GHz</span>
              <span class="mini-chip">Copy credentials</span>
            </div>
          </div>
        </div>
        <div class="btn-blue" style="margin-top:8px">Show link QR</div>
      </div>
    </div>

    <!-- Card 4 -->
    <div class="card">
      <div class="card-head">
        <div class="card-ico ico-amber">⛨</div>
        <div>
          <h2>Zero-Copy Streaming &amp; Security</h2>
          <div class="kicker amber">PRIVATE BY DESIGN</div>
        </div>
      </div>
      <div class="card-desc">Byte-offset streaming without duplicating files to cache, scoped tokens, strict CSP nonces, zero inline style/script handlers, and optional 4-digit PIN.</div>
      <div class="stage">
        <div class="flow-group">
          <div class="flow-row">
            <span class="fpill">/s/{{token}}</span>
            <span class="arrow-sm">→</span>
            <span class="fpill am">HostGuard</span>
            <span class="arrow-sm">→</span>
            <span class="fpill am">PIN</span>
            <span class="arrow-sm">→</span>
            <span class="fpill">CSP nonce</span>
          </div>
          <div class="flow-row">
            <span class="fpill em">/live/{{id}}/still.jpg</span>
            <span class="arrow-sm">+</span>
            <span class="fpill em">motion.mp4</span>
            <span class="arrow-sm">→</span>
            <span class="fpill gr">Range 206</span>
          </div>
          <div class="flow-row">
            <span class="fpill am">UploadGate</span>
            <span class="fpill gr">DownloadLedger</span>
            <span class="fpill gr">ZIP STORED 0%</span>
          </div>
          <div class="flow-row">
            <span class="fpill em">One-shot session</span>
            <span class="fpill">No inline JS / style</span>
          </div>
        </div>
        <div class="sec-foot">Zero cloud · zero accounts · zero telemetry · zero external CDNs</div>
      </div>
    </div>
  </div>

  <div class="footer">
    <span>Illustrative UI preview rendered offline from the shipped v2.2.0 layout &amp; tokens</span>
    <span>No hardware recording · no fabricated speed figures</span>
  </div>
</div>
</body>
</html>"""


def demo_html(logo: str) -> str:
    qr = fake_qr_svg(102)
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  html, body {{
    width: 960px; height: 540px; overflow: hidden;
    background: #05080f; color: #f5f8fc;
    font-family: ui-sans-serif, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .stage {{
    position: relative; width: 960px; height: 540px;
    padding: 20px 34px 18px;
    background:
      radial-gradient(460px 320px at 14% 20%, rgba(16,190,139,0.24), transparent 68%),
      radial-gradient(460px 320px at 86% 24%, rgba(10,132,255,0.24), transparent 68%),
      linear-gradient(150deg, #05080f 0%, #0b1424 55%, #08181b 100%);
    display: flex; flex-direction: column;
  }}
  .top {{
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 12px;
  }}
  .brand {{ display: flex; align-items: center; gap: 10px; }}
  .brand img {{ width: 32px; height: 32px; border-radius: 9px; }}
  .brand b {{ font-size: 18px; letter-spacing: -0.02em; }}
  .brand span {{ font-size: 12px; color: #91a6bf; margin-left: 4px; }}
  .steps {{ display: flex; gap: 6px; }}
  .step-pill {{
    padding: 5px 10px; border-radius: 999px; font-size: 10.5px; font-weight: 700;
    background: rgba(255,255,255,0.06); color: #7e92a8; border: 1px solid rgba(255,255,255,0.08);
    transition: none;
  }}
  .step-pill.on {{
    background: rgba(22,214,158,0.18); color: #63e9be; border-color: rgba(22,214,158,0.45);
  }}
  .devices {{
    flex: 1; display: flex; align-items: center; justify-content: center; gap: 102px; position: relative;
  }}
  .phone {{
    width: 304px; height: 444px; border-radius: 34px;
    background: linear-gradient(180deg, rgba(24,29,39,0.94), rgba(14,18,26,0.96));
    border: 1.5px solid rgba(255,255,255,0.18);
    box-shadow: inset 0 1px 0 rgba(255,255,255,0.22), 0 24px 60px rgba(0,0,0,0.52);
    padding: 14px 14px 14px;
    display: flex; flex-direction: column; position: relative; overflow: hidden;
  }}
  .phone-top {{
    display: flex; justify-content: space-between; align-items: center;
    font-size: 10.5px; font-weight: 700; color: #96a8bd;
    margin-bottom: 10px; padding: 0 4px;
  }}
  .role-badge {{
    padding: 3px 8px; border-radius: 999px; font-size: 9.5px; font-weight: 800; letter-spacing: 0.05em;
  }}
  .rb-and {{ background: rgba(10,132,255,0.18); color: #8cc8ff; }}
  .rb-ios {{ background: rgba(22,214,158,0.18); color: #63e9be; }}
  .dot {{ width: 7px; height: 7px; border-radius: 50%; background: #16d69e; display: inline-block; flex: none; }}
  .screen {{
    flex: 1; border-radius: 22px; position: relative; overflow: hidden;
    background:
      radial-gradient(200px 160px at 15% 12%, rgba(16,190,139,0.18), transparent 65%),
      radial-gradient(200px 160px at 85% 30%, rgba(10,132,255,0.16), transparent 65%),
      #10151f;
    border: 1px solid rgba(255,255,255,0.10);
    padding: 14px;
    display: flex; flex-direction: column;
  }}
  .panel {{ position: absolute; inset: 14px; display: flex; flex-direction: column; gap: 9px; }}
  .hidden {{ opacity: 0; pointer-events: none; }}
  .glass-card {{
    border-radius: 18px; padding: 12px;
    background: rgba(255,255,255,0.06);
    border: 1px solid rgba(255,255,255,0.12);
    box-shadow: inset 0 1px 0 rgba(255,255,255,0.16);
    display: flex; flex-direction: column; gap: 8px;
  }}
  .seg {{ display: grid; grid-template-columns: 1fr 1fr; padding: 3px; border-radius: 999px; background: rgba(255,255,255,0.08); font-size: 11px; font-weight: 700; text-align: center; }}
  .seg .a {{ background: #2c313c; color: #fff; padding: 5px; border-radius: 999px; }}
  .seg .b {{ color: #8c9db3; padding: 5px; }}
  .hdr {{ display: flex; align-items: center; gap: 7px; font-size: 15px; font-weight: 800; letter-spacing: -0.02em; }}
  .sub {{ font-size: 10.5px; color: #91a4ba; }}
  .qrow {{
    display: flex; align-items: center; gap: 8px; padding: 7px 9px;
    border-radius: 11px; background: rgba(255,255,255,0.06); font-size: 11.5px;
  }}
  .th {{ width: 28px; height: 28px; border-radius: 8px; flex: none; display: flex; align-items: center; justify-content: center; font-size: 8.5px; font-weight: 800; color: #fff; position: relative; overflow: hidden; }}
  .th-live {{ background: linear-gradient(135deg, #0d7c60, #23d99d); }}
  .th-vid {{ background: linear-gradient(135deg, #1d4ed8, #3b82f6); }}
  .th-doc {{ background: rgba(148,163,184,0.22); color: #dbe4ef; }}
  .badge-live {{
    padding: 1.5px 5px; border-radius: 999px; font-size: 8.5px; font-weight: 800;
    background: rgba(22,214,158,0.20); border: 1px solid rgba(22,214,158,0.50); color: #63e9be;
    display: inline-block; letter-spacing: 0.04em;
  }}
  .btn {{
    height: 38px; border-radius: 12px; display: flex; align-items: center; justify-content: center;
    font-size: 12px; font-weight: 800; transform-origin: center;
  }}
  .btn-blue {{ background: linear-gradient(180deg, #1c8fff, #0070ec); color: #fff; box-shadow: inset 0 1px 0 rgba(255,255,255,0.32); }}
  .btn-em {{ background: linear-gradient(180deg, #13cf97, #0aa577); color: #04261b; box-shadow: inset 0 1px 0 rgba(255,255,255,0.38); }}
  .btn-soft {{ background: rgba(255,255,255,0.10); color: #e2ecf8; font-size: 10.5px; padding: 5px 9px; border-radius: 999px; font-weight: 700; white-space: nowrap; }}
  .btn-soft.live {{ background: rgba(22,214,158,0.20); color: #63e9be; border: 1px solid rgba(22,214,158,0.44); }}
  .addr {{
    display: flex; align-items: center; gap: 6px; padding: 6px 10px;
    border-radius: 999px; background: rgba(255,255,255,0.08);
    border: 1px solid rgba(255,255,255,0.11);
    font-size: 9.5px; color: #dbe7f5; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    white-space: nowrap; overflow: hidden;
  }}
  .qr-center {{ display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 10px 8px; }}
  .qr-frame {{ padding: 8px; border-radius: 15px; background: #fff; }}
  .beam {{
    position: absolute; left: 50%; top: 50%; width: 102px; height: 2px;
    transform: translate(-50%, -50%);
    pointer-events: none;
  }}
  .beam-line {{
    position: absolute; inset: 0; border-radius: 2px;
    background: linear-gradient(90deg, #0a84ff, #16d69e);
    box-shadow: 0 0 12px rgba(22,214,158,0.65);
  }}
  .beam-dot {{
    position: absolute; top: -4px; width: 10px; height: 10px; border-radius: 50%;
    background: #63e9be; box-shadow: 0 0 14px #16d69e;
  }}
  .beam-label {{
    position: absolute; left: 50%; top: 50%; z-index: 5;
    transform: translate(-50%, -28px);
    padding: 3px 8px; border-radius: 999px;
    background: rgba(9,17,29,0.92);
    border: 1px solid rgba(22,214,158,0.35);
    font-size: 8.5px; font-weight: 800; color: #63e9be; letter-spacing: 0.04em;
    white-space: nowrap;
  }}
  /* Progress */
  .ring-wrap {{ display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; flex: 1; }}
  .lin-track {{ width: 100%; height: 6px; border-radius: 999px; background: rgba(255,255,255,0.12); overflow: hidden; }}
  .lin-fill {{ height: 100%; width: 0%; border-radius: 999px; background: linear-gradient(90deg, #0a84ff, #16d69e); }}
  /* Shortcut modal */
  .modal {{
    position: absolute; inset: 0; border-radius: 22px;
    background: rgba(5,10,16,0.72);
    display: flex; align-items: center; justify-content: center; padding: 14px;
  }}
  .modal-card {{
    width: 100%; border-radius: 20px; padding: 16px 14px;
    background: linear-gradient(180deg, rgba(24,33,44,0.98), rgba(14,20,28,0.98));
    border: 1px solid rgba(22,214,158,0.46);
    box-shadow: 0 18px 40px rgba(0,0,0,0.6);
    display: flex; flex-direction: column; align-items: center; gap: 9px; text-align: center;
  }}
  .m-ico {{
    width: 42px; height: 42px; border-radius: 13px;
    background: rgba(22,214,158,0.18); border: 1px solid rgba(22,214,158,0.44);
    color: #63e9be; display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 900;
  }}
  .live-orb {{
    position: absolute; width: 22px; height: 22px; border-radius: 50%;
    background: radial-gradient(circle, rgba(255,255,255,0.95), rgba(22,214,158,0.0));
    pointer-events: none;
  }}
  .caption {{
    text-align: center; font-size: 12px; color: #9db2c8; margin-top: 10px; height: 18px; font-weight: 600;
  }}
  .done-circle {{
    width: 68px; height: 68px; border-radius: 50%;
    background: rgba(22,214,158,0.18); border: 2px solid #16d69e;
    display: flex; align-items: center; justify-content: center;
    color: #63e9be; font-size: 34px; font-weight: 900;
  }}
  .stats-pill {{
    padding: 5px 11px; border-radius: 999px;
    background: rgba(22,214,158,0.14); border: 1px solid rgba(22,214,158,0.34);
    color: #63e9be; font-size: 10.5px; font-weight: 700;
  }}
</style>
</head>
<body>
<div class="stage">
  <div class="top">
    <div class="brand">
      <img src="{logo}" alt="AirBridge">
      <b>AirBridge</b><span>v2.2.0 · Offline Live Photo Flow</span>
    </div>
    <div class="steps">
      <div class="step-pill" id="sp1">1 · Pick</div>
      <div class="step-pill" id="sp2">2 · QR / NFC</div>
      <div class="step-pill" id="sp3">3 · Safari</div>
      <div class="step-pill" id="sp4">4 · Transfer</div>
      <div class="step-pill" id="sp5">5 · Live Photo</div>
    </div>
  </div>

  <div class="devices">
    <!-- Android Phone -->
    <div class="phone">
      <div class="phone-top"><span>9:41</span><span class="role-badge rb-and">ANDROID · MATERIAL 3</span></div>
      <div class="screen">
        <!-- A1: Pick -->
        <div class="panel" id="andPick">
          <div class="hdr"><span class="dot"></span> AirBridge</div>
          <div class="seg"><div class="a">↑ Send</div><div class="b">↓ Receive</div></div>
          <div class="glass-card" style="flex:1">
            <div class="sub" style="color:#63e9be;font-weight:700">● Ready • Hotspot 5 GHz</div>
            <div class="qrow"><div class="th th-live">JPG</div><div style="flex:1"><b>IMG_4821.jpg</b> <span class="badge-live">LIVE</span><div class="sub">6.8 MB • Motion Photo</div></div></div>
            <div class="qrow"><div class="th th-vid">MP4</div><div style="flex:1"><b>sunset-clip.mp4</b><div class="sub">84.2 MB • Video</div></div></div>
            <div class="qrow"><div class="th th-doc">PDF</div><div style="flex:1"><b>notes.pdf</b><div class="sub">412 KB • Document</div></div></div>
            <div style="flex:1"></div>
            <div class="btn btn-blue" id="andSendBtn">Send 3 Files (91.4 MB)</div>
          </div>
        </div>
        <!-- A2: QR -->
        <div class="panel hidden" id="andQr">
          <div class="hdr"><span class="dot"></span> Waiting for iPhone</div>
          <div class="glass-card qr-center" style="flex:1;justify-content:center">
            <span class="stats-pill" style="background:rgba(10,132,255,0.16);border-color:rgba(10,132,255,0.4);color:#8cc8ff">HOTSPOT 5 GHZ · QR 1 → 2</span>
            <div class="qr-frame">{qr}</div>
            <div class="sub" style="color:#63e9be;font-weight:700" id="nfcPulse">◉ NFC HCE ready — tap top edge</div>
            <div class="sub">Original quality · 0% compression</div>
          </div>
        </div>
        <!-- A3: Serving -->
        <div class="panel hidden" id="andSend">
          <div class="hdr"><span class="dot"></span> Sending...</div>
          <div class="glass-card ring-wrap">
            <div style="font-size:32px;font-weight:900;letter-spacing:-0.03em" id="andPct">0%</div>
            <div class="lin-track"><div class="lin-fill" id="andFill"></div></div>
            <div class="sub">Zero-copy stream · Range 206</div>
            <div class="stats-pill">/live/still.jpg + motion.mp4</div>
          </div>
        </div>
        <!-- A4: Done -->
        <div class="panel hidden" id="andDone">
          <div class="hdr"><span class="dot"></span> AirBridge</div>
          <div class="glass-card ring-wrap">
            <div class="done-circle">✓</div>
            <b style="font-size:17px">Transfer Complete</b>
            <div class="sub">3 files sent at original quality</div>
            <div class="stats-pill">One-shot session closed</div>
          </div>
        </div>
      </div>
    </div>

    <!-- Wireless beam -->
    <div class="beam-label" id="beamLabel">5 GHZ LOCAL LAN</div>
    <div class="beam" id="beam"><div class="beam-line"></div><div class="beam-dot" id="beamDot"></div></div>

    <!-- iPhone Safari -->
    <div class="phone">
      <div class="phone-top"><span>9:41</span><span class="role-badge rb-ios">IPHONE · SAFARI</span></div>
      <div class="screen">
        <!-- I1: Waiting -->
        <div class="panel" id="iosWait">
          <div class="addr"><span class="dot"></span> Camera / NFC ready</div>
          <div class="glass-card ring-wrap">
            <div style="width:62px;height:62px;border-radius:18px;border:1.5px dashed rgba(99,233,190,0.5);display:flex;align-items:center;justify-content:center;color:#63e9be;font-size:24px">◎</div>
            <b style="font-size:14px">Point at QR or tap NFC</b>
            <div class="sub" style="text-align:center">No app install required.<br>Opens right in Safari.</div>
          </div>
        </div>
        <!-- I2: Unified Liquid Glass Offer -->
        <div class="panel hidden" id="iosOffer">
          <div class="addr"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="glass-card" style="flex:1">
            <div class="btn btn-em" id="iosSaveAll">Save All (3 files • 1 Live)</div>
            <div class="qrow">
              <div class="th th-live" id="liveThumb">JPG<div class="live-orb hidden" id="liveOrb"></div></div>
              <div style="flex:1;min-width:0"><b>IMG_4821.jpg</b><div class="sub">6.8 MB • <span class="badge-live" id="liveToggle">LIVE</span></div></div>
              <div class="btn-soft live">Save Live</div>
            </div>
            <div class="qrow">
              <div class="th th-vid">MP4</div>
              <div style="flex:1;min-width:0"><b>sunset-clip.mp4</b><div class="sub">84.2 MB • Video</div></div>
              <div class="btn-soft">Download</div>
            </div>
            <div class="qrow">
              <div class="th th-doc">PDF</div>
              <div style="flex:1;min-width:0"><b>notes.pdf</b><div class="sub">412 KB • Doc</div></div>
              <div class="btn-soft">Download</div>
            </div>
            <div style="flex:1"></div>
            <div class="sub" style="text-align:center;color:#93a8bf">Mixed batch splits automatically</div>
          </div>
        </div>
        <!-- I3: Progress -->
        <div class="panel hidden" id="iosProg">
          <div class="addr"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="glass-card ring-wrap">
            <svg width="110" height="110" viewBox="0 0 110 110">
              <circle cx="55" cy="55" r="46" stroke="rgba(255,255,255,0.12)" stroke-width="8" fill="none"/>
              <circle id="iosArc" cx="55" cy="55" r="46" stroke="url(#gradRing)" stroke-width="8" fill="none" stroke-linecap="round"
                stroke-dasharray="289" stroke-dashoffset="289" transform="rotate(-90 55 55)"/>
              <defs><linearGradient id="gradRing" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#0A84FF"/><stop offset="1" stop-color="#16D69E"/></linearGradient></defs>
              <text x="55" y="61" text-anchor="middle" fill="#fff" font-size="22" font-weight="800" id="iosPct">0%</text>
            </svg>
            <div class="lin-track"><div class="lin-fill" id="iosFill"></div></div>
            <div class="sub">Downloading originals • offline LAN</div>
          </div>
        </div>
        <!-- I4: Done -->
        <div class="panel hidden" id="iosDone">
          <div class="addr"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="glass-card ring-wrap">
            <div class="done-circle">✓</div>
            <b style="font-size:16.5px">Saved to Photos &amp; Files</b>
            <div class="sub">1 Live Photo + 2 original files</div>
            <div class="stats-pill">Press &amp; hold in Apple Photos</div>
          </div>
        </div>
        <!-- Modal overlay for AirBridgeLivePhoto -->
        <div class="modal hidden" id="scModal">
          <div class="modal-card">
            <div class="m-ico">↗</div>
            <b style="font-size:14.5px">AirBridgeLivePhoto</b>
            <div class="sub">Assembling 1 native iOS Live Photo from still.jpg + motion.mp4</div>
            <div class="btn btn-em" style="width:100%;height:34px;font-size:11.5px">1-tap handoff · 100% offline</div>
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="caption" id="caption">Select mixed photos, videos, and Motion Photos on Android</div>
</div>

<script>
window.setTime = function(t) {{
  const show = (id, cond) => document.getElementById(id).classList.toggle('hidden', !cond);
  const activeStep = (idx) => {{
    for (let i = 1; i <= 5; i++) document.getElementById('sp' + i).classList.toggle('on', i === idx);
  }};
  const beam = document.getElementById('beam');
  const beamLabel = document.getElementById('beamLabel');
  const beamDot = document.getElementById('beamDot');
  const caption = document.getElementById('caption');

  // Reset
  ['andPick','andQr','andSend','andDone','iosWait','iosOffer','iosProg','iosDone'].forEach(id => show(id, false));
  show('scModal', false);
  show('liveOrb', false);
  document.getElementById('andSendBtn').style.transform = 'scale(1)';
  document.getElementById('iosSaveAll').style.transform = 'scale(1)';
  document.getElementById('liveToggle').style.background = 'rgba(22,214,158,0.20)';

  if (t < 1.8) {{
    activeStep(1);
    show('andPick', true); show('iosWait', true);
    beam.style.opacity = '0.25'; beamLabel.style.opacity = '0';
    if (t > 1.25 && t < 1.6) document.getElementById('andSendBtn').style.transform = 'scale(0.96)';
    caption.textContent = '1. Pick mixed files — Motion Photos are auto-flagged LIVE';
  }} else if (t < 3.8) {{
    activeStep(2);
    show('andQr', true); show('iosWait', true);
    const p = (t - 1.8) / 2.0;
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'QR / NFC HCE';
    beamDot.style.left = ((p * 2 % 1) * 92) + 'px';
    document.getElementById('nfcPulse').style.opacity = String(0.65 + 0.35 * Math.sin(t * 9));
    caption.textContent = '2. Offline 5 GHz Hotspot QR or instant NFC tap — no router';
  }} else if (t < 5.8) {{
    activeStep(3);
    show('andQr', true); show('iosOffer', true);
    beam.style.opacity = '0.7'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'HTTP LAN';
    beamDot.style.left = '46px';
    caption.textContent = '3. Unified Liquid Glass list opens in Safari — zero app install';
  }} else if (t < 7.6) {{
    activeStep(3);
    show('andQr', true); show('iosOffer', true);
    beam.style.opacity = '0.8'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE PREVIEW';
    beamDot.style.left = '68px';
    // Toggle live preview orb motion
    const u = (t - 5.8) / 1.8;
    show('liveOrb', true);
    const orb = document.getElementById('liveOrb');
    orb.style.left = (2 + 10 * Math.sin(u * Math.PI * 2)) + 'px';
    orb.style.top = (2 + 6 * Math.cos(u * Math.PI * 2)) + 'px';
    document.getElementById('liveToggle').style.background = 'rgba(22,214,158,0.45)';
    if (t > 7.05 && t < 7.4) document.getElementById('iosSaveAll').style.transform = 'scale(0.96)';
    caption.textContent = '4. Preview LIVE inline, then tap Save All (auto-splits mixed batch)';
  }} else if (t < 9.4) {{
    activeStep(4);
    show('andSend', true); show('iosProg', true);
    const p = Math.min(1, Math.max(0, (t - 7.6) / 1.75));
    const eased = 1 - Math.pow(1 - p, 2.1);
    const pct = Math.round(eased * 100);
    document.getElementById('andPct').textContent = pct + '%';
    document.getElementById('iosPct').textContent = pct + '%';
    document.getElementById('andFill').style.width = pct + '%';
    document.getElementById('iosFill').style.width = pct + '%';
    document.getElementById('iosArc').setAttribute('stroke-dashoffset', String(289 * (1 - eased)));
    beam.style.opacity = '1'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'ZERO-COPY';
    beamDot.style.left = ((p * 4 % 1) * 92) + 'px';
    caption.textContent = '5. Zero-copy Range 206 streaming over local Wi-Fi — 100% original';
  }} else if (t < 10.8) {{
    activeStep(5);
    show('andSend', true); show('iosOffer', true); show('scModal', true);
    document.getElementById('andPct').textContent = '100%';
    document.getElementById('andFill').style.width = '100%';
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE PHOTO';
    beamDot.style.left = '92px';
    caption.textContent = '6. 1-tap AirBridgeLivePhoto shortcut packs still.jpg + motion.mp4';
  }} else {{
    activeStep(5);
    show('andDone', true); show('iosDone', true);
    beam.style.opacity = '0.35'; beamLabel.style.opacity = '0';
    caption.textContent = 'Done — real Live Photo in Apple Photos + untouched originals';
  }}
}};
window.setTime(0);
</script>
</body>
</html>"""


def main() -> None:
    logo = logo_data_uri()
    ASSETS.mkdir(parents=True, exist_ok=True)
    showcase_path = ASSETS / "feature-showcase.png"
    demo_path = ASSETS / "demo.gif"

    with tempfile.TemporaryDirectory(prefix="airbridge_assets_") as tmpdir:
        tmp = Path(tmpdir)
        frames_dir = tmp / "frames"
        frames_dir.mkdir()
        showcase_file = tmp / "showcase.html"
        demo_file = tmp / "demo.html"
        showcase_file.write_text(showcase_html(logo), encoding="utf-8")
        demo_file.write_text(demo_html(logo), encoding="utf-8")

        with sync_playwright() as p:
            browser = p.chromium.launch()
            # 1. feature-showcase.png
            page = browser.new_page(viewport={"width": 1440, "height": 1280}, device_scale_factor=1)
            page.goto(showcase_file.as_uri(), wait_until="load")
            page.wait_for_timeout(120)
            page.screenshot(path=str(showcase_path), full_page=False)
            page.close()

            # 2. demo.gif frames (15 fps, 12.0s = 180 frames)
            fps = 15
            duration = 12.0
            total_frames = int(fps * duration)
            page = browser.new_page(viewport={"width": 960, "height": 540}, device_scale_factor=1)
            page.goto(demo_file.as_uri(), wait_until="load")
            page.wait_for_timeout(80)
            for idx in range(total_frames):
                t = idx / fps
                page.evaluate(f"window.setTime({t:.4f})")
                page.screenshot(path=str(frames_dir / f"frame_{idx:04d}.png"), full_page=False)
            page.close()
            browser.close()

        ffmpeg = shutil.which("ffmpeg")
        if not ffmpeg:
            raise RuntimeError("ffmpeg not found in PATH")
        palette = tmp / "palette.png"
        subprocess.run(
            [
                ffmpeg, "-y", "-framerate", str(fps),
                "-i", str(frames_dir / "frame_%04d.png"),
                "-vf", "palettegen=max_colors=128:stats_mode=diff",
                str(palette),
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )
        subprocess.run(
            [
                ffmpeg, "-y", "-framerate", str(fps),
                "-i", str(frames_dir / "frame_%04d.png"),
                "-i", str(palette),
                "-lavfi", "paletteuse=dither=sierra2_4a",
                "-loop", "0",
                str(demo_path),
            ],
            check=True,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
        )

    print(f"Generated {showcase_path} ({showcase_path.stat().st_size:,} bytes)")
    print(f"Generated {demo_path} ({demo_path.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
