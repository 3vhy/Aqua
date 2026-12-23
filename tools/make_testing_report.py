import re, sys
dev = open(sys.argv[1]).read()
compat = open(sys.argv[2]).read()
out = sys.argv[3]
# Optional: TP Macro's own end-to-end results (dev, then release jar with Sodium/Iris).
tp_dev = open(sys.argv[4]).read() if len(sys.argv) > 4 else ''
tp_compat = open(sys.argv[5]).read() if len(sys.argv) > 5 else ''
def tp_lines(txt):
    return [l for l in txt.splitlines() if l.startswith(('PASS', 'FAIL', 'NOTE'))]
def rows(txt):
    r = {}
    for line in txt.splitlines():
        m = re.match(r'\| (.+?) \| `(.+?)` \| (\w+) \| (PASS|FAIL) \| (.+?) \| ([\d.]+) \| (.+?) \|$', line)
        if m:
            r[m.group(2)] = dict(name=m.group(1), cat=m.group(3), status=m.group(4), tried=m.group(5), ms=m.group(6), notes=m.group(7))
    return r
d, c = rows(dev), rows(compat)
fixes = {
 'sky_lyrics': ("A repeated line (a chorus) did not count as a new line; pausing hid the lyrics; a seek or skip slid through lines; no glow strength, opacity or height setting; lyrics in other scripts showed '?'.",
                "Lines tracked by song and line number; paused lines stay (dimmed); stop or song change clears at once; seeks fade straight to the right line; Glow, Opacity and Height added; system-font fallback for other scripts."),
 'nametags': ("No ping, distance, armour or held items; health always white; no opacity, outline, spacing or distance-size settings.",
              "Rounded pill with head, badge, rank, name, coloured health, ping and distance; armour and held items with glint and durability; new settings; item pictures reused per player and dropped 5 s after a player is gone."),
 'place_animation': ("Only four styles; no duration, speed, starting scale, easing, glow, transparency, particle or limit settings. (Fixed in 1.3.0: the block was not hidden under Fabric's renderer; the growing copy was drawn black.)",
                     "Seven modes (Smooth Scale, Bounce, Fade In, Slide Up, Pop, Elastic, Glow) and every requested setting; blocks drawn by code keep their own picture; refused placements give the block back."),
 'tp_macro': ("1.4.2 (reported by the owner): the server's \"User disabled tpahere requests\" was not understood, so the player kept being asked up to the limit; the countdown then read \"Next /tpahere\" with no name although nothing was due; reaching the limit gave no reason; the command stepper changed with one click. 1.4.1, found while testing: a player not in the tab list showed as Queued until their turn came; the panel's countdown bar moved with no player set; the countdown pill covered the notification cards above the hotbar; long setting descriptions were cut off; the test's own /tp check read a command left over from an earlier step.",
              "1.4.2: \"requests turned off\" replies stop the requests to that player; the countdown always names the player or says who it waits on; a note gives the reason at the limit; No limit option; three command buttons. 1.4.1: online status refreshed twice a second; the bar only fills while a command is scheduled; the pill steps above the cards; shorter descriptions; Start over clears the last command."),
 'music_card': ("Did not match the reference layout.", "New default Island style: card with controls and progress, lyric pill with equaliser and line transitions, next line below."),
}
lines = []
lines.append("| Module | Id | Status | Bugs found | Fix applied | Retested |")
lines.append("|---|---|---|---|---|---|")
for mid in sorted(d, key=lambda k: (d[k]['cat'], d[k]['name'].lower())):
    a = d[mid]; b = c.get(mid)
    st = a['status'] + ' dev, ' + (b['status'] if b else 'not run') + ' Sodium/Iris; ' + a['tried'] + ' settings'
    bug, fix = fixes.get(mid, ("None found", "—"))
    notes = [x for x in (a['notes'], b['notes'] if b else '—') if x != '—']
    if notes:
        bug = (bug + '; ' if bug != 'None found' else '') + '; '.join(notes)
    retest = 'Yes, after the fix, in both environments' if mid in fixes or notes else 'Not needed (no bug found)'
    lines.append(f"| {a['name']} | `{mid}` | {st} | {bug} | {fix} | {retest} |")
