#!/usr/bin/env python3
"""Regenerate AirBridge v2.3.0 (Apple HIG & Linear Redesign) showcase assets offline.

Outputs:
  - docs/assets/feature-showcase.png (1440x1280)
  - docs/assets/demo.gif (960x540, 15 fps, 12s, palette-optimized)

100% offline: embeds docs/assets/logo.png as base64 and uses only local system fonts
and inline SVG icons. Zero neon gradients or fabricated HTTPS/speed badges.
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


def fake_qr_svg(size: int = 126) -> str:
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
                rects.append(f'<rect x="{c}" y="{r}" width="1.02" height="1.02" rx="0.14"/>')
    return (
        f'<svg viewBox="-1.5 -1.5 {n + 3} {n + 3}" width="{size}" height="{size}" '
        'xmlns="http://www.w3.org/2000/svg">'
        f'<rect x="-1.5" y="-1.5" width="{n + 3}" height="{n + 3}" rx="1.4" fill="#FFFFFF"/>'
        f'<g fill="#09090B">{"".join(rects)}</g></svg>'
    )


def showcase_html(logo: str) -> str:
    qr = fake_qr_svg(120)
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<style>
  * {{ box-sizing: border-box; margin: 0; padding: 0; }}
  html, body {{
    width: 1440px; height: 1280px; overflow: hidden;
    background: #09090B;
    color: #FAFAFA;
    font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "SF Pro Text", "Inter", system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .canvas {{
    width: 1440px; height: 1280px;
    padding: 48px 54px 40px;
    display: flex; flex-direction: column;
    background: #09090B;
  }}
  .topbar {{
    display: flex; align-items: center; justify-content: space-between;
    padding-bottom: 24px;
    border-bottom: 1px solid rgba(255,255,255,0.08);
    margin-bottom: 28px;
  }}
  .brand {{ display: flex; align-items: center; gap: 14px; }}
  .brand img {{ width: 46px; height: 46px; border-radius: 12px; }}
  .brand h1 {{ font-size: 30px; font-weight: 600; letter-spacing: -0.03em; line-height: 1.1; }}
  .brand p {{ font-size: 14.5px; color: #A1A1AA; margin-top: 3px; }}
  .top-tag {{
    display: inline-flex; align-items: center; gap: 8px;
    padding: 7px 14px; border-radius: 999px;
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    color: #A1A1AA; font-size: 12px; font-weight: 600; letter-spacing: 0.02em;
  }}
  .dot {{ width: 7px; height: 7px; border-radius: 50%; background: #10B981; display: inline-block; flex: none; }}
  .grid {{
    display: grid; grid-template-columns: 1fr 1fr; grid-template-rows: 1fr 1fr;
    gap: 20px; flex: 1;
  }}
  .card {{
    background: #111113;
    border: 1px solid rgba(255,255,255,0.08);
    border-radius: 24px;
    padding: 26px 28px;
    display: flex; flex-direction: column;
    overflow: hidden;
  }}
  .card-meta {{
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 8px;
  }}
  .kicker {{
    font-size: 11px; font-weight: 600; letter-spacing: 0.06em;
    color: #34D399;
  }}
  .kicker.muted {{ color: #71717A; }}
  .card h2 {{ font-size: 22px; font-weight: 600; letter-spacing: -0.025em; margin-bottom: 6px; }}
  .card-desc {{ font-size: 13.5px; color: #A1A1AA; line-height: 1.45; margin-bottom: 18px; }}
  .stage {{
    flex: 1; background: #09090B;
    border: 1px solid rgba(255,255,255,0.06);
    border-radius: 18px;
    padding: 18px;
    display: flex; flex-direction: column; justify-content: center; gap: 10px;
    position: relative;
  }}
  /* Card 1: Home Hero Cards */
  .cmd-top {{ display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; }}
  .dev-pill {{
    display: inline-flex; align-items: center; gap: 8px;
    padding: 6px 12px; border-radius: 999px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    font-size: 12.5px; font-weight: 500;
  }}
  .icon-btns {{ display: flex; gap: 6px; }}
  .ico-sq {{
    width: 32px; height: 32px; border-radius: 10px;
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    color: #A1A1AA; display: flex; align-items: center; justify-content: center; font-size: 13px;
  }}
  .hero-send {{
    background: #111513; border: 1px solid rgba(16,185,129,0.28);
    border-radius: 18px; padding: 16px;
    display: flex; flex-direction: column; gap: 10px;
  }}
  .hs-head {{ display: flex; justify-content: space-between; align-items: center; }}
  .hs-ico {{
    width: 36px; height: 36px; border-radius: 11px;
    background: rgba(16,185,129,0.12); border: 1px solid rgba(16,185,129,0.26);
    color: #34D399; display: flex; align-items: center; justify-content: center; font-size: 16px; font-weight: 600;
  }}
  .pill-muted {{
    padding: 4px 10px; border-radius: 999px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    font-size: 11px; color: #A1A1AA; font-weight: 500; font-variant-numeric: tabular-nums;
  }}
  .hero-title {{ font-size: 20px; font-weight: 600; letter-spacing: -0.025em; }}
  .hero-sub {{ font-size: 12.5px; color: #A1A1AA; margin-top: 2px; }}
  .btn-em {{
    height: 42px; border-radius: 12px;
    background: #10B981; color: #042117;
    font-size: 13.5px; font-weight: 600;
    display: flex; align-items: center; justify-content: center;
  }}
  .btn-outline {{
    height: 38px; border-radius: 12px;
    border: 1px solid rgba(255,255,255,0.10); color: #FAFAFA;
    font-size: 13px; font-weight: 500;
    display: flex; align-items: center; justify-content: center;
  }}
  .hero-recv {{
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 18px; padding: 13px 16px;
    display: flex; align-items: center; gap: 12px;
  }}
  .hr-ico {{
    width: 36px; height: 36px; border-radius: 11px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    color: #FAFAFA; display: flex; align-items: center; justify-content: center; font-size: 15px;
  }}
  /* Card 2: Safari Glass Header + File Rows + Sticky Bar + Bottom Sheet */
  .url-bar {{
    display: flex; align-items: center; gap: 7px;
    padding: 6px 11px; border-radius: 999px;
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    font-size: 11px; color: #A1A1AA; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }}
  .glass-hdr {{
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 14px; padding: 12px 14px;
    display: flex; justify-content: space-between; align-items: center;
  }}
  .gh-l b {{ font-size: 14px; font-weight: 600; display: block; }}
  .gh-l span {{ font-size: 11.5px; color: #A1A1AA; font-variant-numeric: tabular-nums; }}
  .rows-box {{
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 14px; padding: 2px 12px;
  }}
  .frow {{
    display: flex; align-items: center; gap: 10px;
    padding: 9px 0; border-bottom: 1px solid rgba(255,255,255,0.06);
  }}
  .frow:last-child {{ border-bottom: none; }}
  .th {{
    width: 34px; height: 34px; border-radius: 9px; flex: none;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    display: flex; align-items: center; justify-content: center;
    font-size: 9px; font-weight: 700; color: #A1A1AA;
  }}
  .th.live {{ background: rgba(16,185,129,0.12); border-color: rgba(16,185,129,0.28); color: #34D399; }}
  .fr-meta {{ flex: 1; min-width: 0; }}
  .fr-meta b {{ font-size: 12.5px; font-weight: 500; display: block; }}
  .fr-meta span {{ font-size: 11px; color: #71717A; font-variant-numeric: tabular-nums; }}
  .badge-live {{
    padding: 1.5px 6px; border-radius: 999px;
    background: rgba(16,185,129,0.14); border: 1px solid rgba(16,185,129,0.32);
    color: #34D399; font-size: 9px; font-weight: 700; letter-spacing: 0.05em; margin-left: 5px;
  }}
  .act-pill {{
    padding: 5px 10px; border-radius: 9px; font-size: 11px; font-weight: 600;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08); color: #FAFAFA;
  }}
  .act-pill.em {{ background: rgba(16,185,129,0.14); border-color: rgba(16,185,129,0.30); color: #34D399; }}
  .sticky-mock {{
    margin-top: auto;
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 14px; padding: 9px;
    display: flex; gap: 8px;
  }}
  .sheet-inset {{
    position: absolute; right: 18px; bottom: 68px; width: 224px;
    background: #141417; border: 1px solid rgba(16,185,129,0.34);
    border-radius: 16px 16px 12px 12px; padding: 8px 12px 11px;
  }}
  .handle {{ width: 28px; height: 3.5px; border-radius: 999px; background: rgba(255,255,255,0.22); margin: 0 auto 8px; }}
  .sheet-inset b {{ font-size: 11.5px; font-weight: 600; display: block; color: #FAFAFA; }}
  .sheet-inset span {{ font-size: 10px; color: #34D399; }}
  /* Card 3: Boarding-Pass QR */
  .step-tabs {{
    display: grid; grid-template-columns: 1fr 1fr; gap: 4px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 11px; padding: 3px; width: 260px; margin: 0 auto;
    font-size: 11.5px; font-weight: 600; text-align: center;
  }}
  .step-tabs .on {{ background: #27272A; color: #FAFAFA; padding: 6px 0; border-radius: 8px; }}
  .step-tabs .off {{ color: #71717A; padding: 6px 0; }}
  .qr-row {{ display: flex; align-items: center; gap: 22px; justify-content: center; margin-top: 6px; }}
  .qr-frame {{ padding: 11px; border-radius: 18px; background: #FFFFFF; border: 1px solid rgba(255,255,255,0.12); flex: none; }}
  .qr-side {{ display: flex; flex-direction: column; gap: 9px; max-width: 290px; }}
  .qr-side p {{ font-size: 13px; color: #A1A1AA; line-height: 1.44; }}
  .mono-pill {{
    padding: 6px 11px; border-radius: 999px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    font-size: 11px; color: #FAFAFA; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
    align-self: flex-start;
  }}
  /* Card 4: Linear Telemetry + Security */
  .tel-head {{ display: flex; justify-content: space-between; align-items: flex-end; }}
  .tel-pct {{ font-size: 46px; font-weight: 600; letter-spacing: -0.04em; line-height: 1; font-variant-numeric: tabular-nums; }}
  .tel-spd {{ text-align: right; }}
  .tel-spd b {{ font-size: 18px; font-weight: 600; color: #34D399; font-variant-numeric: tabular-nums; display: block; }}
  .tel-spd span {{ font-size: 11.5px; color: #71717A; font-variant-numeric: tabular-nums; }}
  .bar-track {{ height: 5px; border-radius: 999px; background: #18181B; overflow: hidden; margin: 6px 0 4px; }}
  .bar-fill {{ width: 86%; height: 100%; background: #10B981; border-radius: 999px; }}
  .chip-grid {{ display: flex; flex-wrap: wrap; gap: 7px; margin-top: 8px; }}
  .sec-chip {{
    padding: 6px 10px; border-radius: 9px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    font-size: 11.5px; font-weight: 500; color: #A1A1AA;
  }}
  .sec-chip.em {{ background: rgba(16,185,129,0.10); border-color: rgba(16,185,129,0.26); color: #34D399; }}
  .footer {{
    margin-top: 20px; display: flex; justify-content: space-between;
    font-size: 12px; color: #71717A;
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
        <p>Offline, original-quality transfer — redesigned with Apple HIG &amp; Linear precision</p>
      </div>
    </div>
    <div class="top-tag"><span class="dot"></span> v2.3.0 · OBSIDIAN ZINC &amp; EMERALD</div>
  </div>

  <div class="grid">
    <!-- Card 1 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">HOME · THUMB-ZONE ERGONOMICS</span><span class="kicker muted">ANDROID</span></div>
      <h2>Command Header &amp; Hero Action Cards</h2>
      <div class="card-desc">Clean Obsidian Zinc canvas with a pulsing device identity pill, primary Send card, and translucent Receive card built for effortless one-hand reach.</div>
      <div class="stage">
        <div class="cmd-top">
          <div class="dev-pill"><span class="dot"></span> Android Phone</div>
          <div class="icon-btns"><div class="ico-sq">↺</div><div class="ico-sq">⚙</div></div>
        </div>
        <div class="hero-send">
          <div class="hs-head">
            <div class="hs-ico">↗</div>
            <span class="pill-muted">0% Compression</span>
          </div>
          <div>
            <div class="hero-title">Send Files</div>
            <div class="hero-sub">Original photos, videos &amp; Motion Photos</div>
          </div>
          <div class="btn-em">Pick Photos &amp; Videos</div>
          <div class="btn-outline">Pick Any File Type</div>
        </div>
        <div class="hero-recv">
          <div class="hr-ico">↙</div>
          <div style="flex:1"><b style="font-size:14.5px;font-weight:600">Receive Files</b><div class="hero-sub">Scan QR or tap NFC from any browser</div></div>
          <span style="color:#71717A;font-size:16px">›</span>
        </div>
      </div>
    </div>

    <!-- Card 2 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">SAFARI · LIVE PHOTO</span><span class="kicker muted">WEB CLIENT</span></div>
      <h2>Glass Header, Sticky Bar &amp; iOS Sheet</h2>
      <div class="card-desc">Minimalist session header, refined file rows with smooth LIVE preview, sticky bottom dock, and an iOS Bottom Sheet for 1-tap AirBridgeLivePhoto handoff.</div>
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
          <div class="btn-em" style="flex:1;height:36px;font-size:12.5px">Save All (3 files • 1 Live)</div>
        </div>
      </div>
    </div>

    <!-- Card 3 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">CONNECTION · WALLET CARD</span><span class="kicker muted">NO ROUTER</span></div>
      <h2>Boarding-Pass QR &amp; 2-Step Switcher</h2>
      <div class="card-desc">One focused QR card with hairline borders, live 5 GHz &amp; NFC Ready pills, and a smooth sliding segmented tab between Wi-Fi and Browser QR.</div>
      <div class="stage">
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
            <div class="pill-muted" style="align-self:flex-start">Can't see Wi-Fi? Use 2.4 GHz</div>
          </div>
        </div>
      </div>
    </div>

    <!-- Card 4 -->
    <div class="card">
      <div class="card-meta"><span class="kicker">TRANSFER &amp; SECURITY</span><span class="kicker muted">TABULAR TELEMETRY</span></div>
      <h2>Linear Progress &amp; Zero-Copy CSP</h2>
      <div class="card-desc">Large tabular speed and percentage readouts, razor-thin 5px Emerald progress track, LIVE file badges, strict CSP nonces, and zero inline style attributes.</div>
      <div class="stage">
        <div class="tel-head">
          <div class="tel-pct">86%</div>
          <div class="tel-spd"><b>48.2 MB/s</b><span>~2s left</span></div>
        </div>
        <div class="bar-track"><div class="bar-fill"></div></div>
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
          <span class="sec-chip">Zero inline style</span>
        </div>
      </div>
    </div>
  </div>

  <div class="footer">
    <span>Illustrative UI preview rendered offline from the shipped v2.3.0 Apple &amp; Linear design tokens</span>
    <span>Example telemetry shown · not a hardware benchmark</span>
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
    background: #09090B; color: #FAFAFA;
    font-family: -apple-system, BlinkMacSystemFont, "SF Pro Display", "SF Pro Text", "Inter", system-ui, sans-serif;
    -webkit-font-smoothing: antialiased;
  }}
  .stage {{
    width: 960px; height: 540px;
    padding: 20px 32px 16px;
    background: #09090B;
    display: flex; flex-direction: column;
  }}
  .top {{
    display: flex; align-items: center; justify-content: space-between;
    padding-bottom: 12px; border-bottom: 1px solid rgba(255,255,255,0.08);
    margin-bottom: 14px;
  }}
  .brand {{ display: flex; align-items: center; gap: 10px; }}
  .brand img {{ width: 28px; height: 28px; border-radius: 8px; }}
  .brand b {{ font-size: 16px; font-weight: 600; letter-spacing: -0.02em; }}
  .brand span {{ font-size: 11.5px; color: #71717A; margin-left: 4px; }}
  .steps {{ display: flex; gap: 5px; }}
  .step-pill {{
    padding: 4px 9px; border-radius: 999px; font-size: 10px; font-weight: 600;
    background: #111113; color: #71717A; border: 1px solid rgba(255,255,255,0.08);
  }}
  .step-pill.on {{
    background: rgba(16,185,129,0.12); color: #34D399; border-color: rgba(16,185,129,0.34);
  }}
  .devices {{
    flex: 1; display: flex; align-items: center; justify-content: center; gap: 102px; position: relative;
  }}
  .phone {{
    width: 304px; height: 432px; border-radius: 32px;
    background: #111113; border: 1px solid rgba(255,255,255,0.10);
    padding: 13px; display: flex; flex-direction: column; position: relative; overflow: hidden;
  }}
  .phone-top {{
    display: flex; justify-content: space-between; align-items: center;
    font-size: 10px; font-weight: 600; color: #71717A; margin-bottom: 9px; padding: 0 4px;
    font-variant-numeric: tabular-nums;
  }}
  .role {{ padding: 2.5px 8px; border-radius: 999px; font-size: 9px; font-weight: 600; background: #18181B; border: 1px solid rgba(255,255,255,0.08); color: #A1A1AA; letter-spacing: 0.04em; }}
  .role.em {{ color: #34D399; border-color: rgba(16,185,129,0.28); }}
  .screen {{
    flex: 1; border-radius: 22px; background: #09090B;
    border: 1px solid rgba(255,255,255,0.07);
    position: relative; overflow: hidden;
  }}
  .panel {{ position: absolute; inset: 12px; display: flex; flex-direction: column; gap: 9px; }}
  .hidden {{ opacity: 0; pointer-events: none; }}
  .dot {{ width: 6px; height: 6px; border-radius: 50%; background: #10B981; display: inline-block; flex: none; }}
  .dev-pill {{
    display: inline-flex; align-items: center; gap: 6px; align-self: flex-start;
    padding: 4px 10px; border-radius: 999px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08); font-size: 10.5px; color: #FAFAFA;
  }}
  .hero-send {{
    background: #111513; border: 1px solid rgba(16,185,129,0.28);
    border-radius: 16px; padding: 12px; display: flex; flex-direction: column; gap: 8px;
  }}
  .hero-recv {{
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 16px; padding: 10px 12px; display: flex; align-items: center; gap: 10px;
  }}
  .btn-em {{
    height: 36px; border-radius: 10px; background: #10B981; color: #042117;
    font-size: 11.5px; font-weight: 600; display: flex; align-items: center; justify-content: center;
  }}
  .btn-out {{
    height: 32px; border-radius: 10px; border: 1px solid rgba(255,255,255,0.10); color: #FAFAFA;
    font-size: 11px; font-weight: 500; display: flex; align-items: center; justify-content: center;
  }}
  .seg {{
    display: grid; grid-template-columns: 1fr 1fr; padding: 2.5px; border-radius: 10px;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    font-size: 10px; font-weight: 600; text-align: center;
  }}
  .seg div {{ padding: 4px 0; border-radius: 7.5px; color: #71717A; }}
  .seg div.on {{ background: #27272A; color: #FAFAFA; }}
  .qr-card {{
    flex: 1; background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 16px; padding: 12px;
    display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 8px;
  }}
  .qr-frame {{ padding: 8px; border-radius: 14px; background: #FFFFFF; }}
  .url-bar {{
    display: flex; align-items: center; gap: 6px; padding: 5px 9px;
    border-radius: 999px; background: #111113; border: 1px solid rgba(255,255,255,0.08);
    font-size: 9px; color: #A1A1AA; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; white-space: nowrap; overflow: hidden;
  }}
  .rows-box {{
    background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 14px; padding: 2px 10px;
  }}
  .qrow {{
    display: flex; align-items: center; gap: 8px; padding: 7.5px 0;
    border-bottom: 1px solid rgba(255,255,255,0.06); font-size: 10.5px;
  }}
  .qrow:last-child {{ border-bottom: none; }}
  .th {{
    width: 28px; height: 28px; border-radius: 7px; flex: none;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    display: flex; align-items: center; justify-content: center;
    font-size: 7.5px; font-weight: 700; color: #A1A1AA; position: relative; overflow: hidden;
  }}
  .th.live {{ background: rgba(16,185,129,0.14); border-color: rgba(16,185,129,0.32); color: #34D399; }}
  .badge-live {{
    padding: 1px 4.5px; border-radius: 999px; font-size: 7.5px; font-weight: 700;
    background: rgba(16,185,129,0.14); border: 1px solid rgba(16,185,129,0.34); color: #34D399; margin-left: 3px;
  }}
  .act-mini {{
    padding: 4px 7px; border-radius: 7px; font-size: 9px; font-weight: 600;
    background: #18181B; border: 1px solid rgba(255,255,255,0.08); color: #FAFAFA; white-space: nowrap;
  }}
  .act-mini.em {{ background: rgba(16,185,129,0.14); border-color: rgba(16,185,129,0.30); color: #34D399; }}
  .dock {{
    position: absolute; left: 0; right: 0; bottom: 0;
    background: rgba(17,17,19,0.94); border-top: 1px solid rgba(255,255,255,0.08);
    padding: 8px 10px 9px; display: flex; flex-direction: column; gap: 5px;
  }}
  .dock-row {{ display: grid; grid-template-columns: 1fr 1.6fr; gap: 6px; }}
  .dock-sub {{
    height: 26px; border-radius: 8px; background: #18181B; border: 1px solid rgba(255,255,255,0.08);
    color: #A1A1AA; font-size: 9.5px; font-weight: 600; display: flex; align-items: center; justify-content: center;
  }}
  .beam {{
    position: absolute; left: 50%; top: 50%; width: 102px; height: 1.5px;
    transform: translate(-50%, -50%); pointer-events: none;
  }}
  .beam-line {{ position: absolute; inset: 0; background: rgba(16,185,129,0.45); }}
  .beam-dot {{ position: absolute; top: -3px; width: 7.5px; height: 7.5px; border-radius: 50%; background: #10B981; }}
  .beam-label {{
    position: absolute; left: 50%; top: 50%; z-index: 5;
    transform: translate(-50%, -26px);
    padding: 3px 8px; border-radius: 999px;
    background: #111113; border: 1px solid rgba(16,185,129,0.32);
    font-size: 8px; font-weight: 700; color: #34D399; letter-spacing: 0.05em; white-space: nowrap;
  }}
  .tel-box {{
    flex: 1; background: #111113; border: 1px solid rgba(255,255,255,0.08);
    border-radius: 16px; padding: 16px; display: flex; flex-direction: column; justify-content: center; gap: 10px;
  }}
  .pct-big {{ font-size: 38px; font-weight: 600; letter-spacing: -0.04em; font-variant-numeric: tabular-nums; line-height: 1; }}
  .bar-t {{ height: 4px; border-radius: 999px; background: #18181B; overflow: hidden; }}
  .bar-f {{ height: 100%; width: 0%; background: #10B981; border-radius: 999px; }}
  .done-ring {{
    width: 56px; height: 56px; border-radius: 50%;
    background: rgba(16,185,129,0.12); border: 1.5px solid #10B981;
    color: #34D399; font-size: 26px; display: flex; align-items: center; justify-content: center;
  }}
  .sheet-bg {{
    position: absolute; inset: 0; background: rgba(0,0,0,0.58);
    display: flex; align-items: flex-end;
  }}
  .sheet {{
    width: 100%; background: #111113; border-top: 1px solid rgba(255,255,255,0.12);
    border-radius: 20px 20px 0 0; padding: 8px 14px 16px;
    display: flex; flex-direction: column; align-items: center; gap: 8px; text-align: center;
  }}
  .handle {{ width: 34px; height: 4px; border-radius: 999px; background: #52525B; margin-bottom: 4px; }}
  .live-orb {{
    position: absolute; width: 16px; height: 16px; border-radius: 50%;
    background: radial-gradient(circle, rgba(255,255,255,0.92), rgba(16,185,129,0));
    pointer-events: none;
  }}
  .caption {{
    text-align: center; font-size: 11.5px; color: #A1A1AA; margin-top: 10px; height: 16px; font-weight: 500;
  }}
</style>
</head>
<body>
<div class="stage">
  <div class="top">
    <div class="brand">
      <img src="{logo}" alt="AirBridge">
      <b>AirBridge</b><span>v2.3.0 · Apple &amp; Linear Redesign</span>
    </div>
    <div class="steps">
      <div class="step-pill" id="sp1">1 · Home</div>
      <div class="step-pill" id="sp2">2 · QR Tab</div>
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
        <!-- A1: Home Hero Cards -->
        <div class="panel" id="andHome" style="justify-content:space-between">
          <div>
            <div style="font-size:14px;font-weight:600;margin-bottom:6px">AirBridge</div>
            <div class="dev-pill"><span class="dot"></span> Android Phone</div>
          </div>
          <div style="display:flex;flex-direction:column;gap:9px">
            <div class="hero-send">
              <div style="display:flex;justify-content:space-between;align-items:center">
                <span style="color:#34D399;font-size:14px;font-weight:600">↗</span>
                <span style="font-size:9px;color:#A1A1AA;border:1px solid rgba(255,255,255,0.08);padding:2px 7px;border-radius:999px">0% Compression</span>
              </div>
              <b style="font-size:16px;font-weight:600;letter-spacing:-0.02em">Send Files</b>
              <div style="font-size:9.5px;color:#A1A1AA">Photos, videos &amp; Motion Photos</div>
              <div class="btn-em" id="andPickBtn">Pick Photos &amp; Videos</div>
              <div class="btn-out">Pick Any File Type</div>
            </div>
            <div class="hero-recv">
              <span style="font-size:13px">↙</span>
              <div style="flex:1"><b style="font-size:12px;font-weight:600">Receive Files</b><div style="font-size:9px;color:#71717A">From any browser</div></div>
              <span style="color:#71717A">›</span>
            </div>
          </div>
        </div>

        <!-- A2: Boarding-Pass QR -->
        <div class="panel hidden" id="andQr">
          <div style="display:flex;justify-content:center;gap:6px">
            <span class="dev-pill" style="font-size:9px;padding:3px 8px"><span class="dot"></span> 5 GHz</span>
            <span class="dev-pill" style="font-size:9px;padding:3px 8px;color:#34D399;border-color:rgba(16,185,129,0.28)">NFC Ready</span>
          </div>
          <div class="seg"><div id="tabWifi" class="on">1 · Wi-Fi</div><div id="tabBrowser">2 · Browser</div></div>
          <div class="qr-card">
            <div class="qr-frame">{qr}</div>
            <div style="font-size:9.5px;color:#A1A1AA" id="qrCaption">Scan Wi-Fi QR first</div>
            <div style="font-size:8.5px;color:#71717A;font-family:ui-monospace,Menlo,monospace" id="qrSub">SSID: AndroidShare_48</div>
          </div>
        </div>

        <!-- A3: Linear Transfer -->
        <div class="panel hidden" id="andSend">
          <div class="tel-box">
            <div style="display:flex;justify-content:space-between;align-items:flex-end">
              <div class="pct-big" id="andPct">0%</div>
              <div style="text-align:right"><b id="andSpd" style="font-size:13px;color:#34D399;font-variant-numeric:tabular-nums">48.2 MB/s</b><div id="andEta" style="font-size:9px;color:#71717A;font-variant-numeric:tabular-nums">~2s left</div></div>
            </div>
            <div class="bar-t"><div class="bar-f" id="andFill"></div></div>
            <div style="font-size:9.5px;color:#71717A;font-variant-numeric:tabular-nums">Zero-copy · Range 206</div>
            <div class="rows-box" style="margin-top:6px">
              <div class="qrow"><div class="th live">JPG</div><div style="flex:1"><b><span class="dot" style="width:5px;height:5px;margin-right:4px"></span>IMG_4821.jpg</b><span class="badge-live">LIVE</span></div><span style="font-size:9px;color:#71717A;font-variant-numeric:tabular-nums">6.8 MB</span></div>
            </div>
          </div>
        </div>

        <!-- A4: Done -->
        <div class="panel hidden" id="andDone">
          <div class="tel-box" style="align-items:center;text-align:center">
            <div class="done-ring">✓</div>
            <b style="font-size:15.5px;font-weight:600">Transfer Complete</b>
            <span style="font-size:10px;color:#71717A">3 files sent at original quality</span>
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
            <div style="width:48px;height:48px;border-radius:14px;border:1px dashed rgba(16,185,129,0.4);color:#34D399;display:flex;align-items:center;justify-content:center;font-size:20px">◎</div>
            <b style="font-size:13px;font-weight:600">Point at QR or tap NFC</b>
            <span style="font-size:10px;color:#71717A">0 MB app install · opens in Safari</span>
          </div>
        </div>

        <!-- I2: Minimalist Glass Header + Rows + Sticky Bottom Bar -->
        <div class="panel hidden" id="iosOffer" style="inset:10px 10px 76px 10px">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div style="background:#111113;border:1px solid rgba(255,255,255,0.08);border-radius:13px;padding:10px 11px;display:flex;justify-content:space-between;align-items:center">
            <div><b style="font-size:11.5px;font-weight:600;display:block">Android wants to share</b><span style="font-size:9px;color:#A1A1AA;font-variant-numeric:tabular-nums">3 files • 91.4 MB</span></div>
            <span class="act-mini em" style="font-size:8px">Original</span>
          </div>
          <div class="rows-box">
            <div class="qrow">
              <div class="th live">JPG<div class="live-orb hidden" id="liveOrb"></div></div>
              <div style="flex:1;min-width:0"><b>IMG_4821.jpg</b><div style="font-size:8.5px;color:#71717A">6.8 MB<span class="badge-live" id="liveToggle">LIVE</span></div></div>
              <span class="act-mini em">Save Live</span>
            </div>
            <div class="qrow">
              <div class="th">MP4</div>
              <div style="flex:1;min-width:0"><b>sunset-clip.mp4</b><div style="font-size:8.5px;color:#71717A">84.2 MB</div></div>
              <span class="act-mini">Download</span>
            </div>
            <div class="qrow">
              <div class="th">PDF</div>
              <div style="flex:1;min-width:0"><b>notes.pdf</b><div style="font-size:8.5px;color:#71717A">412 KB</div></div>
              <span class="act-mini">Download</span>
            </div>
          </div>
        </div>
        <div class="dock hidden" id="iosDock">
          <div class="btn-em" id="iosSaveAll" style="height:31px;font-size:10.5px;border-radius:9px">Save All (3 files • 1 Live)</div>
          <div class="dock-row"><div class="dock-sub">Close</div><div class="dock-sub" style="color:#34D399">Done</div></div>
        </div>

        <!-- I3: Progress -->
        <div class="panel hidden" id="iosProg">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="tel-box">
            <div style="display:flex;justify-content:space-between;align-items:flex-end">
              <div class="pct-big" id="iosPct">0%</div>
              <b style="font-size:13px;color:#34D399;font-variant-numeric:tabular-nums">48.2 MB/s</b>
            </div>
            <div class="bar-t"><div class="bar-f" id="iosFill"></div></div>
            <span style="font-size:9.5px;color:#71717A">Downloading originals • offline LAN</span>
          </div>
        </div>

        <!-- I4: Done -->
        <div class="panel hidden" id="iosDone">
          <div class="url-bar"><span class="dot"></span> http://192.168.43.1:8080/s/7k2m9q4x</div>
          <div class="tel-box" style="align-items:center;text-align:center">
            <div class="done-ring">✓</div>
            <b style="font-size:14.5px;font-weight:600">Saved to Photos &amp; Files</b>
            <span style="font-size:9.5px;color:#71717A">1 Live Photo + 2 original files</span>
          </div>
        </div>

        <!-- iOS Bottom Sheet -->
        <div class="sheet-bg hidden" id="scModal">
          <div class="sheet">
            <div class="handle"></div>
            <div style="width:36px;height:36px;border-radius:10px;background:rgba(16,185,129,0.14);border:1px solid rgba(16,185,129,0.32);color:#34D399;display:flex;align-items:center;justify-content:center;font-size:15px">↗</div>
            <b style="font-size:13.5px;font-weight:600">AirBridgeLivePhoto</b>
            <span style="font-size:9.5px;color:#A1A1AA">1-tap iOS Shortcut · offline after 1× setup</span>
            <div class="btn-em" style="width:100%;height:32px;font-size:10.5px;border-radius:9px">Save 1 Live Photo Now</div>
            <div style="font-size:9.5px;color:#71717A">Cancel</div>
          </div>
        </div>
      </div>
    </div>
  </div>

  <div class="caption" id="caption">Clean Obsidian Zinc home with thumb-zone Hero Action Cards</div>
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

  ['andHome','andQr','andSend','andDone','iosWait','iosOffer','iosDock','iosProg','iosDone','scModal','liveOrb']
    .forEach(id => show(id, false));
  document.getElementById('andPickBtn').style.transform = 'scale(1)';
  document.getElementById('iosSaveAll').style.transform = 'scale(1)';
  document.getElementById('tabWifi').className = 'on';
  document.getElementById('tabBrowser').className = '';
  document.getElementById('qrCaption').textContent = 'Scan Wi-Fi QR first';
  document.getElementById('qrSub').textContent = 'SSID: AndroidShare_48';
  document.getElementById('andSpd').textContent = '48.2 MB/s';
  document.getElementById('andEta').textContent = '~2s left';
  document.getElementById('liveToggle').style.background = 'rgba(16,185,129,0.14)';

  if (t < 1.8) {{
    step(1); show('andHome', true); show('iosWait', true);
    beam.style.opacity = '0.2'; beamLabel.style.opacity = '0';
    if (t > 1.25 && t < 1.6) document.getElementById('andPickBtn').style.transform = 'scale(0.96)';
    caption.textContent = '1. Thumb-zone Hero Action Cards on a neutral Obsidian Zinc canvas';
  }} else if (t < 3.8) {{
    step(2); show('andQr', true); show('iosWait', true);
    const p = (t - 1.8) / 2.0;
    if (p > 0.5) {{
      document.getElementById('tabWifi').className = '';
      document.getElementById('tabBrowser').className = 'on';
      document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
      document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    }}
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'QR / NFC';
    beamDot.style.left = ((p * 2 % 1) * 94) + 'px';
    caption.textContent = '2. Boarding-Pass QR with smooth 1 · Wi-Fi → 2 · Browser tab switcher';
  }} else if (t < 5.8) {{
    step(3); show('andQr', true); show('iosOffer', true); show('iosDock', true);
    document.getElementById('tabWifi').className = '';
    document.getElementById('tabBrowser').className = 'on';
    document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
    document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    beam.style.opacity = '0.7'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'HTTP LAN';
    beamDot.style.left = '46px';
    caption.textContent = '3. Minimalist Glass Header + Sticky Floating Bottom Action Bar in Safari';
  }} else if (t < 7.6) {{
    step(3); show('andQr', true); show('iosOffer', true); show('iosDock', true);
    document.getElementById('tabWifi').className = '';
    document.getElementById('tabBrowser').className = 'on';
    document.getElementById('qrCaption').textContent = 'Open link in Safari or tap NFC';
    document.getElementById('qrSub').textContent = 'http://192.168.43.1:8080/s/7k2m9q4x';
    beam.style.opacity = '0.85'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE PREVIEW';
    beamDot.style.left = '70px';
    const u = (t - 5.8) / 1.8;
    show('liveOrb', true);
    document.getElementById('liveOrb').style.left = (4 + 8 * Math.sin(u * Math.PI * 2)) + 'px';
    document.getElementById('liveOrb').style.top = (4 + 5 * Math.cos(u * Math.PI * 2)) + 'px';
    document.getElementById('liveToggle').style.background = 'rgba(16,185,129,0.42)';
    if (t > 7.05 && t < 7.45) document.getElementById('iosSaveAll').style.transform = 'scale(0.96)';
    caption.textContent = '4. Smooth LIVE opacity preview, then one-hand tap on Sticky Save All';
  }} else if (t < 9.4) {{
    step(4); show('andSend', true); show('iosProg', true);
    const p = Math.min(1, Math.max(0, (t - 7.6) / 1.75));
    const eased = 1 - Math.pow(1 - p, 2.1);
    const pct = Math.round(eased * 100);
    document.getElementById('andPct').textContent = pct + '%';
    document.getElementById('iosPct').textContent = pct + '%';
    document.getElementById('andFill').style.width = pct + '%';
    document.getElementById('iosFill').style.width = pct + '%';
    beam.style.opacity = '1'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'ZERO-COPY';
    beamDot.style.left = ((p * 4 % 1) * 94) + 'px';
    caption.textContent = '5. Tabular speed & percentage with razor-thin Linear Emerald progress';
  }} else if (t < 10.8) {{
    step(5); show('andSend', true); show('iosOffer', true); show('scModal', true);
    document.getElementById('andPct').textContent = '100%';
    document.getElementById('andFill').style.width = '100%';
    document.getElementById('andSpd').textContent = 'Sent';
    document.getElementById('andEta').textContent = '0s left';
    beam.style.opacity = '0.9'; beamLabel.style.opacity = '1'; beamLabel.textContent = 'LIVE SHEET';
    beamDot.style.left = '94px';
    caption.textContent = '6. iOS Bottom Sheet launches AirBridgeLivePhoto — 100% offline after setup';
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
    ASSETS.mkdir(parents=True, exist_ok=True)
    showcase_path = ASSETS / "feature-showcase.png"
    demo_path = ASSETS / "demo.gif"

    with tempfile.TemporaryDirectory(prefix="airbridge_v23_") as tmpdir:
        tmp = Path(tmpdir)
        frames_dir = tmp / "frames"
        frames_dir.mkdir()
        showcase_file = tmp / "showcase.html"
        demo_file = tmp / "demo.html"
        showcase_file.write_text(showcase_html(logo), encoding="utf-8")
        demo_file.write_text(demo_html(logo), encoding="utf-8")

        with sync_playwright() as p:
            browser = p.chromium.launch()
            page = browser.new_page(viewport={"width": 1440, "height": 1280}, device_scale_factor=1)
            page.goto(showcase_file.as_uri(), wait_until="load")
            page.wait_for_timeout(120)
            page.screenshot(path=str(showcase_path), full_page=False)
            page.close()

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
