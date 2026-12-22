# Dune Client v1

Formerly Void Visuals. The mod id and config folder are still `voidvisuals`, so settings, saved configs and
share codes carry over. Remove the old `void-visuals` jar when you install this one.

A client-side visuals mod for Minecraft **1.21.11** (Fabric). It adds a custom sky, fog, color grading,
world effects and PvP readability tweaks, plus cosmetics, playable characters, emotes and a skin
switcher, all in one text-only settings menu with shareable configs.

It works on vanilla servers and sends no packets a vanilla client wouldn't send. Cosmetics are drawn
only on your screen unless you turn on **Cosmetics → Sync**, which shares your choices with other Dune
Client users through a server you host (see [Cosmetics sync](#cosmetics-sync)).

## Fair play

Out of the box, nothing in Dune Client gives an unfair advantage. Eighteen modules are the
exception, and all are **off by default**:

- **Freecam** flies the camera through blocks, so it can show what's behind walls.
- **Geode Finder** highlights amethyst geodes through terrain, which is X-ray.
- **Block ESP** shows any blocks you pick through terrain, which is X-ray.
- **Storage ESP** highlights containers through terrain, which is X-ray too.
- **Player ESP** shows other players through walls.
- **Tracers** draws lines to players, mobs and items through walls.
- **Nametags** shows name tags with health and gear through walls.
- **Sus Chunk Finder** marks chunks where players probably built, using blocks you can't see.
- **Prime Chunk Finder** marks chunks that very likely hold a base, also using blocks you can't see.
- **Shieldbreaker** switches to your axe when you hit a blocking player, which automates part of a fight.
- **Auto Stun Slam** adds a mace hit after breaking a shield, which automates part of a fight too.
- **Attack Aura** fights other players for you. Almost every server bans this.
- **Auto Anchor** charges and blows up a respawn anchor with one click, which automates part of a fight.
- **Fast Crystal** speeds up placing and breaking end crystals, which some servers ban.
- **Auto Totem** puts totems in your offhand for you, which most servers ban.
- **Auto Miner** finds blocks through terrain, which is X-ray, and mines them for you.
- **Base Hunter** digs tunnels for you and finds bases through terrain, which is X-ray.
- **Schematic Builder** places blocks and walks for you, which most servers ban.

Many servers treat seeing through walls and combat automation as cheating and may ban you for it. Check the server's rules
before you turn any of them on. Everything below describes the mod with those eighteen off.

- **No ESP, no X-ray.** Nothing is drawn through walls. Every world overlay (chams, outlines,
  markers, text) is depth-tested against the scene.
- **Chams are depth-tested only.** The fill and outline cover only the parts of a player you can
  already see. There is no through-walls option, and invisible players are skipped.
- **No reach, hitbox or movement changes, and no gameplay automation.** Auto Reconnect
  (off by default) only joins the server again; it never acts in the world. Crystal and cart scaling change only
  the drawn model.
- **No extra packets.** The mod only *reads* what the client already receives (explosions, totem
  pops, your own attacks).
- **Time and weather changes are visual only.** The overrides apply only while a frame is being drawn
  (and to rain splashes and sounds). Client-side gameplay checks, such as trident riptide
  prediction, still see the server's real weather and time.
- **Swing speed is animation only.** The swing packet is sent on every swing exactly as in vanilla.
- **Your real player sends nothing while Freecam is on.** It stays where it is and gets no input.
- **Cosmetics, characters and Nameswitch never touch the Minecraft server.** Your real skin and name
  stay the same for everyone else. With Cosmetics → Sync on, your cosmetic choices go to the sync
  server you set, not to the Minecraft server.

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
2. Put `dune-client-v1.jar` in `mods`.
3. Start the game and press **Right Shift** to open the menu. You can rebind it under Settings.

## Build from source

Needs JDK 21. The first build downloads Minecraft and the mappings.

```sh
./gradlew build            # jar in build/libs/dune-client-v1.jar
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

- **Home**: text cards for Visuals, PvP, Configs and Settings, with how many modules are on. The
  menu has no icons or logos.
- **Cosmetics**: hats, capes, wings, back items, auras, halos, pets, masks and weapons, all original and
  procedural. Each has materials (solid, metallic, glass, glow, gradient, rainbow, galaxy, holo,
  outline) and colorways. Save outfits, and use emotes from the wheel.
  - Every cosmetic is attached to a part of the player model, so it follows walking, sprinting,
    sneaking, swimming, riding and elytra flight: hats, halos and masks to the head, wings and back
    items to the upper back, capes to the shoulders, auras around the body.
  - Cosmetic capes replace the vanilla cape, and capes are hidden while you wear an elytra. Back
    items move out of the way of a chestplate or a vanilla cape.
  - **Swords, Axes, Maces and Tridents** each have their own tab and change how that held weapon
    looks (either hand), in first and third person. For swords:
    Ember Greatsword, Dawn Axe, Nebula Pickaxe, Inferno Axe, Cinder Scythe, Frost Scythe, Sunsteel
    Axe, Abyss Sickle, Twinblade Axe and Harvest Scythe. They are original voxel models; the blade or head takes the cosmetic's
    colors. The four axes can be worn on axes too, with their own colors there. Maces: Meteor Mace, Star
    Mace and Glacier Maul. Tridents: Tide Trident, Storm Fork and Infernal Trident. The item itself is
    unchanged: same reach, same damage. The wardrobe preview holds the weapon so you can see it.
  - **Sword, Axe, Mace and Trident Size** (on those tabs and in the Cosmetics module, 0.5x to 2x)
    resize the held weapon, with or without a cosmetic on. Only the look changes, not reach.
- **Characters**: play as a 3D character instead of your skin. Built in is **Doom**: steel armor, an iron
  mask and a hooded green cloak, with a cape that swings as you move and a skirt that gives way to your
  legs. Or import your own Blockbench `.bbmodel` or Bedrock `.geo.json` + PNG. Per-character colors,
  scale, first-person arm and a bone-mapping editor. Worn armor is hidden while you play as a
  character; an elytra still shows and replaces Doom's cape.
- **Utility → Freecam** (**F4**): fly the camera through blocks and walls, like spectator mode,
  while your player stays where it is. Works in singleplayer and multiplayer.
  - The camera is a client-only entity, never added to the world or sent to the server.
  - While it's on, your real player gets no movement, attacks, item use, block breaking, picking, dropping or slot changes.
  - Settings: horizontal and vertical speed (scroll to change it while flying), smooth acceleration, show your own body, hide hand or HUD, a return key, three tripod slots and an ON/OFF toast.
  - It turns off on death, dimension change or disconnect, and the camera goes back to your player.
  - It can see through walls, which many servers count as cheating. See [Fair play](#fair-play).
  - Own implementation; no code from other freecam mods.
- **Visuals → Player ESP** (off by default): shows other players through walls. Invisible players stay hidden.
  - Style: Outline (the player's shape), Box or 2D. **Outline Color** sets the color, or Distance Colors goes from red (close) to green (far).
  - Boxes can be lines, fill or both, with their own fill color, opacity and a distance at which they fade out.
- **Visuals → Tracers** (off by default): lines from the middle of your screen to players, also through walls and behind you.
  - Players, Hostile Mobs, Other Mobs and Items each have a switch and a color, or Distance Colors goes from red (close) to green (far).
  - Line To picks the head, body or feet; Stem adds a line along their height. Width, Range and a Toggle Key. Invisible players stay hidden.
- **Visuals → Nametags** (off by default): bigger name tags that replace the vanilla ones, also through walls.
  - Health, Distance, Ping, Gamemode, Gear (armor and held items with durability) and Enchantments each have a switch.
  - Through Walls off shows them only for players you can see. Own Tag, Mobs and Items add more tags.
  - Name Color (team colors stay), Scale, Background, Range and a Toggle Key. Invisible players stay hidden.
- **PvP → Auto Totem** (off by default): moves a totem from your inventory to your offhand, also while a chest is open.
  Most servers ban this, nothing hides it, and a warning shows each time it turns on.
  - **When**: Always, or Low Health, which takes one at the chosen health or before a fall that would leave you there.
  - **Put Back** returns the shield or other item you had once you've healed. **Warn** says when you've run out.
- **PvP → Fast Crystal** (off by default): faster end crystals for clicks you make yourself. It never aims, hits or places for
  you. Some servers ban this, nothing hides it, and a warning shows each time it turns on.
  - **Instant Break**: a crystal you hit disappears at once, so you can place the next one without waiting for your ping.
    One the server keeps comes back about half a second later. With Weakness, a hit that does no damage leaves it there.
  - **Fast Place** with **Place Delay**: how often holding use places a crystal on obsidian or bedrock, from every tick (1) to
    the normal game's 4 ticks.
- **PvP → Auto Anchor** (off by default): click a respawn anchor once, with anything in your hand, and it puts in one glowstone
  from your hotbar, blows the anchor up and goes back to your item. Many servers ban this, nothing hides it, and a warning
  shows each time it turns on.
  - **Blow Up Delay** sets the time between the glowstone and the blast: 1 tick (50 ms) by default, 0 for both at once, up to 10.
    Look away before it's over and the anchor stays charged; the next click blows it up.
  - Placing the anchor stays up to you, and holding the button after placing doesn't set it off; it takes a new click.
  - It does nothing in the Nether, where anchors don't explode, while you sneak, or with glowstone in your offhand.
- **PvP → Shieldbreaker** (off by default): when you hit a player whose shield would block it, the hit is made with an
  axe from your hotbar, which disables the shield. It never attacks for you, and anti-cheats may detect it.
  - Switch Back returns to the item you were holding. Only With Sword limits it to when you hold a sword.
- **PvP → Auto Stun Slam** (off by default): when you hit a blocking player, an axe disables the shield, a mace hit
  follows, and you're back on the item you were holding, whatever it was, spears too. Needs an axe and a mace in your hotbar.
  - A mace only hits hard after a fall of over 1.5 blocks. Click earlier in a fall and it holds the mace until then. On the
    ground or in a normal jump the mace hit is weak (under one heart).
  - Smash Only (off by default) acts only once you've fallen far enough for a smash.
  - With Shieldbreaker on too, the slam goes first and Shieldbreaker handles the hits it skips.
  - A warning that anti-cheats may flag you shows each time it turns on.
- **PvP → Attack Aura** (off by default): fights the nearest player you can see. Almost every server bans this, and nothing
  hides it: use it on your own server or with people who agreed. The same warning shows each time it turns on.
  - Gamemode: Sword, Axe, Mace (wind charge up, then smash), SMP, Diamond SMP or UHC. It uses what's in your hotbar.
  - The SMP and UHC modes also eat a golden apple at **Eat Below** hearts and raise an offhand shield against bows,
    crossbows and falling maces. SMP keeps a totem in the offhand, the others a shield.
  - SMP and Diamond SMP throw an ender pearl from 10 blocks away; UHC shoots a bow from 8. Lava isn't used.
  - It heals early if the damage coming in would kill you before an apple is eaten, and eats food before hunger stops healing.
  - **Fight Style**: Crits (hits hardest), Combo (sprint hits that keep knocking them back) or Balanced (two knockback hits, then
    a crit; always crits someone in a web). Balanced is the default.
  - **Water Out**: caught in a cobweb, it pours a water bucket on the floor away from the opponent, at a spot that varies, and
    takes the water back once free. In a tight place it pours straight onto the web.
  - **Webbing**: webs the opponent right after breaking their shield, after a hit, or when they run, and keeps out of the webs itself.
  - **Wall Trap**: beside a wall, a web goes at their head, a pressure plate at their feet (water can't get in there), and solid
    blocks around them, open towards you. It then hits the legs and replaces the web if it goes.
  - Needs a water bucket, cobwebs, a pressure plate and solid blocks such as obsidian in the hotbar. Healing potions, other
    splash potions and bottles o' enchanting also come from the inventory.
  - **Potions** throws healing potions and renews Strength, Speed and Fire Resistance with 5 seconds left.
  - **Smart Mend** repairs Mending armor with bottles o' enchanting while nobody is within 12 blocks. Nearly whole pieces come
    off so the XP goes to the worn ones, and everything goes back on when someone comes within 9 blocks.
  - **Aggro** keeps attacking an opponent who is nearly dead or eating instead of healing first, and pearls in from 7 blocks.
  - **Drain** places a cobweb from your hotbar into water the opponent put down, which removes it; lakes and rivers are left
    alone. It also pearls in from 5 blocks and skips potions, food and mending while the opponent mends or has armor off.
  - Normal reach, never through walls. It walks in, waits for a full charge, fights in the chosen style and breaks shields with an axe.
  - Friends are never attacked. Teammates, invisible, Creative and Spectator players are skipped.
  - It stops when you press its Toggle Key, open a menu, die or change worlds, and doesn't walk off drops over 4 blocks.
- **Utility → Block ESP** (off by default): shows blocks you pick through terrain.
  - **Blocks → Edit** opens a searchable list of every block. Click a row to switch it on, click its color to change it.
  - Shape: Lines, Fill or Both. Touching blocks of one type become one shape. Tracers draw a line to each group.
  - Shows up to 40,000 blocks, nearest first, in the chunks your game has loaded.
- **Utility → Auto Miner** (off by default): digs to the nearest block you picked, mines it, picks up the drop and goes on.
  Many servers ban this, and a warning shows each time it turns on.
  - **Blocks → Edit** picks what to mine, from the same list as Block ESP. Range up to 128 blocks, in the chunks your game has loaded.
  - It uses the best tool in your hotbar, goes down in steps, never straight down, and leaves alone any block touching lava or water and all containers.
  - **Fight Mobs**: hits mobs that come close, walks up to archers, and hits creepers and backs off before they explode. Calm endermen
    and piglins are left alone. It stops near a Warden, Wither, Ender Dragon, Ravager or Elder Guardian.
  - It stops on its Toggle Key, low health, damage that isn't from a mob, a full inventory, or when no tool fits or the tool is
    about to break. It pauses while a menu is open. **Log Out on Low Health** (off by default) also leaves the server.
- **Utility → Base Hunter** (off by default): digs a tunnel the way you face until it finds a base, then logs out with
  "Found base", its type, the coordinates and what is there. Many servers ban this, and a warning shows each time it turns on.
  - **Hints:** Sus and Prime Chunk Finder marks close together (**Chunk Marks**), or containers close together (**Storage**).
    Both work with those modules off. **Ignore Near Start** skips your own base.
  - **Types:** pick any of **SMP Bases** (chests, beds, work blocks, often villagers), **Media Bases** (gambling halls with droppers,
    lamps and redstone, or big glass, concrete and quartz builds), **Farms** (hoppers with redstone, or many spawners) and
    **Stashes** (lots of chests or shulker boxes). The "Found base" screen names the type.
  - **Skip Griefed:** digs on when a base looks blown up, broken, burnt or flooded with lava.
  - **Built-in AI:** small neural networks inside the mod decide from the blocks around a hint. It needs no account, key or
    internet, and nothing is sent anywhere. **AI Certainty** (80 %) sets how sure it must be.
  - **Freecam look:** the camera flies over while you stand still, and a picture is saved in `screenshots`. The picture is for
    you; the AI judges the blocks, not the picture.
  - **Log Out Below** (7 hearts) leaves the server at low health, also while the camera is away. Auto Reconnect doesn't rejoin.
  - **Avoid Caves** goes around caves, mineshafts, water and lava. **Fight Mobs** works as in Auto Miner; it logs out near a Warden or boss.
  - **Mend Pickaxe** throws bottles o' enchanting from your inventory when a Mending pickaxe gets low, then puts your offhand item
    back. A worn-out pickaxe is swapped for a spare one from your inventory.
- **Utility → Schematic Builder** (off by default): builds a schematic for you, block by block, from what's in your
  inventory. Most servers ban this, nothing hides it, and a warning shows each time it turns on.
  - **With Litematica:** place the schematic there as usual and keep the placement selected. The module builds exactly that
    placement, turned and mirrored the same way, and stops if you move it. Placements with sub-regions you moved on their own
    aren't supported.
  - **Without Litematica:** put a `.litematic`, `.schem` or `.nbt` file into the `schematics` folder (**Schematics Folder** opens
    it), pick it under **Schematic** and press **Load**. **Place Here**, **Move** and **Turn** set where it goes, and **Preview**
    shows what's still missing, in red where another block is in the way. It stays where you put it when you rejoin.
  - **Smoothness**, 1 to 10: at 1 it snaps to each spot and builds as fast as it can; at 10 it turns slowly and smoothly and
    takes its time. The pace is steady at every level.
  - It works from the bottom up, moves blocks from the inventory to the hotbar when it needs them, and tells you what's missing
    when it runs out. Give it more and it goes on.
  - For high places it stacks **Scaffold Blocks** (dirt and similar) and removes them at the end. It sneaks at edges, never drops
    more than three blocks, and never breaks blocks that were there before.
  - Water goes in last, from the top, once the walls are up; kelp and seagrass follow when it's calm. Bring water buckets.
  - It stops at **Low Health**, under water or when something hurts you. **Fight Mobs** deals with mobs that come close.
- **Utility → Storage ESP** (off by default): shows containers through terrain, as outlines or filled boxes.
  - Chests, trapped chests, ender chests, shulker boxes, barrels and other containers each have a switch and a color.
  - Range up to 256 blocks, within the chunks the server has sent. It can't show what's inside.
- **Utility → Sus Chunk Finder** (off by default): marks chunks with signs of player bases.
  - Signs: fully grown kelp, very long vines, fully grown amethyst, sideways deepslate, sculk away from the deep dark, and blocks that never generate (beacons, pistons, shulker boxes and more).
  - Each sign has a switch and an amount that is enough by itself. Smaller amounts of several signs add up.
  - **Sensitivity** (1–10) scales every amount: 5 uses them as set, 10 needs half. Marks stay after a chunk unloads, until you leave the world.
- **Utility → Prime Chunk Finder** (off by default): marks chunks in green that very likely hold a base or farm.
  - Signs: Redstone (pistons, repeaters, observers and more), Hoppers, Storage, Workshop (furnaces, blast furnaces, beds and more), Farms and Building (glass, concrete, metal blocks).
  - A chunk needs enough of them and at least two different signs (**Signs Needed**). Each sign has a switch and an amount.
  - Villages, trial chambers, ancient cities and other natural structures stay unmarked at the default settings.
- **Utility → Auto Reconnect** (off by default): joins the server again after a kick, a lost connection or
  a failed connect, and keeps trying until you're in the world.
  - Settings: delay (5 s), max attempts (0 = unlimited) and a countdown on the disconnect screen.
  - **Cancel** on that screen stops it. Leaving on purpose never reconnects.
- **Utility → Geode Finder** (off by default): outlines amethyst geodes, through terrain.
  - Finds budding amethyst, amethyst blocks, and amethyst clusters and buds. Calcite and smooth
    basalt (the geode shell) are optional.
  - Settings: range (16–128 blocks), color (pink by default), Outline or Filled.
  - Chunks are scanned on a background thread and cached per chunk. Placing or breaking a block
    rescans only its chunk.
  - This is X-ray, which many servers count as cheating. See [Fair play](#fair-play).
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
| `nameswitch.json` | current skin, history and favorites |
| `nameswitch-others.json` | skins and names chosen for other players |
| `spotify.json` | your Spotify Client ID and login (refresh) token; don't share this file |

Folders you can drop files into (all under `config/voidvisuals/`):

| Folder | What goes in it |
|---|---|
| `capes/` | PNG capes (64×32 vanilla layout or any image) for the Custom Cape cosmetic |
| `characters/` | `.bbmodel`, or `.geo.json` with its `.png`, for imported characters |
| `nameswitch/cache/` | cached skins (managed by the mod) |

The Characters page has an **Open folder** button.

## Cosmetics sync

Off by default. With it on, other Dune Client users who use the same sync server see your
cosmetics, character and emotes, and you see theirs, on any Minecraft server.

1. Host the server for free on Render ([steps](server/README.md#host-it-for-free-on-render)), or run it
   on a machine the players can reach: `python3 server/server.py` (Python 3.9 or
   newer, nothing to install). It listens on port 8787. [`server/README.md`](server/README.md) has
   the Docker steps, settings and the API.
2. In the game: **Visuals → Cosmetics → Sync** on, and set **Server** to its address, for example
   `http://203.0.113.5:8787`.
3. The Cosmetics page shows the sync status, such as `Sync: Connected · live`.

What is sent: your UUID and your cosmetic choices (equipped items, their styles, the built-in
character you play, and the emote you start). Nothing else from your game or the Minecraft server
is sent. Imported characters and custom cape images stay local, so others see the cape pattern
instead.

The mod asks the sync server for the looks of players near you, about once a second, and caches them
for two minutes. If the server is down, cosmetics you already have stay on screen, nothing blocks
the game, and it retries in the background.

## Modules

### Visuals

| # | Module | What it does |
|---|---|---|
| 1 | Custom Sky | A shader sky that replaces the vanilla sky. Modes: Gradient, Aurora, Galaxy, Void. The default look is Dune. Presets: Dune, Dune Night, Sandstorm, Galaxy, Sunset, Blood Moon, Ocean, Pale. Anti-aliased stars, sunset glow, optional sun, moon and clouds (color and height). Can tint the fog to match. |
| 2 | Atmosphere | Fog color (Vanilla, Match Sky or Custom), start, end and density, with separate profiles for the Overworld, Nether and End. Also No Fog, distance fog blur, and water and lava fog overrides. Blindness, Darkness and powder snow fog are never changed. |
| 3 | Ambient Particles | Dust, snow, fireflies or star motes around you. |
| 4 | Time Changer | Visual time of day, with lock, speed and presets. |
| 5 | Weather Changer | Visual clear, rain, snow or thunder, with intensity and a precipitation tint. |
| 6 | Shader Skies | Sky bloom, tint, saturation and brightness. |
| 7 | Glass Hands | Translucent first-person arms with a fresnel rim. |
| 8 | Item View | Swing animation speed, item position, rotation and scale, "no equip dip", and presets. |
| 9 | Chams | Depth-tested fill and outline on players (Others, Self, Hands), in Theme, Custom or Rainbow colors. |
| 10 | Player ESP | Shows players through walls as an outline, 3D box or 2D rectangle, in any color. Off by default. |
| 11 | Tracers | Lines to players, mobs and items, also through walls. Off by default. |
| 12 | Nametags | Name tags with health, distance and gear, also through walls. Off by default. |
| 13 | Cosmetics | Your wardrobe, characters and emotes. Only you see them, unless Sync is on (see [Cosmetics sync](#cosmetics-sync)). |
| 14 | World Cubes | Floating glowing cubes and fireflies. |
| 15 | Vibrant | Saturation, contrast, brightness, bloom and RGB balance, optionally leaving the HUD and menus untouched. Turns Pale off. |
| 16 | Pale | Washed-out look: desaturation, white lift, whiter fog, cool, neutral or warm tint, and vignette. Turns Vibrant off. |
| 17 | Shockwave | Expanding Ring, Disk, Sphere or Double Ring waves on hits, kills, landings, totem pops, crystal and TNT-cart explosions, or a key. Gradient, Theme or Rainbow colors, plus radius, speed, thickness, fade curve, glow, follow ground, a screen-space distortion ripple, camera shake and footstep ripples. |

### PvP

All PvP modules are off by default.

| # | Module | What it does |
|---|---|---|
| 18 | PvP Overlay | Every PvP look in one module: one switch for all, and a switch and settings for each part (listed below). |
| 19 | Auto Totem | Puts totems in your offhand, always or at low health. Off by default. Most servers ban this. |
| 20 | Shieldbreaker | When you hit a blocking player, hits with an axe from your hotbar and switches back. Off by default. This automates part of a fight. |
| 21 | Auto Stun Slam | When you hit a blocking player while falling, breaks the shield with an axe and follows with a mace. Off by default. This automates part of a fight. |
| 22 | Attack Aura | Fights the nearest visible player for you: Sword, Axe, Mace, SMP, Diamond SMP or UHC. Off by default. Almost every server bans this. |

Parts of **PvP Overlay** (all on when you first turn it on, except the ones marked off):

| Part | What it does |
|---|---|
| Low Fire | Lowers and fades the first-person fire overlay. |
| Low Shield | Lowers the first-person shield and moves off-hand items. |
| Clear View | Pushes water and lava fog out and can hide the underwater overlay. |
| Hit Color | Recolors the hurt flash and adds a spark burst where you hit. |
| Hit Effects | Ripple, splash, crit stars, afterglow and a kill beam where you hit. Off at first. |
| No Hurt Cam | Removes the screen shake when you take damage. Off at first. |
| Totem Pop Visuals | Smaller floating totem, tinted totem particles, a marker ring and a pop counter over players. |
| Cart Visuals | Depth-tested TNT-minecart outline, a fuse countdown, an explosion wave, less smoke and highlighted rails. |
| Crystal Visuals | Crystal scale, spin and bob, tint, fewer blast particles, and glow on charged respawn anchors. |
| Custom Crosshair | Cross, Dot, Circle, Plus Dot or X styles, with size, gap, thickness, color, outline, a hit marker, a dynamic gap and an attack cooldown bar. It only appears where vanilla would draw its crosshair. |
| Damage Tint | A screen-edge flash when you're hurt and a pulsing low-health vignette. |

### Utility

| # | Module | What it does |
|---|---|---|
| 23 | Freecam | Fly the camera through blocks while your player stays put. Can see through walls. |
| 24 | Geode Finder | Outlines amethyst geodes through terrain. Off by default. This is X-ray. |
| 25 | Storage ESP | Outlines chests, shulker boxes, barrels and other containers through terrain. Off by default. This is X-ray. |
| 26 | Block ESP | Shows blocks you pick through terrain, each in its own color, with optional tracers. Off by default. This is X-ray. |
| 27 | Auto Miner | Digs to blocks you pick, mines them and fights off mobs. Off by default. This is X-ray and plays for you. |
| 28 | Sus Chunk Finder | Marks chunks with signs of player bases. Off by default. Uses blocks you can't see, like X-ray. |
| 29 | Prime Chunk Finder | Marks chunks that very likely hold a base or farm, in green. Off by default. Uses blocks you can't see, like X-ray. |
| 30 | Auto Reconnect | Rejoins the server after a kick, lost connection or failed connect. Off by default. |
| 31 | Staff Alert | Warns when likely staff come near. |
| 32 | Spotify | HUD card with the song playing on your Spotify. |
| 33 | HUD Widgets | Watermark, Dynamic Island, keybinds, potions, armor (durability per piece and held item, beside the hotbar or in a column) and target HUD. |
| 34 | Base Hunter | Tunnels until its built-in AI finds a base, then logs out with "Found base". Off by default. This is X-ray and plays for you. |
| 35 | Fast Crystal | Crystals you hit disappear at once, and holding use places them faster. Off by default. Some servers ban this. |
| 36 | Auto Anchor | One click charges a respawn anchor and blows it up. Off by default. Many servers ban this. |
| 37 | Schematic Builder | Builds a schematic from your inventory, also one placed in Litematica. Off by default. Most servers ban this. |

## Performance

- A module that is off costs nothing: its event listeners are skipped and its render hooks return
  before doing any work.
- Geode Finder copies only chunk sections that contain amethyst (a palette check), and scans them
  on one background thread, nearest chunks first.
- The menu caches text widths, and the bundled fonts are subset to the scripts Minecraft can show
  (Latin, Greek, Cyrillic, IPA, punctuation and symbols), which cut the jar from 1.46 MB to 1.03 MB.
- If frames drop, turn on **Settings → Debug Overlay** to see which module costs time, then lower
  **Post Effects Quality** or turn on **Potato Mode**.

## Compatibility

- The hooks into rendering classes (sky, fog, weather, world, particles, overlays, held items) are
  in a separate mixin config, `voidvisuals.render.mixins.json`, where they are optional. If another
  mod has rewritten one of those methods, only that effect is skipped, and the log names it. The
  game does not crash.
- **Sodium**: Dune Client doesn't hook terrain rendering. Its hooks are in vanilla classes Sodium
  leaves in place: sky, fog, weather, entity rendering through the command queue, HUD and particles.
- **Iris**: when a shader pack is active, the shader pack owns the sky and post-processing. Custom Sky
  then stands down, and Dune Client' post effects (Shader Skies, fog blur, distortion ripple, Vibrant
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
