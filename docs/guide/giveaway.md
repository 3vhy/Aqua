# Giveaways and live chat

Run a giveaway with your stream chat. Viewers type a word such as `!join`, a countdown at the top of the
screen shows who came in, and the winner is drawn fairly and shown with an animation.

## How to use

1. Turn on **Giveaway** (Streaming) and press **\\**, or press **Open** in its settings.
2. **Live chats**: switch on the chats you want to read.
3. **Giveaway**: give it a title and a prize (words, or an item from your inventory shown in 3D), choose the
   words that join and the time, and press **Start**.
4. When the time is up press **Draw the winner**. **Draw again** replaces a winner who did not turn up;
   **One more** keeps them and draws another.

The window also has the list of people (search, add, remove, export), the choice of animation and a history.

## The chats

| Chat | How | Needs |
| --- | --- | --- |
| Twitch | Twitch's public chat server, as an anonymous visitor | The channel name |
| YouTube | Google's official YouTube Data API | Your live link or @handle and your own free API key |
| YouTube | The public chat page in the in-game browser | Your live link and an installed Chrome, Edge, Brave or Chromium |
| TikTok | Your public live page in the in-game browser | Your TikTok name and one of those browsers |
| Minecraft | The chat of the server you are on | Nothing |

Aqua only reads. It never writes in a chat, signs in or clicks for you. TikTok has no public chat service, so
reading its page can stop working when TikTok changes it, or when it asks visitors to sign in; the window says
so, and **Show page** opens the page so you can answer it yourself.

## Fairness

- One entry per person per platform. The channel owner is left out by default; moderators, earlier winners and
  any names you list can be left out too.
- The winner is picked by Java's `SecureRandom` before the animation starts. The animation only shows the result.
- Every draw shows its odds and keeps a code made from the list of names and the picked place.
- With thousands of entries an animation shows a sample, and says that everyone is in the draw.

## Where it shows

**Glass screen**, **Over the game** (you can keep playing) or **In the world** (a big object seven blocks in
front of you, which only you see).

## Network and files

- Nothing connects until you switch a chat on in **Live Chat**. After that Aqua contacts only that service:
  `irc-ws.chat.twitch.tv`, `www.googleapis.com`, or the page in the in-game browser.
- The YouTube key is kept in `config/aqua/private/stream-keys.properties`, shown masked and sent only to Google.
  It is never part of a profile, share code or log.
- Giveaways, history and exported lists are in `config/aqua/stream`. They contain viewers' public names.

## Limits

- 50,000 entries per giveaway, 100 giveaways in the history.
- The YouTube API allows each key a daily number of requests. One request every 6 seconds is the default.
