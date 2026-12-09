#!/usr/bin/env python3
"""Builds dist/index.html: a single-file download page with the release jar embedded in it.

The jar is stored inside the page (base64) so the page works on its own, wherever it is opened or
hosted. The page checks the SHA-256 of the embedded jar before the download starts.

    python3 tools/make_download_page.py
"""
import base64
import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
JAR_NAME = "aqua-client-1.0.0+mc1.21.11.jar"
# Screenshots in the page's gallery, in order (from the in-game test run).
SHOTS = [
    "docs/screenshots/redesign/m2-wide-01-orbit.jpg",
    "docs/screenshots/redesign/m2-wide-02-grid.jpg",
    "docs/screenshots/redesign/m2-wide-06-sheet-preview.jpg",
    "docs/screenshots/redesign/m3-03-hud-custom-red-accent.jpg",
    "docs/screenshots/redesign/m3-10-editor-element-settings.jpg",
]
# The client's own UI typeface (SIL Open Font License, see the fonts folder).
FONTS = {"@@FONT_REGULAR@@": "Inter-Regular.ttf", "@@FONT_BOLD@@": "Inter-Bold.ttf"}


def main() -> None:
    jar = (ROOT / "dist" / JAR_NAME).read_bytes()
    sha = hashlib.sha256(jar).hexdigest()
    recorded = (ROOT / "dist" / (JAR_NAME + ".sha256")).read_text().split()[0]
    if sha != recorded:
        raise SystemExit(f"dist/{JAR_NAME}.sha256 does not match the jar ({recorded} != {sha})")
    data = base64.b64encode(jar).decode()
    wrapped = "\n".join(data[i:i + 120] for i in range(0, len(data), 120))
    page = (ROOT / "tools" / "download_page.template.html").read_text()
    def b64(path: str) -> str:
        return base64.b64encode((ROOT / path).read_bytes()).decode()

    page = (page.replace("@@JARDATA@@", wrapped)
                .replace("@@LOGO@@", b64("branding/icons/aqua_256.png"))
                .replace("@@FAVICON@@", b64("branding/icons/aqua_32.png"))
                .replace("@@SHA256@@", sha)
                .replace("@@SIZE@@", f"{len(jar) / 1_000_000:.1f} MB")
                .replace("@@JAR@@", JAR_NAME))
    for i, shot in enumerate(SHOTS, 1):
        page = page.replace(f"@@SHOT{i}@@", b64(shot))
    for key, font in FONTS.items():
        page = page.replace(key, b64("src/main/resources/assets/aqua/fonts/" + font))
    if "@@" in page:
        raise SystemExit("unfilled placeholder in the template")
    out = ROOT / "dist" / "index.html"
    out.write_text(page)
    print(f"Wrote {out.relative_to(ROOT)} ({out.stat().st_size / 1_000_000:.1f} MB, jar SHA-256 {sha})")


if __name__ == "__main__":
    main()
