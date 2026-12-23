# Aqua Phone

A phone you hold in your left hand while you play. Module **Aqua Phone** (`phone`), on by default. The phone stays put away until you take it out.

![The phone in the left hand](../screenshots/v2/phone_hand.jpg)

## Keys

| Key | What it does |
| --- | --- |
| **H** | Take the phone out or put it away |
| **N** | Open it in front of you, with mouse and keyboard. Escape closes it |
| **Mouse wheel** | Scrolls the phone in your hand. Hold **Left Alt** to change your hotbar slot with it, or use the number keys |
| **V** (hold) | Use it while walking: the mouse moves a finger, a click taps, the wheel scrolls |
| **J** / **U** | Next or previous: short video, page, song or photo |

All keys can be changed on the phone (Settings, Keys) or in the Aqua menu.

## The phone

- Three models: **16**, **18 Pro** and **Duo**, which folds open to a large screen. Eight colours.
- Held in the left hand in first person, and seen in your hand in third person. Your real off-hand item stays where it is; while you use it the phone steps aside.
- Lock screen with notifications, home screen with widgets, dock and pages, control centre (pull down on the right), notifications (pull down on the left), app switcher (push up from the bottom and wait) and search (start typing on the home screen).
- Hold an icon to move or remove apps. In the full view, drag beside the phone to turn it round.
- Settings on the phone: model, colour, wallpaper, dark or light, text size, place in the hand, keys.

![The Duo, open](../screenshots/v2/phone_duo.jpg)

## Apps

- **Web**: Browser, YouTube, Shorts, TikTok, Instagram, Google, Maps, Discord, Twitch, Reddit, Wikipedia and Minecraft Wiki. They are the real websites, shown by the Web Browser engine (see its page for what it needs). You sign in on the site itself. You can add any site to the home screen from the Browser.
- **Phone, Messages, Video, Friends**: see Calls and Messages.
- **Built in**: Music (Aqua's player), Camera (real pictures of the world, also selfies, saved in `screenshots`), Photos, Notes, Calculator, Clock (alarms, stopwatch, timer), Calendar, Weather (of the Minecraft world), Compass (north, your position and one mark you set yourself).
- **Games**: 2048, Snake, Blocks, Busy Bee and Mines, with saved best scores. Arrow keys, swipes or taps.

![Some of the apps](../screenshots/v2/phone_apps.jpg)

## App Store

Small web apps that install with one click: Sketch, Beats, Pairs and Five Letters. The list and these apps come with Aqua, so the store also works offline. Updated and new apps can be added to the `appstore` folder of the Aqua repository.

- An installed app runs in a sealed page: no internet, no files, no account. It may save up to 256 KB of its own data.
- Your own app: put a `.zip` with `app.json` and `index.html` into `config/aqua/apps`, then "Look for new files" in the store. `appstore/src` holds four examples; `tools/pack_apps.py` builds the zips and the list. In the page, `<script src="_aqua/aqua.js">` gives `aqua.save(value)` and `aqua.load()`.
- Apps need the same browser on your computer as the web apps. Limits: 8 MB per zip, 24 MB unpacked.

## Add-on mods

A Fabric mod can add apps written in Java: implement `dev.aqua.client.phone.PhoneAddon`, name it in the entry point `aqua:phone` and register apps with `PhoneApps.register`. Aqua never downloads such mods; you put them in `mods` yourself.

**Aqua Arcade** (`addons/arcade`) is such a mod, with Bricks, Pong and Meteors. Build it with `./gradlew arcadeJar`; the result is `build/libs/aqua-arcade-<version>.jar`.

![App Store and the arcade games](../screenshots/v2/phone_store_and_arcade.jpg)

## Network use

- Opening the App Store asks `raw.githubusercontent.com` for the app list, at most every ten minutes. Getting an app that did not come with Aqua downloads it from there and checks its SHA-256 sum. No player name or other data is sent.
- Web apps connect to the site you open, as any browser does.
- Everything else on the phone works without internet. Notes, scores, bookmarks and history stay in `config/aqua/phone` on your computer.

## Limits

- Web apps need a Chromium-based browser on the computer; without one the phone says so and offers to open the site outside.
- Some sites ask you to sign in or show a cookie question first; that is the site, not the phone.
- Alarms, timers and calendar reminders only work while the game runs.
- Other players do not see your phone.
