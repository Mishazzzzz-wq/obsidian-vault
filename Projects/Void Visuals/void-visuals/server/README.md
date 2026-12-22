# Dune Client cosmetics server

A small backend you host yourself so Dune Client players can see each other's cosmetics,
characters and emotes on **any** Minecraft server (vanilla, Paper, Hypixel-style networks,
singleplayer LAN). The Minecraft server is never involved: the mod talks to this server
directly over HTTP.

- One file, Python 3.9+ standard library only (no `pip install`).
- Looks are stored in a SQLite file; emotes are relayed live (server-sent events) and not stored.
- Every player is identified by UUID only.

## Run it

```bash
python3 server.py
```

It listens on port 8787. Check it with `curl http://localhost:8787/v1/health`.

Options (environment variables):

| Variable | Default | What it does |
|---|---|---|
| `VV_PORT` | `8787` | Port to listen on. Without it, `PORT` is used, which hosting services set |
| `VV_PROXY` | `0` | `1` behind a proxy or hosting service, so rate limits apply per player and not to everyone together. Leave it at `0` when players connect directly |
| `VV_HOST` | `0.0.0.0` | Address to bind |
| `VV_DB` | `vv-cosmetics.db` | SQLite file for looks |
| `VV_AUTH` | `mojang` | `mojang`: a player must prove they own their UUID (see below). `none`: no check, for testing or offline-mode friends only |
| `VV_MAX_LOOK_BYTES` | `16384` | Largest look a player may store |
| `VV_MAX_EVENT_CLIENTS` | `500` | Most players connected to the live event stream at once |

With Docker:

```bash
docker build -t vv-cosmetics .
docker run -d -p 8787:8787 -v vv-data:/data vv-cosmetics
```

For players outside your network, put it behind HTTPS (Caddy, nginx or a tunnel) and give
players the `https://` address.

## Host it for free on Render

No computer of your own has to stay on. The settings are in `render.yaml` at the top of this repository.

1. Open [Deploy to Render](https://render.com/deploy?repo=https://github.com/Mishazzzzz-wq/obsidian-vault), sign in and confirm. It reads the repository's `main` branch.
2. When it is live, copy the address, which looks like `https://dune-cosmetics-xxxx.onrender.com`.
3. Check it: `<address>/v1/health` shows `"ok":true`.

On the free plan the server sleeps after 15 minutes without requests, and the first player then waits
about a minute. The mod sends a small request every 10 minutes to keep it awake while someone plays.
Stored looks are lost when it sleeps or restarts; each mod sends its look again when it reconnects.

## Connect the mod

In game: open the menu (Right Shift), **Visuals → Cosmetics → Edit**, turn on **Sync**, and set
**Server URL** to your server (for example `https://cosmetics.example.com` or
`http://192.168.1.20:8787`). Everyone who should see each other uses the same URL.

The Cosmetics page subtitle shows the state: `Sync: Connected · live`, or `Offline` with the
retry time. When the server is down the game keeps working: looks already loaded stay, and the
mod retries in the background (2 s, doubling up to 5 min).

## What is sent

| From the mod | Contents |
|---|---|
| Your look | Your UUID, the built-in character id and cosmetic ids you wear, and their style numbers (colors, size, offsets) |
| Your emotes | Your UUID and the emote name (`WAVE`, `SIT`, …) |
| Look requests | The UUIDs of players near you |
| Sign-in | Your UUID. Your Minecraft access token goes only to Mojang, exactly like joining an online-mode server; the cosmetics server then asks Mojang to confirm. |

Nothing else: no names, chat, server address, coordinates or skins. The server keeps no request
logs. Like any web server it sees the IP address of each connection.

Not shared: imported characters and custom cape images (they are files on your computer; others
see the cape's default pattern instead), and Nameswitch (it is meant to hide who you are on your
own screen).

## Sign-in (`VV_AUTH=mojang`)

1. The mod sends its UUID to `POST /v1/auth/challenge` and gets a random `serverId`.
2. The game tells Mojang it is joining `serverId` (the same call vanilla makes for any online-mode server).
3. The mod calls `POST /v1/auth/verify`; the server looks up the current name for that UUID and asks
   Mojang's `hasJoined` whether that player just joined `serverId`. If so it returns a token
   valid for 24 h.

Cracked/offline accounts cannot pass this check. Use `VV_AUTH=none` only among people you trust:
then anyone can set anyone's look.

## API

| Method | Path | Body / query | Answer |
|---|---|---|---|
| GET | `/v1/health` | | `{"ok":true,"version":"1","auth":"mojang"}` |
| GET | `/v1/looks` | `?ids=uuid,uuid,…` (max 200) | `{"looks":{"<uuid>":{"look":{…},"updated":ms}}}`; unknown UUIDs are left out |
| POST | `/v1/auth/challenge` | `{"uuid":"…"}` | `{"serverId":"…","auth":"mojang"}` |
| POST | `/v1/auth/verify` | `{"uuid":"…","serverId":"…"}` | `{"token":"…","expiresIn":86400}` or 403 |
| PUT | `/v1/look` | look JSON, `Authorization: Bearer <token>` | `{"ok":true,"updated":ms}` |
| DELETE | `/v1/look` | `Authorization: Bearer <token>` | removes your look (the mod does this when you turn Sync off) |
| POST | `/v1/emote` | `{"emote":"WAVE"}` or `{"emote":null}`, bearer token | relayed to listeners |
| GET | `/v1/events` | | `text/event-stream`: `{"type":"look","uuid":…}` and `{"type":"emote","uuid":…,"emote":…}` |

A look:

```json
{"v":1,"character":"void_knight","characterPrefs":{…},
 "equipped":{"HATS":"top_hat","WINGS":"wings_dragon"},
 "styles":{"top_hat":{"primary":-15198184,"scale":1.0}}}
```

The server only checks the shape and size. Each client checks every id and clamps every number
before drawing, so a bad look cannot break anyone's game.

Limits: 5 look reads/s per IP (burst 20), 1 look write per 2 s per player (burst 4), 1 emote/s
per player (burst 3).
