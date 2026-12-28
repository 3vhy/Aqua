# Donut SMP

Press **I** (or open **Donut SMP** in the menu) for one window with everything: Market (auctions, orders, shop, sell),
Players, Leaderboards, Baltop, your money and your watch list.

- **One click sends one command.** Aqua never buys, bids, sells or pays by itself. Commands work only on donutsmp.net
  unless you allow other servers.
- **Buying**: open the auction house from Aqua. Every auction page you look at is remembered, so you can search and sort
  what you have seen, with usual prices and a price history. An item's button opens the same search in the server's own
  menu. You confirm the purchase there. Close the menu and you are back in Aqua's window (can be switched off).
- **Shop**: buttons for the shop's categories. A click opens the shop and marks the category for you.
- **Quick commands**: tiles you can change; keys 1 to 9 work too.
- **Glass Menus** shows the server's auction, order and shop menus bigger, on glass, with search and prices under the
  items; green prices are clearly under the usual one. One click stays one click.
- **Price Watch** tells you when an item on a page you open is under your price. **Check now** searches for
  it with one command. It never buys and never opens pages by itself.
- **Sell** lists what you carry with its usual asking price.
- **Money Tracker** shows the money you made this session, read from the sidebar, with a graph.

## Where the numbers come from

There is no key and nothing to set up. Aqua reads what the server shows you:

- **Prices**: the auction pages you open. The more you look at, the better the usual prices. They are asking prices, not
  what things finally sold for.
- **Player stats**: `/stats`, sent once when you press Look up. Your own numbers come from the sidebar.
- **Leaderboards**: `/baltop` and the server's leaderboard menu, once you open them.

It is all kept in `config/aqua/donut` on this computer.

## Limits

- An auction you saw a while ago may be sold by now.
- The parts that read the server were tested against a stand-in for its menus and messages, not on the live server. If a
  menu there is written differently, that page stays empty and the menu itself still works. Command names can be changed in the Donut SMP module.

## Region Map

A HUD element (switch it on under *HUD* or on the Donut SMP home page) with the server's nine by nine regions of 50,000 blocks, each in
the colour of its place, with its number. The arrow is you. Your waypoints are pins with names, your last death is red, and below the map
the nearest ones are listed with distance and the way to turn. *Donut regions across* zooms in around you. It works in the Overworld.

It knows only your own position and the places you saved. Streamer Mode hides both. The numbers follow the players' map by
Miep/StackingDev; if Donut SMP moves a region, Aqua has to be updated.
