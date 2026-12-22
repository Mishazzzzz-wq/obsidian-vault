---
tags: [void-visuals, minecraft-mod, docs, voidvisuals]
---

# Void Visuals - README

#voidvisuals · [[Overview]] · [[Roadmap]]

A client-side visuals mod for Minecraft **1.21.11** (Fabric). It adds a custom sky, fog, color grading,
world effects and PvP readability tweaks, plus cosmetics, playable characters, a skin switcher and
generated resource packs, all in one settings menu with shareable configs. Everything it adds is
visible only on your own screen.

It changes only what you see. It works on vanilla servers and sends no packets a vanilla client
wouldn't send.

## Fair play

Void Visuals is built so nothing in it can be used as an unfair advantage:

- **No ESP, no X-ray.** Nothing is drawn through walls. Every world overlay (chams, outlines,
  markers, text) is depth-tested against the scene.
- **Chams are depth-tested only.** The fill and outline cover only the parts of a player you can
  already see. There is no through-walls option, and invisible players are skipped.
- **No reach, hitbox or movement changes, and no automation.** Crystal and cart scaling change only
  the drawn model.
- **No extra packets.** The mod only *reads* what the client already receives (explosions, totem
  pops, your own attacks).
- **Time and weather changes are visual only.** The overrides apply only while a frame is being drawn
  (and to rain splashes and sounds). Client-side gameplay checks, such as trident riptide
  prediction, still see the server's real weather and time.