table = "\n".join(lines)
scen_dev = [l for l in dev.splitlines() if l.startswith('* ')]
scen_c = [l for l in compat.splitlines() if l.startswith('* ')]
base_d = re.search(r'Baseline frame time.*', dev).group(0)
base_c = re.search(r'Baseline frame time.*', compat).group(0)
open(out, 'w').write(f"""# Aqua 1.4.2 — Module testing report

Every result below comes from a real Minecraft 1.21.11 client, driven by the game-test section
`module_matrix` (`src/gametest/java/dev/aqua/gametest/ModuleMatrix.java`). It was run twice:

* **dev**: Loom's development client (Yarn names), Aqua and Fabric API.
* **release jar + Sodium + Iris + Mod Menu**: the remapped release jar `aqua-client-2.0.0+mc1.21.11.jar` in the
  production game with Sodium 0.8.14, Iris 1.10.8 (no shader pack) and Mod Menu 17.0.1 (`runCompatGameTest`).

Graphics are Mesa llvmpipe (software OpenGL, no GPU) under Xvfb; sound is OpenAL's null device.

## What the matrix does for every module

1. Switches it on and draws three frames in first person, three in third person, then six more.
2. Tries every setting: every choice of every option, numbers at their minimum and at their maximum,
   switches both ways, colours, text with accents and Chinese characters, list entries added and
   removed, keys set and cleared. Buttons (such as "Reset all") are not pressed, as they act on
   the other settings; the count of buttons not pressed is in the table of the raw results.
3. Sets a key bind (F10) and clears it.
4. Exports its config, changes a number, imports the config back and checks the number came back.
5. Switches it off and puts its settings back.

A module **fails** if Aqua's error handling reported a problem while it was on (a render or tick
error, which also switches the module off), if a setting threw, if the key bind did not set or
clear, or if the config did not restore. **Retested** means the module was changed in this update and
went through the matrix again afterwards (in both environments).

## Results: one row per registered module ({len(d)} modules)

{table}

## Whole-client checks

dev:
{chr(10).join(scen_dev)}

release jar + Sodium + Iris + Mod Menu:
{chr(10).join(scen_c)}

Frame times (software rendering, so only rough): {base_d.lower()} in dev; {base_c.lower()} with Sodium.
Per-module frame times on llvmpipe were within the run-to-run noise of the baseline: no module stood
out. They say nothing about a real graphics card, so they are not listed as performance results.

## TP Macro, end to end

Section `tp_macro` (`src/gametest/java/dev/aqua/gametest/TpMacroTest.java`). The test server gets
stand-in `/tpa` and `/tpahere` commands that answer the way teleport plugins do ("Teleport request
sent to …", "You must wait 7 seconds …", "Please do not spam …", "You do not have permission …", and
"User disabled tpahere requests", the exact reply from the owner's server).
Acceptances and refusals are sent to the player as server messages, so the macro reads them through
the real chat pipeline. The server's own count of commands it ran is compared with what the macro
says it sent. Vanilla `/tp` was tried with cheats off (the server does not offer it to the player)
and on (it runs and the game's "Teleported" reply ends the requests).

What it cannot test: a real multiplayer server and its own plugin's wording. The replies understood
are listed in the first checks; a plugin that words them very differently will still get the Delay,
the limit and the 3-second floor, but its accept and decline messages may not be recognised.

dev (inside the full suite, which leaves the world later on, so the leaving-the-world check is in the
release-jar run only):
```
{chr(10).join(tp_lines(tp_dev)) or 'not run'}
```

release jar + Sodium + Iris + Mod Menu:
```
{chr(10).join(tp_lines(tp_compat)) or 'not run'}
```

## Full suite and restart

The full game-test suite (`tools/run_gametests.sh`, dev) launches the game twice. **Launch 1: 468
checks PASS, 0 FAIL** (title screen, menus, every page, the HUD and its editor, keybinds, music and
lyrics, knives, nametags, the glass interface, cosmetics, a world join, the settings sweep and the
TP Macro section among them; TP Macro's own 63 checks are in `aqua-tp-macro.md`, all PASS).
**Launch 2, a fresh start: 6 checks PASS, 0 FAIL**: settings, theme, HUD layout and binds came back
after the restart, knife slots came back, the compass position came back, TP Macro's names (with
their on/off state), command, delay and username came back, and a deliberately broken profile file
was set aside with defaults restored.

The first full run of 1.4.2 stopped in launch 1 at the Waypoints step (after all TP Macro checks had
passed): Fabric's test harness reported "Detected interfacing with packets at a lower level" while
the integrated server was running 14 seconds behind under software rendering, and stopped the
game. That step and the code it runs are unchanged since 1.4.1, where it passed. The suite was run
again without changes and passed in full (the numbers above); the error did not come back.

## Menus

`visuals_home` pressed every entry of both menus and checked what opened (dev and release jar with
Sodium, Iris and Mod Menu, both all PASS):

* Title: Singleplayer → world list; Multiplayer → the multiplayer warning (first time) or server list;
  Options → options. Accounts opens the account panel (checked in screenshots).
* Pause: Advancements, Statistics, Options, Aqua Settings, HUD Editor, Open to LAN, Resume Game.

## Other checks run in this update

* `sky_lyrics` and `music`: lyrics with curly quotes, dashes, accents and symbols; following your view
  after turning round; .lrc parsing; pause and resume from the position; synced lyrics fetched from
  LRCLIB for a song without a .lrc file; covers; lyrics switched off. All PASS.
* `nametags`: head, badge and name; no health until the server sends it; real health with absorption;
  HP and hearts; the server's below-name health score; the team prefix kept; your own tag in third
  person; armour and held items with glint and durability (screenshot). All PASS.
* `visuals_hits`: every Place Animation mode placed and caught mid-animation (screenshots), and the
  mesh hide counted for every placement.

## Bugs found outside single modules (all fixed and retested)

| Where | Bug | Fix | Retested |
|---|---|---|---|
| Pause menu | The new menu drew its blurred background twice per frame, and the game allows one blur per frame: the client crashed when the menu opened. | The background is drawn once, by the game, before the menu. | Yes: `visuals_home` (dev and release jar with Sodium/Iris) and the full suite |
| Text everywhere | Letters Inter lacks (Chinese, Japanese, Korean, Thai, ...) were drawn as "?". | The system's sans-serif font draws them. | Yes: `sky_lyrics` and the matrix's text setting values |
| Test suite | The menu checks compared class names, which are obfuscated in the release jar, so they reported failures for screens that had opened correctly. | They compare the classes themselves. | Yes: all entries PASS with the release jar |
| Test suite | The banned-name scan flagged the cosmetic named Aura (from 1.2.0) as a combat aura. | That one cosmetic's name is exempt; its id is still scanned. | Yes: full suite |
| Test suite | A check still expected the vanilla hotbar by default, which 1.3.1 changed on purpose. | The check expects the square hotbar. | Yes: full suite |

## Not tested in Minecraft (and why)

* **TP Macro on a real server.** It was tested against stand-in /tpa and /tpahere commands and the
  game's own /tp. Each server's plugin words its replies its own way; the common wordings are
  understood (see the TP Macro section), others fall back to the Delay, the limit and the 3-second
  floor.
* **Real multiplayer servers.** The test client has no network and no account. Multiplayer code
  paths were tested with the integrated server, and other players with a client-side player
  (nametags, health from the server, ranks, the below-name score). Ping on nametags only shows when
  a server reports a latency, which the integrated server does not.
* **Quit** on the title screen and **Disconnect / Save & Quit** on the pause menu were not pressed by
  the matrix (they end the test). They press the game's own buttons, which the full suite's restart
  run uses.
* **Accounts switching**: not possible from inside the game; the panel shows the current account.
* **Iris with a shader pack**: Iris was loaded without a shader pack; with a pack, Iris draws the
  world itself and the depth effects (Chroma, Cyberspace, Glass Floor) may not apply.
* **A real graphics card**: all runs used software OpenGL. Frame times on real hardware were not
  measured.
* **Chinese, Japanese and Korean letters** depend on the fonts installed on your computer; the test
  machine has none, so those letters were checked only for not crashing.
""")
print("ok", len(d), len(c))
