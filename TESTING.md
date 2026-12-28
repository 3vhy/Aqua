# How Aqua is tested

Aqua is tested inside real Minecraft 1.21.11 clients, driven by the Fabric client game test API (`src/gametest`). The tests click,
type and look at what is on screen, and take pictures. The results of the runs for this version are in
[TESTING_REPORT.md](TESTING_REPORT.md).

## The runs

Every full run starts the game twice. The first start does all checks and changes settings; the second checks that they came back,
then breaks the profile file on purpose and checks that Aqua recovers.

| Command | What runs |
|---|---|
| `tools/run_gametests.sh` | The development game |
| `tools/run_gametests.sh production` | The finished jar in the normal game |
| `tools/run_gametests.sh compat` | The finished jar with Sodium, Iris and Mod Menu |
| `tools/run_gametests.sh usermods <folder>` | The finished jar with the mods in a folder |
| `tools/quick_test.sh <areas>` | Single areas, for example `phone,browser` |

Areas: menu, menu_layouts, panels, design_system, title, season, garage, glow (Radiance, Hit Splash, Afterglow, Ripple, Bokeh, Fullbright), world_fx, containers, hud_elements, hud_editor, sparring, phone, browser, social, spatial, donut, money, trapping, giveaway, models, wearables, effects, hotbar,
hud, sky_lyrics_world, materials, audit, tp_macro, module_matrix, memory (nothing the game holds outside Java grows without end; ten minutes, run on its own), and the older ones listed in `AquaClientGameTest.runOnly`.

| Component | Version |
|---|---|
| Fabric Loader / Fabric API | 0.20.1 / 0.141.6+1.21.11 |
| Sodium / Iris / Mod Menu | 0.8.14 / 1.10.8 (no shader pack) / 17.0.1 |
| Java | OpenJDK 21 |
| Graphics | Mesa llvmpipe: software OpenGL on a virtual screen, no graphics card |
| Sound | OpenAL's null device: sound starts and streams, nobody hears it |

## What stands in for the real thing

| Feature | In the tests |
|---|---|
| Donut SMP | A local server with menus, chat lines built after the server's public ones. No test ever joined donutsmp.net |
| Calls, messages, video, friends | Aqua's real relay program on this computer, with two sides talking through it. No microphone or camera |
| Browser | A real Chromium with local pages; Google, YouTube, TikTok and Instagram were also opened by hand once, without signing in |
| Christmas Radio | The tests play one of SomaFM's live stations; all sixteen addresses answered when checked by hand |
| Discover | Aqua's relay on this computer with two players sharing, opening, reporting and taking down configs |
| Giveaways | Local pages and interfaces shaped like Twitch, YouTube and TikTok chat |
| App Store | A local copy of the store's address |
| TP Macro | `/tpa` and `/tpahere` commands that answer the way teleport plugins do |
| Spotify | A stand-in player on Linux's media interface |
| Other players | Player entities added to the world, or a second connection |

## Not tested

* **A real graphics card.** Frame rates and driver behaviour on NVIDIA, AMD, Intel or a Mac are unknown from here. If the glass
  shader does not work on a driver, Aqua is written to change to solid panels; no such driver was at hand to prove it.
* **Windows and macOS.** Only Linux was run. That includes finding Chrome or Edge, the Windows and macOS song readers, the camera and
  the microphone there.
* **The live Donut SMP server.** If it changes a menu or a chat line, the matching reader has to follow.
* **Live streams.** Twitch, YouTube and TikTok can change their pages; reading TikTok's page is the most fragile.
* **A VR headset.** VR mode is a home and windows around you on the normal screen; it does not send a picture to a headset.
* **Calls between two homes over the internet.** The relay ran on one computer. Someone has to host it (see `docs/guide/social.md`).
* **Every Iris shader pack.** One pack was tried; others may show Aqua's world effects differently, and the living skies are still pictures
  while a pack is on.
* **Performance numbers.** Software drawing is so slow that only comparisons between two runs mean anything.

## Rules the tests also check

* No module cheats: names and ids are compared with a list of cheat names; the trapping tools see nothing behind walls; one click
  sends at most one command.
* Every mixin is optional, and none uses `@Overwrite` or `@Redirect`, so a clash with another mod switches off one feature, not the game.
* A window of Aqua that fails closes with a message; the game goes on.
* No run may record an error that Aqua had to recover from.
