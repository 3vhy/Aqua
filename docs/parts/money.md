# Money

Tools for in-game money: a payment log, a Pay window, effects when you are paid, auctions you host, a small games table and a gambling profit tracker. They share one window with a page for each. Switch a module on in the Donut SMP category to open its page, or give it an **Open key** in its settings.

**Nothing here pays, bids or refunds by itself.** Every `/pay` is one press of a button that says who gets how much. There are no default keys.

## Payments (`payments`)
Reads the server's own messages ("Steve paid you $1.2M", "You paid Steve $500K") into a log.
- Search, received or sent, session, today or all time, with totals.
- **Minimum** and **Maximum** hide payments outside the range from the list, the notifications and (if you like) the effects. They stay in the log.
- If your server words its messages differently, add the wording in the module's settings, for example `{player} gifted you {amount}`.

**Faked payments.** Lines written by players are never read, only messages from the server itself. Some servers send player chat as server messages, so the whole line has to match, with nothing before or after it: `Eve: Bob paid you $5M` is refused because of the `Eve:`. A server plugin that lets players send bare text without their name could still fool it. In that case turn on **Only players in the tab list** and check your balance before you hand anything over.

## Pay (`pay`)
Pick a player (online, friends, or a name you type), pick or type an amount (`500K`, `2.5M`), press Pay, then Confirm. The confirm press sends one command. The list below shows whether the server answered. The command can be changed in the settings.

## Pay Effects (`pay_tiers`)
| Tier | From | What happens |
|---|---|---|
| Coin | $1 | A warm rim of light and a flipped copper coin |
| Silver | $100K | Ribbons of steel around the screen, a fountain of silver coins |
| Gold | $1M | Liquid gold runs down the screen, coins and bars rain |
| Diamond | $10M | Ice grows from the edges, gems fall, pillars of light |
| Nebula | $100M | A galaxy with planets turns in front of you |
| Mythic | $1B | Fire around the screen, a ring of pillars, shockwaves, one enormous coin |

Every amount can be changed and every tier switched off. **Preview** shows a tier; the banner then says Preview. Choose received, sent or both, and switch the light, the things in the air, the banner and the sound separately. There is no fast flashing. With **Reduced motion** on you get a still rim of light and the banner. At most five effects wait in line.

## Auction Host (`auction_host`) and Auction Bar (`auction_hud`)
1. Hold an item or choose one from your inventory. Set the minimum, the maximum (optional), the bid step and the duration.
2. Press Start. The item floats and spins in front of you, with a large countdown above it and boards for the bids. The Auction Bar shows the same at the top of the screen.
3. Payments you receive are bids. Bids under the minimum or step, or over the maximum, do not count and appear under **To refund**, as do players who were outbid. One press refunds one player.
4. Going once, going twice, sold. Hand over the item yourself.

Also: sell at once at the maximum, extend the clock on late bids, add several payments together, accept `bid 5m` in chat (marked as not paid), add bids by hand, pause, add a minute, move the display, cancel. **Announce** sends one chat message per press. If you leave, the auction pauses and carries on when you are back on that server.

**Only you see the floating display.** Other players see your chat messages.

## Gambling Table (`gambling`)
Coin flip, two dice and a wheel. Each bet shows its chance and what it pays before you play. The house edge is 2.5% unless you change it.
- **Practice** uses play chips. It is not real money, sends nothing and is not counted anywhere.
- **Real wagers**: while the table is on, payments you receive wait in a list. Choose one, choose the player's pick, play. If they win, a **Pay** button appears; one press sends one `/pay`. **Return** gives a wager back.
- While an auction is running, payments are bids, not wagers.

**Checking results.** Before any round you see a fingerprint (SHA-256) of a secret. Copy it to the players first. Results come from HMAC-SHA256 of the secret, a seed the players can choose and the round number. **Check**, then **Reveal** shows the secret, so anyone can work the rounds out again. This only convinces others if you share the fingerprint before playing.

## Gambling Profit (`gambling_profit`)
A small card on screen and a page: profit for the session, today and all time, win rate, biggest win and loss, and a line of the running total.
- Tag the players you bet with. Money you send them opens a bet, money back closes it. A bet without an answer counts as lost after ten minutes, or when you send the next one.
- Rounds from the Gambling Table are counted too, payouts once the server confirms them. Add other results by hand.
- Reminders for a session loss and for time spent, once per session.

Many servers have rules about gambling. Check yours first.

## Limits and files
The clock of a hosted auction runs on your computer; if the game is closed the auction pauses.

Up to 5,000 payments, 3,000 gambling results and 100 finished auctions are kept, in `config/aqua/money` on this computer. Nothing is sent anywhere except the chat messages and commands you press.

## Network use
None of its own. Player heads come from the skins the game has already loaded.

## Round 2 ideas
- Slots, higher or lower, and blackjack at the table; bets on single numbers of the wheel.
- Letting friends who also use Aqua see the floating auction.
- Exporting the payment log and the gambling results.
