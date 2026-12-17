#!/usr/bin/env python3
"""Builds dist/download.html: one self-contained page with the release jar inside it and one button.

The jar is embedded as base64, so the page works on its own wherever it is opened (also straight from
disk). Before the download starts, the page checks the jar's SHA-256 against the value written here.

    python3 tools/make_simple_download.py
"""
import base64
import hashlib
import html
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent
VERSION = re.search(r"^mod_version=(.+)$", (ROOT / "gradle.properties").read_text(), re.M).group(1).strip()
JAR_NAME = f"aqua-client-{VERSION}+mc1.21.11.jar"

PAGE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Download Aqua Client {version}</title>
<style>
  :root {{ color-scheme: dark; }}
  * {{ box-sizing: border-box; }}
  body {{ margin: 0; min-height: 100vh; display: grid; place-items: center; background: radial-gradient(ellipse at 70% 20%, #24242a 0%, #0b0b0d 60%);
         font: 15px/1.5 system-ui, -apple-system, "Segoe UI", Inter, sans-serif; color: #e9e9ee; }}
  main {{ width: min(440px, 92vw); padding: 36px 32px; border-radius: 18px; background: rgba(20,20,24,.86);
          border: 1px solid rgba(255,255,255,.08); box-shadow: 0 30px 80px rgba(0,0,0,.5); text-align: center; }}
  h1 {{ margin: 0 0 4px; font-size: 34px; letter-spacing: .32em; font-weight: 800; padding-left: .32em; }}
  p {{ margin: 6px 0; color: #a0a0aa; }}
  button {{ margin: 24px 0 12px; width: 100%; padding: 14px 18px; border: 0; border-radius: 12px; cursor: pointer;
            background: #f2f2f5; color: #0b0b0d; font: 600 16px system-ui, sans-serif; transition: transform .12s, background .12s; }}
  button:hover {{ background: #ffffff; transform: translateY(-1px); }}
  button:disabled {{ opacity: .6; cursor: default; transform: none; }}
  code {{ display: block; margin-top: 14px; font-size: 11px; color: #7a7a84; word-break: break-all; }}
  #status {{ min-height: 1.5em; font-size: 13px; }}
  ol {{ text-align: left; color: #b8b8c0; font-size: 13px; padding-left: 20px; margin: 18px 0 0; }}
</style>
</head>
<body>
<main>
  <h1>AQUA</h1>
  <p>Version {version} for Minecraft Java 1.21.11 (Fabric)</p>
  <button id="get">Download {jar}</button>
  <div id="status"></div>
  <ol>
    <li>Install Fabric Loader 0.20.1 or newer for 1.21.11, and Fabric API.</li>
    <li>Put the jar in your <b>mods</b> folder (remove any older Aqua jar first).</li>
    <li>Start the Fabric profile. Right Shift opens Aqua.</li>
  </ol>
  <code>SHA-256 {sha}</code>
</main>
<script>
const NAME = {name_js};
const SHA = "{sha}";
const DATA = "{data}";
document.getElementById("get").addEventListener("click", async () => {{
  const btn = document.getElementById("get"), status = document.getElementById("status");
  btn.disabled = true;
  try {{
    const bytes = Uint8Array.from(atob(DATA), c => c.charCodeAt(0));
    if (crypto && crypto.subtle) {{
      const digest = await crypto.subtle.digest("SHA-256", bytes);
      const hex = Array.from(new Uint8Array(digest)).map(b => b.toString(16).padStart(2, "0")).join("");
      if (hex !== SHA) {{ status.textContent = "The file in this page is damaged (checksum mismatch). Please get the page again."; return; }}
      status.textContent = "Checksum OK";
    }}
    const url = URL.createObjectURL(new Blob([bytes], {{ type: "application/java-archive" }}));
    const a = document.createElement("a");
    a.href = url; a.download = NAME; document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 10000);
  }} catch (e) {{
    status.textContent = "Download failed: " + e;
  }} finally {{
    btn.disabled = false;
  }}
}});
</script>
</body>
</html>
"""


def main():
    jar = (ROOT / "dist" / JAR_NAME).read_bytes()
    sha = hashlib.sha256(jar).hexdigest()
    page = PAGE.format(version=html.escape(VERSION), jar=html.escape(JAR_NAME), sha=sha,
                       name_js='"' + JAR_NAME.replace('"', '') + '"', data=base64.b64encode(jar).decode())
    out = ROOT / "dist" / "download.html"
    out.write_text(page, encoding="utf-8")
    print(f"Wrote {out.relative_to(ROOT)} ({len(page) / 1e6:.1f} MB, jar SHA-256 {sha})")


if __name__ == "__main__":
    main()
