#!/usr/bin/env python3
"""Builds the phone's app store from appstore/src: one .zip per app, its icon and catalog.json with sizes and SHA-256 sums.

Run it after changing an app:  python3 tools/pack_apps.py
The same input always gives the same files, so unchanged apps keep their sums.
"""
import hashlib
import json
import shutil
import zipfile
from pathlib import Path

STORE = Path(__file__).resolve().parent.parent / "appstore"


def main():
    packs, icons = STORE / "packs", STORE / "icons"
    for d in (packs, icons):
        shutil.rmtree(d, ignore_errors=True)
        d.mkdir(parents=True)
    apps = []
    for src in sorted(p for p in (STORE / "src").iterdir() if p.is_dir()):
        app = json.loads((src / "app.json").read_text("utf-8"))
        assert app["id"] == src.name, src
        name = f"{app['id']}-{app['version']}.zip"
        with zipfile.ZipFile(packs / name, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
            for f in sorted(p for p in src.rglob("*") if p.is_file()):
                info = zipfile.ZipInfo(f.relative_to(src).as_posix(), (2026, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                z.writestr(info, f.read_bytes())
        shutil.copyfile(src / "icon.png", icons / f"{app['id']}.png")
        data = (packs / name).read_bytes()
        apps.append({**{k: app[k] for k in ("id", "name", "version", "author", "category", "description", "colors")},
                     "file": f"packs/{name}", "icon": f"icons/{app['id']}.png", "size": len(data), "sha256": hashlib.sha256(data).hexdigest()})
        print(f"{name}  {len(data)} bytes")
    (STORE / "catalog.json").write_text(json.dumps({"format": 1, "apps": apps}, indent=2, ensure_ascii=False) + "\n", "utf-8")


if __name__ == "__main__":
    main()
