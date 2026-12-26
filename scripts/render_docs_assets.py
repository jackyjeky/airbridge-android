#!/usr/bin/env python3
"""Regenerate AirBridge v2.4.0 (Native Apple iOS AirDrop / Control Center / Wallet) showcase assets offline.

Outputs:
  - docs/assets/feature-showcase.png (1440x1280)
  - docs/assets/demo.gif (960x540, 15 fps, 12s, palette-optimized)

100% offline: embeds docs/assets/logo.png as base64 and uses only local system fonts
and inline SVG icons. Pure OLED black (#000000) & elevated surfaces (#1C1C1E / #2C2C2E)
with zero rigid box borders.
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


def fake_qr_svg(size: int = 120) -> str:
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

    seed = 0xC0FFEE
    for r in range(n):
        for c in range(n):
            if (r < 8 and c < 8) or (r < 8 and c >= n - 8) or (r >= n - 8 and c < 8):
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
        f'<g fill="#000000">{"".join(rects)}</g></svg>'
    )


def smartphone_svg(color: str = "#30D158", size: int = 24) -> str:
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" '
        f'stroke="{color}" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">'
        '<rect x="6" y="2.5" width="12" height="19" rx="3"/>'
        '<line x1="10" y1="18" x2="14" y2="18"/></svg>'
    )


def showcase_html(logo: str) -> str:
    qr = fake_qr_svg(122)
    phone_ico = smartphone_svg("#30D158", 24)
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  html, body {{
    width: 1440px; height: 1280px; overflow: hidden;
    background: #000000;
    color: #FFFFFF;
    font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "SF Pro Text", "Inter", system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .canvas {{
    width: 1440px; height: 1280px;
    padding: 46px 54px 38px;
    display: flex; flex-direction: column;
    background: #000000;
  }}
  .topbar {{
    display: flex; align-items: center; justify-content: space-between;
    padding-bottom: 22px;
    border-bottom: 1px solid rgba(84,84,88,0.36);
    margin-bottom: 26px;
  }}
  .brand {{ display: flex; align-items: center; gap: 14px; }}
  .brand img {{ width: 46px; height: 46px; border-radius: 12px; }}
  .brand h1 {{ font-size: 30px; font-weight: 700; letter-spacing: -0.03em; line-height: 1.1; }}
  .brand p {{ font-size: 14.5px; color: #8E8E93; margin-top: 3px; }}
  .top-tag {{
    display: inline-flex; align-items: center; gap: 8px;
    padding: 8px 15px; border-radius: 999px;
    background: #1C1C1E;
    color: #FFFFFF; font-size: 12px; font-weight: 600; letter-spacing: 0.02em;
  }}
  .dot {{ width: 7px; height: 7px; border-radius: 50%; background: #30D158; display: inline-block; flex: none; }}
  .grid {{
    display: grid; grid-template-columns: 1fr 1fr; grid-template-rows: 1fr 1fr;
    gap: 20px; flex: 1;
  }}
  .card {{
    background: #1C1C1E;
    border-radius: 28px;
    padding: 26px 28px;
    display: flex; flex-direction: column;
    overflow: hidden;
  }}
  .card-meta {{
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 7px;
  }}
  .kicker {{
    font-size: 11px; font-weight: 700; letter-spacing: 0.06em;
    color: #30D158;
  }}
  .kicker.muted {{ color: #8E8E93; }}
  .card h2 {{ font-size: 22px; font-weight: 700; letter-spacing: -0.025em; margin-bottom: 5px; }}
  .card-desc {{ font-size: 13.5px; color: #8E8E93; line-height: 1.44; margin-bottom: 16px; }}
  .stage {{
    flex: 1; background: #000000;
    border-radius: 22px;
    padding: 18px 20px;
    display: flex; flex-direction: column; justify-content: space-between; gap: 10px;
    position: relative;
    overflow: hidden;
  }}
  /* Card 1: iOS AirDrop Home */
  .ios-hdr {{ display: flex; justify-content: space-between; align-items: center; }}
  .ios-hdr b {{ font-size: 18px; font-weight: 700; letter-spacing: -0.02em; }}
  .hdr-btns {{ display: flex; gap: 7px; }}
  .cbtn {{
    width: 32px; height: 32px; border-radius: 50%;
    background: #1C1C1E; color: #FFFFFF;
    display: flex; align-items: center; justify-content: center; font-size: 13px;
  }}
  .radar-hero {{
    display: flex; flex-direction: column; align-items: center; justify-content: center;
    padding: 2px 0;
  }}
  .radar-wrap {{
    position: relative; width: 120px; height: 120px;
    display: flex; align-items: center; justify-content: center;
  }}
  .rr {{ position: absolute; border-radius: 50%; border: 1.5px solid #30D158; }}
  .rr1 {{ width: 72px; height: 72px; opacity: 0.34; }}
  .rr2 {{ width: 96px; height: 96px; opacity: 0.22; }}
  .rr3 {{ width: 120px; height: 120px; opacity: 0.12; }}
  .radar-core {{
    width: 52px; height: 52px; border-radius: 50%;
    background: #1C1C1E; position: relative; z-index: 2;
    display: flex; align-items: center; justify-content: center;
    box-shadow: 0 0 0 8px rgba(48,209,88,0.11);
  }}
  .dev-name {{ font-size: 16px; font-weight: 700; margin-top: 8px; letter-spacing: -0.02em; }}
  .dev-status {{ display: flex; align-items: center; gap: 6px; font-size: 11.5px; font-weight: 500; color: #8E8E93; margin-top: 2px; }}
  .bento-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }}
  .bento {{
    height: 92px; border-radius: 22px; padding: 13px 15px;
    display: flex; flex-direction: column; justify-content: space-between;
  }}
  .bento.send {{ background: #10B981; color: #FFFFFF; }}
  .bento.recv {{ background: #1C1C1E; color: #FFFFFF; }}
  .bento .ico {{ font-size: 20px; font-weight: 600; line-height: 1; }}
  .bento.recv .ico {{ color: #30D158; }}
  .bento b {{ font-size: 16px; font-weight: 700; display: block; line-height: 1.15; letter-spacing: -0.02em; }}
  .bento span {{ font-size: 11px; font-weight: 500; opacity: 0.85; }}
  .bento.recv span {{ color: #8E8E93; opacity: 1; }}
  .hist-pill {{
    display: flex; align-items: center; gap: 10px;
    background: #1C1C1E; border-radius: 18px; padding: 9px 13px;
    font-size: 12px;
  }}
  .hp-ico {{
    width: 28px; height: 28px; border-radius: 50%; background: #2C2C2E;
    display: flex; align-items: center; justify-content: center; font-size: 12px; flex: none;
  }}
  .hp-spd {{ color: #8E8E93; font-variant-numeric: tabular-nums; font-size: 11.5px; font-weight: 500; }}
  /* Card 2: Safari Web Client */
  .url-bar {{
    display: flex; align-items: center; gap: 7px;
    padding: 7px 12px; border-radius: 999px;
    background: #1C1C1E;
    font-size: 11px; color: #8E8E93; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }}
  .glass-hdr {{
    background: #1C1C1E; border-radius: 20px; padding: 13px 15px;
    display: flex; justify-content: space-between; align-items: center;
  }}
  .gh-l b {{ font-size: 14.5px; font-weight: 700; display: block; }}
  .gh-l span {{ font-size: 11.5px; color: #8E8E93; font-variant-numeric: tabular-nums; }}
  .rows-box {{
    background: #1C1C1E; border-radius: 20px; padding: 2px 13px;
  }}
  .frow {{
    display: flex; align-items: center; gap: 10px;
    padding: 9px 0; border-bottom: 0.5px solid rgba(84,84,88,0.36);
  }}
  .frow:last-child {{ border-bottom: none; }}
  .th {{
    width: 34px; height: 34px; border-radius: 10px; flex: none;
    background: #2C2C2E;
    display: flex; align-items: center; justify-content: center;
    font-size: 9px; font-weight: 700; color: #8E8E93;
  }}
  .th.live {{ background: rgba(48,209,88,0.16); color: #30D158; }}
  .fr-meta {{ flex: 1; min-width: 0; }}
  .fr-meta b {{ font-size: 12.5px; font-weight: 600; display: block; }}
  .fr-meta span {{ font-size: 11px; color: #8E8E93; font-variant-numeric: tabular-nums; }}
  .badge-live {{
    padding: 1.5px 6px; border-radius: 999px;
    background: rgba(48,209,88,0.18);
    color: #30D158; font-size: 9px; font-weight: 700; letter-spacing: 0.05em; margin-left: 5px;
  }}
  .act-pill {{
    padding: 6px 11px; border-radius: 10px; font-size: 11px; font-weight: 600;
    background: #2C2C2E; color: #FFFFFF;
  }}
  .act-pill.em {{ background: rgba(48,209,88,0.16); color: #30D158; }}
  .sticky-mock {{
    margin-top: auto;
    background: #1C1C1E; border-radius: 18px; padding: 9px;
    display: flex; gap: 8px;
  }}
  .btn-em {{
    height: 38px; border-radius: 13px; flex: 1;
    background: #10B981; color: #FFFFFF;
    font-size: 13px; font-weight: 600;
    display: flex; align-items: center; justify-content: center;
  }}
  .sheet-inset {{
    position: absolute; right: 20px; bottom: 72px; width: 214px;
    background: #2C2C2E;
    border-radius: 20px; padding: 8px 13px 12px;
    box-shadow: 0 10px 30px rgba(0,0,0,0.55);
  }}
  .handle {{ width: 32px; height: 4px; border-radius: 999px; background: rgba(255,255,255,0.28); margin: 0 auto 8px; }}
  .sheet-inset b {{ font-size: 12px; font-weight: 700; display: block; color: #FFFFFF; }}
  .sheet-inset span {{ font-size: 10.5px; color: #30D158; font-weight: 500; }}
  /* Card 3: Apple Wallet Pass QR */
  .wallet-box {{
    flex: 1; background: #1C1C1E; border-radius: 22px; padding: 16px;
    display: flex; flex-direction: column; justify-content: center; gap: 14px;
  }}
  .pill-muted {{
    padding: 5px 11px; border-radius: 999px;
    background: #2C2C2E;
    font-size: 11px; color: #FFFFFF; font-weight: 600; font-variant-numeric: tabular-nums;
  }}
  .step-tabs {{
    display: grid; grid-template-columns: 1fr 1fr; gap: 3px;
    background: #2C2C2E;
    border-radius: 10px; padding: 3px; width: 264px; margin: 0 auto;
    font-size: 11.5px; font-weight: 600; text-align: center;
  }}
  .step-tabs .on {{ background: #3A3A3C; color: #FFFFFF; padding: 6px 0; border-radius: 8px; }}
  .step-tabs .off {{ color: #8E8E93; padding: 6px 0; }}
  .qr-row {{ display: flex; align-items: center; gap: 22px; justify-content: center; }}
  .qr-frame {{ padding: 12px; border-radius: 20px; background: #FFFFFF; flex: none; }}
  .qr-side {{ display: flex; flex-direction: column; gap: 9px; max-width: 260px; }}
  .qr-side p {{ font-size: 13px; color: #AEAEB2; line-height: 1.44; }}
  .mono-pill {{
    padding: 6px 11px; border-radius: 999px;
    background: #2C2C2E;
    font-size: 11px; color: #FFFFFF; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    align-self: flex-start;
  }}
  /* Card 4: Tabular Telemetry + Security */
  .tel-head {{ display: flex; justify-content: space-between; align-items: flex-end; }}
  .tel-pct {{ font-size: 50px; font-weight: 700; letter-spacing: -0.04em; line-height: 1; font-variant-numeric: tabular-nums; }}
  .tel-spd {{ text-align: right; }}
  .tel-spd b {{ font-size: 19px; font-weight: 700; color: #30D158; font-variant-numeric: tabular-nums; display: block; }}
  .tel-spd span {{ font-size: 12px; color: #8E8E93; font-variant-numeric: tabular-nums; }}
  .bar-track {{ height: 6px; border-radius: 999px; background: #2C2C2E; overflow: hidden; margin: 8px 0 6px; }}
  .bar-fill {{ width: 86%; height: 100%; background: #30D158; border-radius: 999px; }}
  .chip-grid {{ display: flex; flex-wrap: wrap; gap: 8px; margin-top: 6px; }}
  .sec-chip {{
    padding: 7px 11px; border-radius: 10px;
    background: #1C1C1E;
    font-size: 11.5px; font-weight: 600; color: #AEAEB2;
  }}
  .sec-chip.em {{ background: rgba(48,209,88,0.16); color: #30D158; }}
  .footer {{
    margin-top: 18px; display: flex; justify-content: space-between;
    font-size: 12px; color: #636366;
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
        <p>Offline, original-quality transfer — native Apple iOS AirDrop, Control Center &amp; Wallet rebuild</p>
      </div>
    </div>
    <div class="top-tag"><span class="dot"></span> v2.4.0 · PURE OLED &amp; BORDERLESS iOS</div>
  </div>

  <div class="grid">
    <!-- Card 1 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">HOME · AIRDROP RADAR &amp; BENTO</span><span class="kicker muted">ANDROID</span></div>
      <h2>Concentric Radar &amp; Symmetric Bento Grid</h2>
      <div class="card-desc">Zero rigid card borders on pure OLED black. Pulsing #30D158 AirDrop radar hero, equal Send &amp; Receive Bento cards, and one bottom history pill.</div>
      <div class="stage">
        <div class="ios-hdr">
          <b>AirBridge</b>
          <div class="hdr-btns"><div class="cbtn">↺</div><div class="cbtn">⚙</div></div>
        </div>
        <div class="radar-hero">
          <div class="radar-wrap">
            <div class="rr rr3"></div><div class="rr rr2"></div><div class="rr rr1"></div>
            <div class="radar-core">{phone_ico}</div>
          </div>
          <div class="dev-name">Android Phone</div>
          <div class="dev-status"><span class="dot"></span> Wi-Fi LAN • NFC Ready</div>
        </div>
        <div class="bento-grid">
          <div class="bento send">
            <div class="ico">↗</div>
            <div><b>Send</b><span>Original quality</span></div>
          </div>
          <div class="bento recv">
            <div class="ico">↙</div>
            <div><b>Receive</b><span>Via QR or NFC</span></div>
          </div>
        </div>
        <div class="hist-pill">
          <div class="hp-ico">↑</div>
          <b style="flex:1;font-weight:600">IMG_4821.jpg</b>
          <span class="hp-spd">48.2 MB/s</span>
          <span style="color:#636366">›</span>
        </div>
      </div>
    </div>

    <!-- Card 2 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">SAFARI · LIVE PHOTO</span><span class="kicker muted">WEB CLIENT</span></div>
      <h2>Borderless iOS Cards &amp; Sticky Bottom Bar</h2>
      <div class="card-desc">Matched #000000 / #1C1C1E surfaces, grouped inset file rows with inline LIVE preview, one-hand Sticky Bottom Bar, and an iOS Bottom Sheet.</div>
      <div class="stage" style="justify-content:flex-start">
        <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
        <div class="glass-hdr">
          <div class="gh-l"><b>Android wants to share</b><span>3 files • 91.4 MB</span></div>
          <span class="act-pill em">0% Comp.</span>
        </div>
        <div class="rows-box">
          <div class="frow">
            <div class="th live">JPG</div>
            <div class="fr-meta"><b>IMG_4821.jpg</b><span>6.8 MB • Photo <span class="badge-live">LIVE</span></span></div>
            <span class="act-pill em">Save Live</span>
          </div>
          <div class="frow">
            <div class="th">MP4</div>
            <div class="fr-meta"><b>sunset-clip.mp4</b><span>84.2 MB • Video</span></div>
            <span class="act-pill">Download</span>
          </div>
          <div class="frow" style="width:52%">
            <div class="th">PDF</div>
            <div class="fr-meta"><b>notes.pdf</b><span>412 KB • Doc</span></div>
          </div>
        </div>
        <div class="sheet-inset">
          <div class="handle"></div>
          <b>AirBridgeLivePhoto</b>
          <span>1× setup · 100% offline after</span>
        </div>
        <div class="sticky-mock">
          <div class="btn-em">Save All (3 files • 1 Live)</div>
        </div>
      </div>
    </div>

    <!-- Card 3 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">CONNECTION · APPLE WALLET</span><span class="kicker muted">NO ROUTER</span></div>
      <h2>Wallet Pass QR &amp; iOS Segmented Control</h2>
      <div class="card-desc">A single borderless Apple Wallet Pass card with live 5 GHz &amp; NFC Ready pills and a sliding iOS Segmented Control between Wi-Fi and Browser QR.</div>
      <div class="stage">
        <div class="wallet-box">
          <div style="display:flex;justify-content:center;gap:8px">
            <span class="pill-muted"><span class="dot" style="margin-right:6px"></span>5 GHz Hotspot</span>
            <span class="act-pill em" style="border-radius:999px">NFC Ready</span>
          </div>
          <div class="step-tabs"><div class="on">1 · Wi-Fi</div><div class="off">2 · Browser</div></div>
          <div class="qr-row">
            <div class="qr-frame">{qr}</div>
            <div class="qr-side">
              <p>Scan with Camera or Google Lens. Keep Wi-Fi on while mobile data stays off.</p>
              <div class="mono-pill">SSID: AndroidShare_48</div>
              <div class="pill-muted" style="align-self:flex-start;color:#8E8E93">Can't see Wi-Fi? Use 2.4 GHz</div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Card 4 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">TRANSFER &amp; SECURITY</span><span class="kicker muted">TABULAR TELEMETRY</span></div>
      <h2>Live Telemetry &amp; Zero-Copy CSP</h2>
      <div class="card-desc">Bold tabular speed and percentage readouts, smooth 6px iOS Green progress track, LIVE file badges, strict CSP nonces, and zero inline style attributes.</div>
      <div class="stage" style="justify-content:center;gap:14px">
        <div>
          <div class="tel-head">
            <div class="tel-pct">86%</div>
            <div class="tel-spd"><b>48.2 MB/s</b><span>~2s left</span></div>
          </div>
          <div class="bar-track"><div class="bar-fill"></div></div>
        </div>
        <div class="rows-box">
          <div class="frow">
            <div class="th live">JPG</div>
            <div class="fr-meta"><b><span class="dot" style="width:6px;height:6px;margin-right:6px"></span>IMG_4821.jpg <span class="badge-live">LIVE</span></b><span>Streaming zero-copy slice</span></div>
            <span class="pill-muted">6.8 MB</span>
          </div>
        </div>
        <div class="chip-grid">
          <span class="sec-chip em">/s/{{token}}</span>
          <span class="sec-chip">HostGuard</span>
          <span class="sec-chip">4-digit PIN</span>
          <span class="sec-chip">CSP nonce</span>
          <span class="sec-chip em">Range 206</span>
          <span class="sec-chip">ZIP STORED 0%</span>
          <span class="sec-chip">Zero borders</span>
        </div>
      </div>
    </div>
  </div>

  <div class="footer">
    <span>Illustrative UI preview rendered offline from shipped v2.4.0 Apple iOS design tokens</span>
    <span>Example telemetry shown · not a hardware benchmark</span>
  </div>
</div>
</body>
</html>"""


