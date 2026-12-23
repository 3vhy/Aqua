# Donut SMP

Press **I** (or open **Donut SMP** in the menu) for one window with everything: Market (auctions, orders, shop, sell),
Players, Leaderboards, Baltop, your money and your watch list.

- **One click sends one command.** Aqua never buys, bids, sells or pays by itself. Commands work only on donutsmp.net
  unless you allow other servers.
- **Buying**: search the auction house in Aqua, click an item, and its button opens the same search in the server's own
  menu. You confirm the purchase there.
- **Shop**: buttons for the shop's categories. A click opens the shop and marks the category for you.
- **Quick commands**: tiles you can change; keys 1 to 9 work too.
- **Glass Menus** shows the server's auction, order and shop menus bigger, on glass, with search and usual prices under
  the items. One click stays one click.
- **Price Watch** tells you when an item is listed under your price. It never buys.
- **Sell** lists what you carry with its usual auction price.
- **Money Tracker** shows the money you made this session, read from the sidebar, with a graph.

## Your key

Auctions, prices, stats and leaderboards come from Donut SMP's public API, which gives every player their own free key.
Open **Connect** and press the button that asks the server for one (`/api`). The key is kept in a file of its own on this
computer, goes only to `api.donutsmp.net`, and is never part of an export, a share code or a log.

## Limits

- The API is Donut SMP's own: when it is slow or changes, those pages say so.
- The parts that talk to the server were tested against a stand-in for its menus, messages and API, not on the live server.
