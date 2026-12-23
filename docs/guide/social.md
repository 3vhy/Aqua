# Friends, messages and calls

Aqua friends can write, call and see each other from any server, or from the title screen. Open **Friends**, **Messages**,
**Phone** or **Video** on the phone, or Friends in the menu.

- Every player has an **Aqua number**. Swap numbers with someone; they have to accept before anything is shared.
- **Messages** with read receipts (can be turned off), **voice calls** and **video calls**. In a video call your friend
  sees your character moving and talking, or your game without chat and HUD. Aqua does not use a webcam.
- **Join** takes you to a friend's server, if they share it.
- Incoming calls show a card in the corner. `=` answers, `-` hangs up, `M` mutes. All can be changed.

## You need a relay

Players on different servers cannot reach each other directly, so messages pass through a **relay**. Aqua has no public
one. One person in the group runs it, and everybody enters the same address under Friends > Network. See
[`relay/README.md`](../../relay/README.md).

## Privacy

- Nothing connects until you enter an address and press Connect.
- Messages and calls are encrypted in your game and opened in your friend's. The relay cannot read or hear them; it sees
  numbers, network addresses, and when and to whom sealed envelopes go.
- The microphone opens only during a call you started or answered.
- Keys and messages are kept in `config/aqua/social` on your computer, never in a config or share code.
- Showing that you are online, your server, and Join are separate switches, all off at first.
- When a friend checks your name, Mojang confirms your account, the way joining a server does. Your login goes to nobody
  else. This can be turned off.