- **Swing speed is animation only.** The swing packet is sent on every swing exactly as in vanilla.
- **Freecam collides with blocks in multiplayer** (it can't pass through walls), and your real
  player sends nothing while it's on.
- **Cosmetics, characters and Nameswitch are local.** Only you see them; your real skin and name
  stay the same for everyone else, and nothing about them is sent to the server.
- **Pack PvP tweaks are textures only** (shorter sword sprites, small totem, cleaner hit particles).
  Reach and hitboxes are untouched.

## Requirements

| | Version |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.141.7+1.21.11 or newer |
| Java | 21 |

Optional: **Sodium** and **Iris** (see [Compatibility](#compatibility)).

## Install

1. Install Fabric Loader for 1.21.11 and put Fabric API in your `mods` folder.
2. Put `void-visuals-2.0.0.jar` in `mods`.
3. Start the game and press **Right Shift** to open the menu. You can rebind it under Settings.

## Build from source

Needs JDK 21. The first build downloads Minecraft and the mappings.

```sh
./gradlew build            # jar in build/libs/void-visuals-2.0.0.jar
./gradlew runClient        # development client
./gradlew runClient -PquickPlay="New World"   # join a singleplayer world directly
```

If Maven Central rate-limits the first build (HTTP 429), add `--max-workers=1`.

## Keybinds

| Key | Action |
|---|---|
| **Right Shift** | Open or close the menu (Settings → Menu Key) |
| **B** (hold) | Emote wheel (Cosmetics module → Emote Wheel Key) |
| **F4** | Freecam on/off (Utility → Freecam → Toggle Key) |
| Scroll (in freecam) | Freecam speed |
| Unbound by default | Freecam: return camera to player, tripods 1–3 (Shift + key saves) |
| **Ctrl+F** in the menu | Search |
| **Backspace** in the menu | Back |
| Any key you set | Load a saved config (Configs page, per config) |

## The menu

- **Home**: cards for Visuals, PvP, Configs and Settings, with how many modules are on.
- **Cosmetics**: hats, capes, wings, back items, auras, halos, pets and masks, all original and
  procedural. Each has materials (solid, metallic, glass, glow, gradient, rainbow, galaxy, holo,
  outline) and colorways. Save outfits, and use emotes from the wheel.
- **Characters**: play as a 3D character instead of your skin. Six built-in originals (Iron Tyrant,
  Sea Sponge Buddy, Void Knight, Neon Ninja, Robo Unit, Shadow Wraith), or import your own Blockbench
  `.bbmodel` or Bedrock `.geo.json` + PNG. Per-character colors, scale, armor, first-person arm and a
  bone-mapping editor.
- **Packs**:
  - Built-in packs generated from the game's own textures:
    - six themes: Neon Pop, Monochrome, Pastel, Void, Ice and Inferno;
    - Weapon Colors;
    - SpearMace, with outlined weapons and bright wind-charge and sweep particles.
  - Import any resource-pack `.zip`. Packs stack (the top wins), can be reordered, and reload live
    when you change the folder. The tinter can make any pack Vibrant (up to 5× saturation) or Pale,
    or shift its hue.
  - The **PvP Preset** row applies the PvP module tweaks in one click and undoes them when you turn
    it off.
- **Utility → Freecam**: fly the camera while your player stays where it is.
  - The camera is a client-only entity, never added to the world or sent to the server.
  - While it's on, your real player gets no movement, attacks, item use, block breaking, picking, dropping or slot changes.
  - Settings: horizontal and vertical speed (scroll to change it while flying), smooth acceleration, show your own body, hide hand or HUD, a return key, three tripod slots and an ON/OFF toast.
  - It turns off on death, dimension change or disconnect.
  - In multiplayer the camera always collides with blocks, so it can't be used to look through walls. In singleplayer, collision is optional.
  - Own implementation; no code from other freecam mods.
- **Utility → Spotify**: a small HUD card with the song playing on your Spotify account: cover, title, artist and a live progress bar.
  - One-time setup (Spotify needs every app to have its own Client ID):
    1. Go to `developer.spotify.com/dashboard`, log in and press **Create app**.
    2. Use any name and description. Set the Redirect URI to exactly `http://127.0.0.1:43821/callback` and tick **Web API**.
    3. Copy the app's **Client ID** into Spotify → Client ID in the menu.
    4. Press **Run** next to Account → Link account, then press **Agree** on the Spotify page that opens in your browser.
  - Settings: corner, scale, offsets, cover, progress bar, hide when paused, card opacity.
  - Optional Play/Pause, Next and Previous keys (unbound by default). Spotify only allows these with Premium.
  - It reads your Spotify every 3 s while music plays and backs off when offline or rate limited. Nothing goes to the Minecraft server. Covers are cached in `config/voidvisuals/cache/spotify/`.
  - The app stays in Spotify's development mode: your own account works, and other people need to be added under User Management in the dashboard.
- **Utility → Staff Alert**: warns when a *likely* staff member comes near.
  - The client can't see permission levels, so it uses signals you can switch on and off:
    - Creative or Spectator in the tab list;
    - tab name or team prefix keywords (default `owner, admin, mod, helper, staff, op, dev, [A], [M]`);
    - your own staff list (add names, import from the clipboard, or add nearby Creative/Spectator players).
  - It alerts within a radius (8–128 blocks, default 32), or optionally as soon as they come into view. There is a cooldown per player.
  - The alert is a screen-edge flash plus a banner with their head, name and distance. Options: color and intensity, duration, sound and volume, banner position, and a chat line only you see.
  - **What counts as staff.** Only information the server already sends you is used:
    - rank text in the tab list, team prefix, suffix or team name, or the name tag (LuckPerms ranks usually show up here);
    - **Chat Rank Signal**: the prefix in front of a player's name in chat, e.g. `[Admin] Steve: hi`;
    - **Hidden From Tab Signal**: a player you can see who isn't in the tab list, a common vanish sign (Citizens-style NPCs are skipped);
    - Creative or Spectator gamemode;
    - your own staff list.
  - It can't read permissions such as LuckPerms `/ban` or `/vanish`: servers never send other players' permissions to your client.
  - A fully vanished player isn't sent to your client at all, so nothing can show them; invisible players never get the outline.
  - **Outline Staff** (on by default): a red outline around players it flags, in a color and width you choose. It is depth-tested like Chams, so walls hide it: it never shows anyone through walls.
  - Keywords and the staff list are kept per server in `config/voidvisuals/staff_alert.json`. It only uses what the client already receives.
- **Nameswitch**: type a username to wear that player's skin and cape (looked up from Mojang and
  cached). History, favorites, and an optional local nametag.
- **Nameswitch, Other players**: give everyone, or one player, a skin and a name you choose. It shows over
  their heads, in the tab list and in Nametags, only on your screen. Chat and commands keep real names.
- **Visuals / PvP**: searchable module cards. Click a card to open its settings. Every module has
  "Reset to default".
- **Configs**: save the current setup under a name, load it later, or copy it as a share code that
  others can paste in.
- **Settings**: accent color, menu blur strength, animation speed, GUI scale and the menu key, plus
  the performance options:
  - **Potato Mode**: the lowest quality for every effect, keeping the look as close as possible.
  - **Post Effects Quality** (Low / Medium / High): resolution and passes of the blur and bloom
    (sky glow, fog blur). Low renders them at quarter resolution with a single pass.
  - **Particle Density**: scales Ambient Particles and glow particles (25–100%).
  - **Debug Overlay**: a top-left panel with FPS, frame time, and the time each module and render
    hook takes per frame. It costs nothing while off.

The menu font is **Inter** (SIL Open Font License, see `OFL-Inter.txt`), drawn as SDF text so it stays
sharp at any GUI scale. Panels are SDF rounded rectangles drawn by a custom shader. The background
blur is vanilla's own screen blur pass (`DrawContext.applyBlur`), with its radius driven by the Blur
Strength setting and faded in with the menu.

Settings save automatically (debounced) to `config/voidvisuals/`:

| File | Contents |
|---|---|
| `modules.json` | each module's on/off state and settings |
| `settings.json` | menu settings |
| `configs.json` | your saved configs |
| `cosmetics.json` | equipped cosmetics, styles and outfits |
| `characters.json` | active character and per-character settings |
| `packs.json` | pack order and per-pack settings (which packs are on lives in the game's options) |
| `nameswitch.json` | current skin, history and favorites |
| `nameswitch-others.json` | skins and names chosen for other players |
| `spotify.json` | your Spotify Client ID and login (refresh) token; don't share this file |

Folders you can drop files into (all under `config/voidvisuals/`):

| Folder | What goes in it |
|---|---|
| `capes/` | PNG capes (64×32 vanilla layout or any image) for the Custom Cape cosmetic |
| `characters/` | `.bbmodel`, or `.geo.json` with its `.png`, for imported characters |
| `packs/` | resource-pack `.zip` files |
| `nameswitch/cache/` | cached skins (managed by the mod) |
| `cache/packs/` | generated pack textures, reused on the next start; safe to delete, unused files are pruned after 14 days |

The Characters and Packs pages each have an **Open folder** button.

## Modules

### Visuals

| # | Module | What it does |
|---|---|---|
| 1 | Custom Sky | A shader sky that replaces the vanilla sky. Modes: Gradient, Aurora, Galaxy, Void. Presets: Galaxy, Sunset, Blood Moon, Ocean, Pale. Anti-aliased stars, sunset glow, optional sun, moon and clouds (color and height). Can tint the fog to match. |
| 2 | Atmosphere | Fog color (Vanilla, Match Sky or Custom), start, end and density, with separate profiles for the Overworld, Nether and End. Also No Fog, distance fog blur, and water and lava fog overrides. Blindness, Darkness and powder snow fog are never changed. |
| 3 | Ambient Particles | Dust, snow, fireflies or star motes around you. |
| 4 | Time Changer | Visual time of day, with lock, speed and presets. |
| 5 | Weather Changer | Visual clear, rain, snow or thunder, with intensity and a precipitation tint. |
| 6 | Shader Skies | Sky bloom, tint, saturation and brightness. |
| 7 | Glass Hands | Translucent first-person arms with a fresnel rim. |
| 8 | Item View | Swing animation speed, item position, rotation and scale, "no equip dip", and presets. |
| 9 | Chams | Depth-tested fill and outline on players (Others, Self, Hands), in Theme, Custom or Rainbow colors. |
| 10 | Cosmetics | Halo, animated wings and a China hat on your own player, seen in third person. Only you see them. |
| 11 | World Cubes | Floating glowing cubes and fireflies. |
| 12 | Vibrant | Saturation, contrast, brightness, bloom and RGB balance, optionally leaving the HUD and menus untouched. Turns Pale off. |
| 13 | Pale | Washed-out look: desaturation, white lift, whiter fog, cool, neutral or warm tint, and vignette. Turns Vibrant off. |
| 14 | Shockwave | Expanding Ring, Disk, Sphere or Double Ring waves on hits, kills, landings, totem pops, crystal and TNT-cart explosions, or a key. Gradient, Theme or Rainbow colors, plus radius, speed, thickness, fade curve, glow, follow ground, a screen-space distortion ripple, camera shake and footstep ripples. |

### PvP

All PvP modules are off by default.

| # | Module | What it does |
|---|---|---|
| 15 | Low Fire | Lowers and fades the first-person fire overlay. |
| 16 | Low Shield | Lowers the first-person shield and moves off-hand items. |
| 17 | Clear View | Pushes water and lava fog out and can hide the underwater overlay. |
| 18 | Hit Color | Recolors the hurt flash and adds a spark burst where you hit. |
| 19 | Totem Pop Visuals | Smaller floating totem, tinted totem particles, a marker ring and a pop counter over players. |
| 20 | Cart Visuals | Depth-tested TNT-minecart outline, a fuse countdown, an explosion wave, less smoke and highlighted rails. |
| 21 | Crystal Visuals | Crystal scale, spin and bob, tint, fewer blast particles, and glow on charged respawn anchors. |
| 22 | Diamond SMP Pack | One-click PvP preset. The "Changes" row lists every change before you enable it. Turning it off (or pressing Undo) restores exactly what it changed. |
| 23 | Custom Crosshair | Cross, Dot, Circle, Plus Dot or X styles, with size, gap, thickness, color, outline, a hit marker, a dynamic gap and an attack cooldown bar. It only appears where vanilla would draw its crosshair. |
| 24 | Damage Tint | A screen-edge flash when you're hurt and a pulsing low-health vignette. |

## Performance

- A module that is off costs nothing: its event listeners are skipped and its render hooks return
  before doing any work.
- Generated pack textures are cached on disk (`config/voidvisuals/cache/packs/`), so restarts with
  the same packs skip most of the recoloring work.
- The menu caches text widths, and the bundled fonts are subset to the scripts Minecraft can show
  (Latin, Greek, Cyrillic, IPA, punctuation and symbols), which cut the jar from 1.46 MB to 1.03 MB.
- If frames drop, turn on **Settings → Debug Overlay** to see which module costs time, then lower
  **Post Effects Quality** or turn on **Potato Mode**.

## Compatibility

- The hooks into rendering classes (sky, fog, weather, world, particles, overlays, held items) are
  in a separate mixin config, `voidvisuals.render.mixins.json`, where they are optional. If another
  mod has rewritten one of those methods, only that effect is skipped, and the log names it. The
  game does not crash.
- **Sodium**: Void Visuals doesn't hook terrain rendering. Its hooks are in vanilla classes Sodium
  leaves in place: sky, fog, weather, entity rendering through the command queue, HUD and particles.
- **Iris**: when a shader pack is active, the shader pack owns the sky and post-processing. Custom Sky
  then stands down, and Void Visuals' post effects (Shader Skies, fog blur, distortion ripple, Vibrant
  and Pale grading, the damage vignette) switch off. Everything else keeps working. With Iris
  installed but no pack enabled, all features work.
- Detection runs through Fabric Loader (`isModLoaded`) plus a reflective Iris API check, so neither
  mod is needed at compile time.

## How it renders (short version)

- **World geometry** (waves, particles, cubes, outlines, labels) is drawn at the end of the main world
  pass (`WorldRenderEvents.END_MAIN`). It goes into the entity vertex consumers, so vanilla flushes it
  with its own depth buffer.
- **Post effects** run in three places:
  - after the world but before the hand (sky bloom, fog blur, ripple);
  - right before the GUI (Vibrant or Pale grading and the damage vignette);
  - optionally after the GUI (grading with "Keep UI Unaffected" off).
- They use the 1.21.11 `RenderPipeline` / `RenderPass` API with one std140 uniform block (`VVPost`).
- **Custom Sky** replaces the vanilla sky disc with a fullscreen-triangle shader. View rays are rebuilt
  from the inverse view-projection matrix, so it lines up with the camera and FOV.
- **Chams** re-submit the player model through the command queue with two translucent layers:
  - fill: depth-tested with a small depth bias;
  - outline: an inverted hull that discards front faces.

## License

MIT for the code (see `LICENSE`). The Inter font is under the SIL Open Font License 1.1
(`OFL-Inter.txt`).
