# Aqua relay

Calls, messages and "join friend" between Aqua players on different servers go through a relay. Aqua has no public
relay, so one person in a group runs it and gives the others its address (phone > Friends > Network).

What passes through it is encrypted by the players' own games. The relay sees Aqua numbers, network addresses, and to whom
and when sealed envelopes go. It cannot read messages, hear calls or see names. It keeps everything in memory, writes
nothing to disk unless told to, and has limits against flooding.

One thing on it is public on purpose: configs players share on Discover (Aqua: Configs, Discover). For each it keeps the
name, the player name that was given (not checked), and the look itself; never texts, macros, keys or player lists. A
config goes away after 90 days, when its owner takes it down, or when three players report it. `--board 0` turns this
off, `--board-file board.txt` keeps shared configs between restarts (otherwise they are only in memory).

## On a computer

Needs Java 21. Next to the mod file, run:

```bash
java -cp aqua-client.jar dev.aqua.relay.RelayServer --port 8787
```

On your own network the address is `ws://` and the computer's number, for example `ws://192.168.1.20:8787`. Aqua accepts
`ws://` only for this computer and the local network. Over the internet it needs `wss://`: put a web server that does
TLS (Caddy, nginx) or a tunnel in front of it.

## On a cloud host

Any host that runs containers and gives each app an `https://` address works. From the root of this repository:

```bash
docker build -f relay/Dockerfile -t aqua-relay .
```

The container listens on `$PORT` (8787 if the host sets none) and needs no disk and about 256 MB of memory. If the host
says `https://my-relay.example.com`, enter `wss://my-relay.example.com` in Aqua.

`--behind-proxy true` makes the limits count the address the host's proxy reports. Leave it out if players can reach
the relay directly.

Run one copy only: two copies do not know each other's players.
