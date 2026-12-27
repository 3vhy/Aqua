# Windows in the air and VR mode

## Windows in the air (`air_windows`, on by default)

Any screen can be a glass window that stands in the world and stays where you leave it.

| Key | What it does |
| --- | --- |
| K, or `[` if you have Iris | Opens the Aqua menu in the air, or puts it away |
| . (period) | Brings windows that are not pinned back in front of you |
| , (comma) | Pointing on or off: whether your clicks go to windows |

- **Click**: look at something in a window and click. The white dot shows where you point. While you
  look at a window, nothing in the world is hit, used or placed. Beside it the game works as always.
- **Type**: click a text field, or use the keyboard button under the window. Keys then go to that
  window only. Escape lets go.
- **Move**: hold the bar under the window and look somewhere else. The wheel moves it nearer or farther.
- **Resize**: hold a lower corner. The wheel on a corner makes everything in it larger or smaller.
- **Pin**: a pinned window belongs to its place. It stays in its dimension and comes back the next
  time you play that world or server. Windows that are not pinned follow you to another dimension.
- After you take damage, windows fade for 4 seconds and every click goes to the game (can be turned off).

Settings: distance, curve, always on top, frosted glass, glass darkness, refresh rate.

Inventories, chests, chat, signs, books and the pause menu always open on the monitor.

## VR mode (`vr_mode`, key O, or `]` if you have Iris)

A home that stands around you on your normal monitor. It stays in its place: open apps, turn round,
walk away and come back, everything is where you left it.

- **Launcher**: apps, open windows and surroundings.
- **Bar**: time, battery (if the computer has one), volume, favourite and open apps, open windows and
  leave. Click the time for quick settings. Click an open app in the bar to put it away or bring it back.
- **Apps**: Browser, Cinema (a large curved screen that starts on YouTube), Aqua Menu, Music, Photos
  (your screenshots), World, Friends, Options, and the apps of the Aqua phone.
- **Look**: Panels (dark panels and tiles) or Clear glass (round icons floating in front of you).
- **Surroundings**: your world, a mountain lake, or a deck among the stars. Lake and stars are only a
  picture; the game goes on behind them. Your world comes back at once when you take damage, when a
  monster is in view within 12 blocks, and when you walk away from the middle. While the world is
  hidden you cannot hit or use anything in it.
- **In your hands**: controllers or hands with a beam to what you point at, or nothing.

## Headset

With the Vivecraft mod installed, Aqua asks its public interface whether VR is on and points with the
main controller. Vivecraft is not needed, and VR mode works fully without it. **This was not tried with
a real headset.**

## Limits

- Windows are only seen by you.
- The browser needs the browser engine. Without it the window says why, and can open the address in your
  own browser.
- At most 12 windows are open; the one not used for longest closes first, pinned ones never.

## Network and files

Nothing here uses the network by itself. Browser and Cinema load web pages when you open them (Google and
YouTube to begin with). Pinned windows, with the address of a pinned page, are saved in
`config/aqua/spatial.json` on this computer only.
