#!/usr/bin/env python3
"""Writes TESTING_REPORT.md from the result files of the game tests; no number in it is typed by hand.

  tools/make_testing_report.py --matrix build/test-results-dev/aqua-module-matrix.md \
      --matrix-jar build/test-results-compat/aqua-module-matrix.md \
      --suite "Development game=build/test-results-dev" --suite "Release jar=build/test-results-production" \
      --sections <folder with one <sections>.txt per run of tools/quick_test.sh>
"""
import argparse, re
from pathlib import Path

a = argparse.ArgumentParser()
a.add_argument('--matrix')
a.add_argument('--matrix-jar')
a.add_argument('--suite', action='append', default=[])
a.add_argument('--sections')
a.add_argument('--log', action='append', default=[], help='"what was run|with which mods|on which code=console log"')
a.add_argument('--out', default='TESTING_REPORT.md')
o = a.parse_args()
version = re.search(r'^mod_version=(.+)$', Path('gradle.properties').read_text(), re.M).group(1).strip()

NAMES = {
    'menu': 'Glass menu', 'title': 'Title screen and pause menu', 'season': 'Christmas and other seasons', 'phone': 'Phone, its apps, games and App Store',
    'browser': 'Web browser', 'social': 'Calls, messages, video calls, friends (two real clients of the relay)', 'spatial': 'Windows in the air and VR mode',
    'donut': 'Donut SMP: Auction House, orders, shop, stats', 'money': 'Pay tiers, payments, auctions, gambling table and profit', 'trapping': 'Trapping',
    'giveaway': 'Giveaways and live chat', 'models': 'Knives, swords and characters', 'wearables': 'Wings, hats, capes, pets and relics', 'effects': 'World effects',
    'hotbar': 'Hotbar', 'hud': 'HUD', 'sky_lyrics_world': 'Sky Lyrics in the world', 'materials': '3D materials', 'audit': 'Checks of the older modules',
    'tp_macro': 'TP Macro', 'memory': 'Memory outside Java (textures, buffers) stays level', 'module_matrix': 'Every module, every setting',
}


def counts(text):
    return [len(re.findall(rf'^{k}\b', text, re.M)) for k in ('PASS', 'FAIL', 'SKIP')]


def rows(path):
    r = {}
    if path and Path(path).exists():
        for line in Path(path).read_text().splitlines():
            m = re.match(r'\| (.+?) \| `(.+?)` \| (\w+) \| (PASS|FAIL) \| (.+?) \| ([\d.]+) \| (.+?) \|$', line)
            if m:
                r[m.group(2)] = dict(name=m.group(1), cat=m.group(3), status=m.group(4), tried=m.group(5), notes=m.group(7))
    return r


L = [f'# Aqua {version}: test report', '',
     'Made by `tools/make_testing_report.py` from the result files of the runs. Every line comes from a real Minecraft 1.21.11 client; '
     'what the runs look like, and what they cannot show, is in [TESTING.md](TESTING.md).', '']
if o.suite:
    L += ['## Full runs', '', 'Each run starts the game twice; the second start checks that everything saved came back.', '',
          '| Run | First start | Second start |', '|---|---|---|']
    for s in o.suite:
        name, d = s.split('=', 1)
        cells = []
        for n in (1, 2):
            f = Path(d) / f'aqua-test-results-phase{n}.txt'
            if f.exists():
                p, x, k = counts(f.read_text())
                cells.append(f'{p} passed, {x} failed' + (f', {k} skipped' if k else ''))
            else:
                cells.append('not run')
        L.append(f'| {name} | {cells[0]} | {cells[1]} |')
    L.append('')
if o.log:
    L += ['## Runs in parts', '', 'Counted from the console of each run. A failed check is listed below the table.', '',
          '| What ran | Game | Code | Passed | Failed |', '|---|---|---|---|---|']
    failed = []
    for s in o.log:
        name, f = s.split('=', 1)
        text = Path(f).read_text(errors='replace')
        fails = re.findall(r'STDOUT\]: \[AquaTest\] FAIL (.+)', text)
        L.append('| ' + ' | '.join(name.split('|')) + f" | {len(re.findall(r'STDOUT.: .AquaTest. PASS ', text))} | {len(fails)} |")
        failed += [f'* {name.split("|")[0]}, {name.split("|")[1]}: {x}' for x in fails]
    L += [''] + failed + ([''] if failed else [])
if o.sections:
    L += ['## By area', '', 'Each area in a game of its own.', '', '| Area | Passed | Failed |', '|---|---|---|']
    for f in sorted(Path(o.sections).glob('*.txt')):
        p, x, _ = counts(f.read_text())
        if p + x:
            L.append(f"| {', '.join(NAMES.get(n, n.replace('_', ' ')) for n in f.stem.split(','))} | {p} | {x} |")
    L.append('')
d, j = rows(o.matrix), rows(o.matrix_jar)
only_jar = not d
d = d or j
if d:
    bad = [m for m in d if d[m]['status'] != 'PASS' or m in j and j[m]['status'] != 'PASS']
    L += [f'## Every module ({len(d)})', '',
          'For each module: on for twelve frames in first and third person, every setting through all its values (numbers at both ends, texts with accents and '
          'Chinese letters, lists filled and emptied), a key set and cleared, its config copied, changed and pasted back, then off. A module fails if anything '
          'in it throws, even if Aqua recovers.', '',
          f"{len(d) - len(bad)} of {len(d)} modules pass." + (f" Failing: {', '.join(bad)}." if bad else ''), '',
          '| Module | Id | Settings tried | Development game | Release jar with Sodium and Iris | Notes |', '|---|---|---|---|---|---|']
    for m in sorted(d, key=lambda k: (d[k]['cat'], d[k]['name'].lower())):
        r, q = d[m], j.get(m)
        notes = '; '.join(dict.fromkeys(x for x in (r['notes'], q['notes'] if q else '—') if x != '—')) or ''
        L.append(f"| {r['name']} | `{m}` | {r['tried']} | {'not run' if only_jar else r['status']} | {q['status'] if q else 'not run'} | {notes} |")
    L.append('')
Path(o.out).write_text('\n'.join(L))
print(o.out, len(d), 'modules')