def demo_html(logo: str) -> str:
    qr = fake_qr_svg(102)
    phone_ico = smartphone_svg("#30D158", 22)
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  html, body {{
    width: 960px; height: 540px; overflow: hidden;
    background: #000000; color: #FFFFFF;
    font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "SF Pro Text", "Inter", system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .stage {{
    width: 960px; height: 540px;
    padding: 20px 32px 16px;
    background: #000000;
    display: flex; flex-direction: column;
  }}
  .top {{
    display: flex; align-items: center; justify-content: space-between;
    padding-bottom: 12px; border-bottom: 1px solid rgba(84,84,88,0.36);
    margin-bottom: 14px;
  }}
  .brand {{ display: flex; align-items: center; gap: 10px; }}
  .brand img {{ width: 28px; height: 28px; border-radius: 8px; }}
  .brand b {{ font-size: 16px; font-weight: 700; letter-spacing: -0.02em; }}
  .brand span {{ font-size: 11.5px; color: #8E8E93; margin-left: 4px; }}
  .steps {{ display: flex; gap: 5px; }}
  .step-pill {{
    padding: 4px 9px; border-radius: 999px; font-size: 10px; font-weight: 600;
    background: #1C1C1E; color: #8E8E93;
  }}
  .step-pill.on {{
    background: rgba(48,209,88,0.18); color: #30D158;
  }}
  .devices {{
    flex: 1; display: flex; align-items: center; justify-content: center; gap: 102px; position: relative;
  }}
  .phone {{
    width: 304px; height: 432px; border-radius: 34px;
    background: #1C1C1E;
    padding: 13px; display: flex; flex-direction: column; position: relative; overflow: hidden;
  }}
  .phone-top {{
    display: flex; justify-content: space-between; align-items: center;
    font-size: 10px; font-weight: 600; color: #8E8E93; margin-bottom: 9px; padding: 0 4px;
    font-variant-numeric: tabular-nums;
  }}
  .role {{ padding: 2.5px 8px; border-radius: 999px; font-size: 9px; font-weight: 700; background: #2C2C2E; color: #FFFFFF; letter-spacing: 0.04em; }}
  .role.em {{ color: #30D158; background: rgba(48,209,88,0.16); }}
  .screen {{
    flex: 1; border-radius: 24px; background: #000000;
    position: relative; overflow: hidden;
  }}
  .panel {{ position: absolute; inset: 12px; display: flex; flex-direction: column; gap: 9px; }}
  .hidden {{ opacity: 0; pointer-events: none; }}
  .dot {{ width: 6px; height: 6px; border-radius: 50%; background: #30D158; display: inline-block; flex: none; }}
  /* Home screen */
  .ios-hdr {{ display: flex; justify-content: space-between; align-items: center; }}
  .ios-hdr b {{ font-size: 15px; font-weight: 700; letter-spacing: -0.02em; }}
  .hdr-btns {{ display: flex; gap: 5px; }}
  .cbtn {{
    width: 26px; height: 26px; border-radius: 50%; background: #1C1C1E; color: #FFFFFF;
    display: flex; align-items: center; justify-content: center; font-size: 11px;
  }}
  .radar-area {{
    flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: center;
  }}
  .radar-wrap {{
    position: relative; width: 108px; height: 108px;
    display: flex; align-items: center; justify-content: center;
  }}
  .ring-dyn {{
    position: absolute; border-radius: 50%; border: 1.5px solid #30D158;
    width: 48px; height: 48px;
  }}
  .radar-core {{
    width: 46px; height: 46px; border-radius: 50%; background: #1C1C1E;
    position: relative; z-index: 2; display: flex; align-items: center; justify-content: center;
    box-shadow: 0 0 0 7px rgba(48,209,88,0.12);
  }}
  .bento-grid {{ display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }}
  .bento {{
    height: 82px; border-radius: 20px; padding: 11px 12px;
    display: flex; flex-direction: column; justify-content: space-between;
  }}
  .bento.send {{ background: #10B981; color: #FFFFFF; }}
  .bento.recv {{ background: #1C1C1E; color: #FFFFFF; }}
  .bento .ico {{ font-size: 18px; font-weight: 600; line-height: 1; }}
  .bento.recv .ico {{ color: #30D158; }}
  .bento b {{ font-size: 14px; font-weight: 700; display: block; line-height: 1.15; }}
  .bento span {{ font-size: 9.5px; opacity: 0.88; }}
  .bento.recv span {{ color: #8E8E93; opacity: 1; }}
  .hist-pill {{
    display: flex; align-items: center; gap: 8px;
    background: #1C1C1E; border-radius: 15px; padding: 8px 11px; font-size: 10px;
  }}
  .hp-ico {{
    width: 24px; height: 24px; border-radius: 50%; background: #2C2C2E;
    display: flex; align-items: center; justify-content: center; font-size: 10px; flex: none;
  }}
  /* Shared components */
  .btn-em {{
    height: 35px; border-radius: 12px; background: #10B981; color: #FFFFFF;
    font-size: 11.5px; font-weight: 600; display: flex; align-items: center; justify-content: center;
  }}
  .seg {{
    display: grid; grid-template-columns: 1fr 1fr; padding: 2.5px; border-radius: 10px;
    background: #2C2C2E; font-size: 10px; font-weight: 600; text-align: center;
  }}
  .seg div {{ padding: 4px 0; border-radius: 7.5px; color: #8E8E93; }}
  .seg div.on {{ background: #3A3A3C; color: #FFFFFF; }}
  .qr-card {{
    flex: 1; background: #1C1C1E; border-radius: 20px; padding: 12px;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 9px;
  }}
  .qr-frame {{ padding: 9px; border-radius: 16px; background: #FFFFFF; }}
  .pill-soft {{
    display: inline-flex; align-items: center; gap: 5px;
    padding: 3.5px 9px; border-radius: 999px; background: #2C2C2E; font-size: 9px; font-weight: 600; color: #FFFFFF;
  }}
  .pill-soft.em {{ background: rgba(48,209,88,0.16); color: #30D158; }}
  .url-bar {{
    display: flex; align-items: center; gap: 6px; padding: 5.5px 10px;
    border-radius: 999px; background: #1C1C1E;
    font-size: 9px; color: #8E8E93; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; white-space: nowrap; overflow: hidden;
  }}
  .rows-box {{
    background: #1C1C1E; border-radius: 18px; padding: 2px 11px;
  }}
  .qrow {{
    display: flex; align-items: center; gap: 8px; padding: 7.5px 0;
    border-bottom: 0.5px solid rgba(84,84,88,0.36); font-size: 10.5px;
  }}
  .qrow:last-child {{ border-bottom: none; }}
  .th {{
    width: 28px; height: 28px; border-radius: 8px; flex: none;
    background: #2C2C2E;
    display: flex; align-items: center; justify-content: center;
    font-size: 7.5px; font-weight: 700; color: #8E8E93; position: relative; overflow: hidden;
  }}
  .th.live {{ background: rgba(48,209,88,0.18); color: #30D158; }}
  .badge-live {{
    padding: 1px 5px; border-radius: 999px; font-size: 7.5px; font-weight: 700;
    background: rgba(48,209,88,0.18); color: #30D158; margin-left: 3px;
  }}
  .act-mini {{
    padding: 4.5px 8px; border-radius: 8px; font-size: 9px; font-weight: 600;
    background: #2C2C2E; color: #FFFFFF; white-space: nowrap;
  }}
  .act-mini.em {{ background: rgba(48,209,88,0.16); color: #30D158; }}
  .dock {{
    position: absolute; left: 0; right: 0; bottom: 0;
    background: rgba(28,28,30,0.92);
    border-top: 0.5px solid rgba(84,84,88,0.36);
    padding: 8px 10px 9px; display: flex; flex-direction: column; gap: 5px;
  }}
  .dock-row {{ display: grid; grid-template-columns: 1fr 1.6fr; gap: 6px; }}
  .dock-sub {{
    height: 26px; border-radius: 9px; background: #2C2C2E;
    color: #FFFFFF; font-size: 9.5px; font-weight: 600; display: flex; align-items: center; justify-content: center;
  }}
  .beam {{
    position: absolute; left: 50%; top: 50%; width: 102px; height: 1.5px;
    transform: translate(-50%, -50%); pointer-events: none;
  }}
  .beam-line {{ position: absolute; inset: 0; background: rgba(48,209,88,0.45); }}
  .beam-dot {{ position: absolute; top: -3px; width: 7.5px; height: 7.5px; border-radius: 50%; background: #30D158; }}
  .beam-label {{
    position: absolute; left: 50%; top: 50%; z-index: 5;
    transform: translate(-50%, -26px);
    padding: 3px 8px; border-radius: 999px;
    background: #1C1C1E;
    font-size: 8px; font-weight: 700; color: #30D158; letter-spacing: 0.05em; white-space: nowrap;
  }}
  .tel-box {{
    flex: 1; background: #1C1C1E; border-radius: 20px; padding: 16px;
    display: flex; flex-direction: column; justify-content: center; gap: 10px;
  }}
  .pct-big {{ font-size: 39px; font-weight: 700; letter-spacing: -0.04em; font-variant-numeric: tabular-nums; line-height: 1; }}
  .bar-t {{ height: 5px; border-radius: 999px; background: #2C2C2E; overflow: hidden; }}
  .bar-f {{ height: 100%; width: 0%; background: #30D158; border-radius: 999px; }}
  .done-ring {{
    width: 58px; height: 58px; border-radius: 50%;
    background: rgba(48,209,88,0.16);
    color: #30D158; font-size: 28px; font-weight: 700; display: flex; align-items: center; justify-content: center;
  }}
  .sheet-bg {{
    position: absolute; inset: 0; background: rgba(0,0,0,0.62);
    display: flex; align-items: flex-end;
  }}
  .sheet {{
    width: 100%; background: #1C1C1E;
    border-radius: 22px 22px 0 0; padding: 8px 14px 16px;
    display: flex; flex-direction: column; align-items: center; gap: 8px; text-align: center;
  }}
  .sheet-group {{
    width: 100%; background: #2C2C2E; border-radius: 16px; text-align: left; overflow: hidden;
  }}
  .srow {{
    display: flex; align-items: center; gap: 9px; padding: 10px 11px;
    border-bottom: 0.5px solid rgba(84,84,88,0.36);
  }}
  .srow:last-child {{ border-bottom: none; }}
  .sico {{
    width: 28px; height: 28px; border-radius: 50%; flex: none;
    display: flex; align-items: center; justify-content: center; font-size: 12px;
  }}
  .handle {{ width: 34px; height: 4px; border-radius: 999px; background: #636366; margin-bottom: 4px; }}
  .live-orb {{
    position: absolute; width: 16px; height: 16px; border-radius: 50%;
    background: radial-gradient(circle, rgba(255,255,255,0.92), rgba(48,209,88,0));
    pointer-events: none;
  }}
  .caption {{
    text-align: center; font-size: 11.5px; color: #8E8E93; margin-top: 10px; height: 16px; font-weight: 500;
  }}
</style>
</head>
<body>
<div class="stage">
  <div class="top">
    <div class="brand">
      <img src="{logo}" alt="AirBridge">
      <b>AirBridge</b><span>v2.4.0 · Apple iOS AirDrop Rebuild</span>
    </div>
    <div class="steps">
      <div class="step-pill" id="sp1">1 · Home</div>
      <div class="step-pill" id="sp2">2 · Wallet QR</div>
      <div class="step-pill" id="sp3">3 · Safari</div>
      <div class="step-pill" id="sp4">4 · Transfer</div>
      <div class="step-pill" id="sp5">5 · Live Sheet</div>
    </div>
  </div>

  <div class="devices">
    <!-- Android Phone -->
    <div class="phone">
      <div class="phone-top"><span>9:41</span><span class="role">ANDROID · COMPOSE</span></div>
      <div class="screen">
        <!-- A1: iOS AirDrop Radar Home + Bento Grid -->
        <div class="panel" id="andHome">
          <div class="ios-hdr">
            <b>AirBridge</b>
            <div class="hdr-btns"><div class="cbtn">↺</div><div class="cbtn">⚙</div></div>
          </div>
          <div class="radar-area">
            <div class="radar-wrap">
              <div class="ring-dyn" id="rr1"></div>
              <div class="ring-dyn" id="rr2"></div>
              <div class="ring-dyn" id="rr3"></div>
              <div class="radar-core">{phone_ico}</div>
            </div>
            <b style="font-size:14.5px;font-weight:700;margin-top:8px">Android Phone</b>
            <div style="display:flex;align-items:center;gap:5px;font-size:9.5px;color:#8E8E93;margin-top:2px"><span class="dot" style="width:5px;height:5px"></span> Wi-Fi LAN • NFC Ready</div>
          </div>
          <div class="bento-grid">
            <div class="bento send" id="andSendCard">
              <div class="ico">↗</div>
              <div><b>Send</b><span>Original quality</span></div>
            </div>
            <div class="bento recv">
              <div class="ico">↙</div>
              <div><b>Receive</b><span>Via QR or NFC</span></div>
            </div>
          </div>
          <div class="hist-pill">
            <div class="hp-ico">↑</div>
            <b style="flex:1;font-weight:600">IMG_4821.jpg</b>
            <span style="color:#8E8E93;font-variant-numeric:tabular-nums">48.2 MB/s</span>
            <span style="color:#636366">›</span>
          </div>
        </div>

        <!-- A1b: Send Bottom Sheet -->
        <div class="sheet-bg hidden" id="andSendSheet">
          <div class="sheet" style="align-items:stretch;text-align:left">
            <div style="display:flex;justify-content:center"><div class="handle"></div></div>
            <b style="font-size:14px;font-weight:700;margin-bottom:2px">Send Files</b>
            <div class="sheet-group">
              <div class="srow">
                <div class="sico" style="background:#10B981;color:#FFFFFF">▤</div>
                <div style="flex:1"><b style="font-size:11px;display:block">Photos &amp; Videos</b><span style="font-size:8.5px;color:#8E8E93">Original quality &amp; Motion Photos</span></div>
                <span style="color:#636366">›</span>
              </div>
              <div class="srow">
                <div class="sico" style="background:rgba(48,209,88,0.16);color:#30D158">▭</div>
                <div style="flex:1"><b style="font-size:11px;display:block">Browse Files</b><span style="font-size:8.5px;color:#8E8E93">Documents, RAW, archives &amp; more</span></div>
                <span style="color:#636366">›</span>
              </div>
            </div>
          </div>
        </div>

        <!-- A2: Apple Wallet Pass QR -->
        <div class="panel hidden" id="andQr">
          <div style="display:flex;justify-content:center;gap:6px">
            <span class="pill-soft"><span class="dot" style="width:5px;height:5px"></span> 5 GHz</span>
            <span class="pill-soft em">NFC Ready</span>
          </div>
          <div class="seg"><div id="tabWifi" class="on">1 · Wi-Fi</div><div id="tabBrowser">2 · Browser</div></div>
          <div class="qr-card">
            <div class="qr-frame">{qr}</div>
            <div style="font-size:9.5px;color:#AEAEB2" id="qrCaption">Scan Wi-Fi QR first</div>
            <div style="font-size:8.5px;color:#8E8E93;font-family:ui-monospace,Menlo,monospace" id="qrSub">SSID: AndroidShare_48</div>
          </div>
        </div>

        <!-- A3: Tabular Transfer -->
        <div class="panel hidden" id="andSend">
          <div class="tel-box">
            <div style="display:flex;justify-content:space-between;align-items:flex-end">
              <div class="pct-big" id="andPct">0%</div>
              <div style="text-align:right"><b id="andSpd" style="font-size:13px;color:#30D158;font-variant-numeric:tabular-nums">48.2 MB/s</b><div id="andEta" style="font-size:9px;color:#8E8E93;font-variant-numeric:tabular-nums">~2s left</div></div>
            </div>
            <div class="bar-t"><div class="bar-f" id="andFill"></div></div>
            <div style="font-size:9.5px;color:#8E8E93;font-variant-numeric:tabular-nums">Zero-copy · Range 206</div>
            <div class="rows-box" style="background:#2C2C2E;margin-top:6px">
              <div class="qrow"><div class="th live">JPG</div><div style="flex:1"><b><span class="dot" style="width:5px;height:5px;margin-right:4px"></span>IMG_4821.jpg</b><span class="badge-live">LIVE</span></div><span style="font-size:9px;color:#8E8E93;font-variant-numeric:tabular-nums">6.8 MB</span></div>
            </div>
          </div>
        </div>

        <!-- A4: Done -->
        <div class="panel hidden" id="andDone">
          <div class="tel-box" style="align-items:center;text-align:center">
            <div class="done-ring">✓</div>
            <b style="font-size:15.5px;font-weight:700">Transfer Complete</b>
            <span style="font-size:10px;color:#8E8E93">3 files sent at original quality</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Center Beam -->
    <div class="beam-label" id="beamLabel">QR / NFC</div>
    <div class="beam" id="beam"><div class="beam-line"></div><div class="beam-dot" id="beamDot"></div></div>

    <!-- iPhone Safari -->
    <div class="phone">
      <div class="phone-top"><span>9:41</span><span class="role em">IPHONE · SAFARI</span></div>
      <div class="screen">
        <!-- I1: Waiting -->
        <div class="panel" id="iosWait">
          <div class="url-bar"><span class="dot"></span> Camera / NFC ready</div>
          <div class="tel-box" style="align-items:center;text-align:center">
            <div style="width:50px;height:50px;border-radius:50%;background:rgba(48,209,88,0.14);color:#30D158;display:flex;align-items:center;justify-content:center;font-size:20px">◎</div>
            <b style="font-size:13.5px;font-weight:700">Point at QR or tap NFC</b>
            <span style="font-size:10px;color:#8E8E93">0 MB app install · opens in Safari</span>
          </div>
        </div>

        <!-- I2: Borderless iOS Cards + Sticky Bottom Bar -->
        <div class="panel hidden" id="iosOffer" style="inset:10px 10px 76px 10px">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div style="background:#1C1C1E;border-radius:16px;padding:10px 12px;display:flex;justify-content:space-between;align-items:center">
            <div><b style="font-size:11.5px;font-weight:700;display:block">Android wants to share</b><span style="font-size:9px;color:#8E8E93;font-variant-numeric:tabular-nums">3 files • 91.4 MB</span></div>
            <span class="act-mini em" style="font-size:8px">Original</span>
          </div>
          <div class="rows-box">
            <div class="qrow">
              <div class="th live">JPG<div class="live-orb hidden" id="liveOrb"></div></div>
              <div style="flex:1;min-width:0"><b>IMG_4821.jpg</b><div style="font-size:8.5px;color:#8E8E93">6.8 MB<span class="badge-live" id="liveToggle">LIVE</span></div></div>
              <span class="act-mini em">Save Live</span>
            </div>
            <div class="qrow">
              <div class="th">MP4</div>
              <div style="flex:1;min-width:0"><b>sunset-clip.mp4</b><div style="font-size:8.5px;color:#8E8E93">84.2 MB</div></div>
              <span class="act-mini">Download</span>
            </div>
            <div class="qrow">
              <div class="th">PDF</div>
              <div style="flex:1;min-width:0"><b>notes.pdf</b><div style="font-size:8.5px;color:#8E8E93">412 KB</div></div>
              <span class="act-mini">Download</span>
            </div>
          </div>
        </div>
        <div class="dock hidden" id="iosDock">
          <div class="btn-em" id="iosSaveAll" style="height:31px;font-size:10.5px;border-radius:10px">Save All (3 files • 1 Live)</div>
          <div class="dock-row"><div class="dock-sub">Close</div><div class="dock-sub" style="color:#30D158">Done</div></div>
        </div>

        <!-- I3: Progress -->
        <div class="panel hidden" id="iosProg">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="tel-box">
            <div style="display:flex;justify-content:space-between;align-items:flex-end">
              <div class="pct-big" id="iosPct">0%</div>
              <b style="font-size:13px;color:#30D158;font-variant-numeric:tabular-nums">48.2 MB/s</b>
            </div>
            <div class="bar-t"><div class="bar-f" id="iosFill"></div></div>
            <span style="font-size:9.5px;color:#8E8E93">Downloading originals • offline LAN</span>
          </div>
        </div>

        <!-- I4: Done -->
        <div class="panel hidden" id="iosDone">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="tel-box" style="align-items:center;text-align:center">
            <div class="done-ring">✓</div>
            <b style="font-size:14.5px;font-weight:700">Saved to Photos &amp; Files</b>
            <span style="font-size:9.5px;color:#8E8E93">1 Live Photo + 2 original files</span>
          </div>
        </div>

        <!-- iOS Bottom Sheet -->
        <div class="sheet-bg hidden" id="scModal">
          <div class="sheet">
            <div class="handle"></div>
            <div style="width:40px;height:40px;border-radius:50%;background:rgba(48,209,88,0.16);color:#30D158;display:flex;align-items:center;justify-content:center;font-size:16px">↗</div>
            <b style="font-size:14px;font-weight:700">AirBridgeLivePhoto</b>
            <span style="font-size:9.5px;color:#8E8E93">1-tap iOS Shortcut · offline after 1× setup</span>
            <div class="btn-em" style="width:100%;height:33px;font-size:10.5px;border-radius:11px">Save 1 Live Photo Now</div>
            <div style="font-size:9.5px;color:#8E8E93">Cancel</div>
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="caption" id="caption">1. AirDrop radar hero, symmetric Bento grid, and borderless OLED black canvas</div>
</div>

<script>
window.setTime = function(t) {{
  const show = (id, cond) => document.getElementById(id).classList.toggle('hidden', !cond);
  const step = (idx) => {{
    for (let i = 1; i <= 5; i++) document.getElementById('sp' + i).classList.toggle('on', i === idx);
  }};
  const beam = document.getElementById('beam');
  const beamLabel = document.getElementById('beamLabel');
  const beamDot = document.getElementById('beamDot');
  const caption = document.getElementById('caption');

  // Animate 3 concentric radar rings continuously
  const rBase = (t / 3.2) % 1;
  ['rr1','rr2','rr3'].forEach((id, i) => {{
    const p = (rBase + i / 3) % 1;
    const e = 1 - Math.pow(1 - p, 2.2);
    const sz = 46 + 62 * e;
    const el = document.getElementById(id);
    el.style.width = sz + 'px';
    el.style.height = sz + 'px';
    el.style.opacity = ((1 - e) * 0.44).toFixed(3);
  }});

  ['andHome','andSendSheet','andQr','andSend','andDone','iosWait','iosOffer','iosDock','iosProg','iosDone','scModal','liveOrb']
    .forEach(id => show(id, false));
  document.getElementById('andSendCard').style.transform = 'scale(1)';
  document.getElementById('iosSaveAll').style.transform = 'scale(1)';
  document.getElementById('tabWifi').className = 'on';
  document.getElementById('tabBrowser').className = '';
  document.getElementById('qrCaption').textContent = 'Scan Wi-Fi QR first';
  document.getElementById('qrSub').textContent = 'SSID: AndroidShare_48';
  document.getElementById('andSpd').textContent = '48.2 MB/s';
  document.getElementById('andEta').textContent = '~2s left';
  document.getElementById('liveToggle').style.background = 'rgba(48,209,88,0.18)';

  if (t < 1.5) {{
    step(1); show('andHome', true); show('iosWait', true);
    beam.style.opacity = '0.2'; beamLabel.style.opacity = '0';
    if (t > 1.05 && t < 1.4) document.getElementById('andSendCard').style.transform = 'scale(0.95)';
    caption.textContent = '1. AirDrop radar hero, symmetric Bento grid & single history pill on OLED black';
  }} else if (t < 2.6) {{
    step(1); show('andHome', true); show('andSendSheet', true); show('iosWait', true);
    beam.style.opacity = '0.3'; beamLabel.style.opacity = '0';
    caption.textContent = '2. Tap Send → native iOS Bottom Sheet picks Photos & Videos or Browse Files';
  }} else if (t < 4.4) {{
    step(2); show('andQr', true); show('iosWait', true);
    const p = (t - 2.6) / 1.8;
    if (p > 0.5) {{
      document.getElementById('tabWifi').className = '';
      document.getElementById('tabBrowser').className = 'on';
      document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
      document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    }}
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'QR / NFC';
    beamDot.style.left = ((p * 2 % 1) * 94) + 'px';
    caption.textContent = '3. Apple Wallet Pass QR with sliding iOS Segmented Control';
  }} else if (t < 6.2) {{
    step(3); show('andQr', true); show('iosOffer', true); show('iosDock', true);
    document.getElementById('tabWifi').className = '';
    document.getElementById('tabBrowser').className = 'on';
    document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
    document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    beam.style.opacity = '0.7'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'HTTP LAN';
    beamDot.style.left = '46px';
    caption.textContent = '4. Borderless iOS Safari cards + one-hand Sticky Floating Bottom Bar';
  }} else if (t < 7.8) {{
    step(3); show('andQr', true); show('iosOffer', true); show('iosDock', true);
    document.getElementById('tabWifi').className = '';
    document.getElementById('tabBrowser').className = 'on';
    document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
    document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    beam.style.opacity = '0.85'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE PREVIEW';
    beamDot.style.left = '70px';
    const u = (t - 6.2) / 1.6;
    show('liveOrb', true);
    document.getElementById('liveOrb').style.left = (4 + 8 * Math.sin(u * Math.PI * 2)) + 'px';
    document.getElementById('liveOrb').style.top = (4 + 5 * Math.cos(u * Math.PI * 2)) + 'px';
    document.getElementById('liveToggle').style.background = 'rgba(48,209,88,0.48)';
    if (t > 7.25 && t < 7.65) document.getElementById('iosSaveAll').style.transform = 'scale(0.95)';
    caption.textContent = '5. Smooth LIVE opacity preview, then tap Save All in the sticky dock';
  }} else if (t < 9.5) {{
    step(4); show('andSend', true); show('iosProg', true);
    const p = Math.min(1, Math.max(0, (t - 7.8) / 1.65));
    const eased = 1 - Math.pow(1 - p, 2.1);
    const pct = Math.round(eased * 100);
    document.getElementById('andPct').textContent = pct + '%';
    document.getElementById('iosPct').textContent = pct + '%';
    document.getElementById('andFill').style.width = pct + '%';
    document.getElementById('iosFill').style.width = pct + '%';
    beam.style.opacity = '1'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'ZERO-COPY';
    beamDot.style.left = ((p * 4 % 1) * 94) + 'px';
    caption.textContent = '6. Bold tabular speed & percentage with smooth iOS Green progress';
  }} else if (t < 10.8) {{
    step(5); show('andSend', true); show('iosOffer', true); show('scModal', true);
    document.getElementById('andPct').textContent = '100%';
    document.getElementById('andFill').style.width = '100%';
    document.getElementById('andSpd').textContent = 'Sent';
    document.getElementById('andEta').textContent = '0s left';
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE SHEET';
    beamDot.style.left = '94px';
    caption.textContent = '7. iOS Bottom Sheet launches AirBridgeLivePhoto — 100% offline after setup';
  }} else {{
    step(5); show('andDone', true); show('iosDone', true);
    beam.style.opacity = '0.25'; beamLabel.style.opacity = '0';
    caption.textContent = 'Done — native Live Photo in Photos & byte-identical originals';
  }}
}};
window.setTime(0);
</script>
</body>
</html>"""


def main() -> None:
    logo = logo_data_uri()
    out_showcase = ASSETS / "feature-showcase.png"
    out_demo = ASSETS / "demo.gif"

    with tempfile.TemporaryDirectory(prefix="airbridge_assets_") as tmp:
        tmp_path = Path(tmp)
        showcase_file = tmp_path / "showcase.html"
        demo_file = tmp_path / "demo.html"
        showcase_file.write_text(showcase_html(logo), encoding="utf-8")
        demo_file.write_text(demo_html(logo), encoding="utf-8")

        frames_dir = tmp_path / "frames"
        frames_dir.mkdir()

        with sync_playwright() as p:
            browser = p.chromium.launch()
            page = browser.new_page(viewport={"width": 1440, "height": 1280}, device_scale_factor=1)
            page.goto(showcase_file.as_uri(), wait_until="load")
            page.wait_for_timeout(120)
            page.screenshot(path=str(out_showcase))

            dpage = browser.new_page(viewport={"width": 960, "height": 540}, device_scale_factor=1)
            dpage.goto(demo_file.as_uri(), wait_until="load")
            fps = 15
            duration = 12.0
            total = int(fps * duration)
            for i in range(total):
                dpage.evaluate(f"window.setTime({i / fps:.4f})")
                dpage.screenshot(path=str(frames_dir / f"f_{i:04d}.png"))
            browser.close()

        palette = tmp_path / "palette.png"
        subprocess.run(
            [
                shutil.which("ffmpeg") or "ffmpeg",
                "-y", "-v", "error",
                "-framerate", "15",
                "-i", str(frames_dir / "f_%04d.png"),
                "-vf", "palettegen=max_colors=128:stats_mode=diff",
                str(palette),
            ],
            check=True,
        )
        subprocess.run(
            [
                shutil.which("ffmpeg") or "ffmpeg",
                "-y", "-v", "error",
                "-framerate", "15",
                "-i", str(frames_dir / "f_%04d.png"),
                "-i", str(palette),
                "-lavfi", "paletteuse=dither=bayer:bayer_scale=3",
                "-loop", "0",
                str(out_demo),
            ],
            check=True,
        )

    print(f"Generated {out_showcase} ({out_showcase.stat().st_size:,} bytes)")
    print(f"Generated {out_demo} ({out_demo.stat().st_size:,} bytes)")


if __name__ == "__main__":
    main()
