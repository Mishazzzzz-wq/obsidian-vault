---
tags: [voidvisuals, changelog]
---
# Changelog

#voidvisuals · [[Roadmap]]

## 2026-12-22 — More weapon looks and size sliders #dune #cosmetics
- **Axes, maces and tridents can be swapped too**, each on its own wardrobe tab, so every weapon can wear a different look. The old Weapons tab is now called **Swords**; saved looks and outfits carry over. Code: `cosmetic/WeaponType.java`, `cosmetic/WeaponRenderer.java`.
- **Six new voxel designs:** Meteor Mace, Star Mace, Glacier Maul, Tide Trident, Storm Fork and Infernal Trident. Dawn, Inferno, Sunsteel and Twinblade Axe can be worn on axes as well as swords. Code: `cosmetic/content/Maces.java`, `Tridents.java`.
- **Size sliders:** Sword, Axe, Mace and Trident Size (0.5x to 2x), on the wardrobe tabs and in the Cosmetics module. They also resize vanilla weapons, around the hand. Reach and damage don't change.
- **Wardrobe in small windows:** when there's little room under the tabs, they now scroll together with the list. Code: `ui/page/CosmeticsPage.java`.

## 2026-12-22 — PvP Overlay #dune #pvp
- **PvP Overlay** puts eleven modules into one: Low Fire, Low Shield, Clear View, Hit Color, Hit Effects, No Hurt Cam, Totem Pop Visuals, Cart Visuals, Crystal Visuals, Custom Crosshair and Damage Tint. One switch for all, and each part keeps its own switch and settings. Code: `module/impl/pvp/PvpOverlay.java`, parts in `module/Module.java`.
- **Old saves, saved configs and share codes carry over** (`config/ConfigManager.java`): the parts you had on stay on. With none on, turning the overlay on starts the nine parts PvP Preset used to turn on.
- **PvP Preset removed**, because the overlay's switch does its job. Its slightly different values (such as 25% blast particles) are gone.

## 2026-12-22 — Nameswitch for other players #dune #nameswitch
- **Other players** (button on the Nameswitch page): choose a skin, a name or both for everyone, or for one player. A player's own line goes before everyone's, and names keep their team color. Shown over heads, in the tab list and in Nametags, only on your screen. Code: `nameswitch/OtherPlayers.java`, `ui/page/OtherPlayersPage.java`.

## 2026-12-22 — Doom replaces the old characters #dune #characters
- **Doom**: a new, smooth 3D character with an iron mask, steel armor, gold clasps, belt and holster, and a hooded green cloak. The cape swings with your speed and the skirt gives way to your legs. Code: `character/content/Doom.java`, `DoomSculpt.java`.
- **Removed** the six old box-built characters (Iron Tyrant, Sea Sponge Buddy, Void Knight, Neon Ninja, Robo Unit, Shadow Wraith). Whoever wore one gets their normal skin back. Importing your own models still works.
- **Smooth models:** new mesh builder with shared corners, soft shading, and separate looks for steel, cloth, gold and leather. Code: `character/mesh/`, `Brush.mesh`, `Paint.surface`.
- **Faster cosmetics:** solid shapes are no longer sorted by distance every frame, and triangle pairs go out as one quad. Code: `cosmetic/Recorder.java`.

## 2026-12-22 — Schematic Builder #dune #utility
- **Schematic Builder** (Utility, off by default): builds the placement selected in Litematica, or a file from the `schematics` folder, block by block from your inventory. **Smoothness** goes from fast and snappy (1) to slow and smooth (10). Code: `module/impl/utility/SchematicBuilder.java`, `schematic/`, `mixin/BlockItemAccessor.java`.
- **Water and kelp farms:** water goes in after the walls, water plants after the water.

## 2026-12-22 — Auto Anchor #dune #pvp
- **Auto Anchor** (PvP, off by default): one click on a respawn anchor puts in glowstone, blows it up after a set delay (**Blow Up Delay**, 1 tick by default) and goes back to your item. Code: `module/impl/pvp/AutoAnchor.java`, `mixin/ClientPlayerInteractionManagerMixin.java`.

## 2026-12-22 — Fast Crystal #dune #pvp
- **Fast Crystal** (PvP, off by default): crystals you hit disappear at once (**Instant Break**), and holding use places them every 1 to 4 ticks (**Fast Place**). Code: `module/impl/pvp/FastCrystal.java`, `mixin/UseDelayMixin.java`.

## 2026-12-22 — Base types, grief check, Auto Stun Slam fix #dune #utility #pvp
- **Base Hunter looks for types:** SMP bases, gambling and media bases, automated farms and stashes, each with a switch. Code: `BaseDetector.java`, `ai/BlockKinds.java`, `assets/voidvisuals/ai/blocks.json`.
- **Skip Griefed:** a second small network spots ragged walls, holes, fire, spilled lava and scattered items, and it digs on. Code: `GriefCheck.java`, `tools/base-ai/grief.py`.
- **Fixed: Auto Stun Slam only broke the shield.** Without a fall of over 1.5 blocks it left the hit to Shieldbreaker. The mace now always follows the axe and waits for the fall if you click early. It also works from a spear, whose stab never reached the module (`mixin/SpearAttackMixin.java`).

## 2026-12-22 — Base Hunter #dune #utility
- **Base Hunter** (Utility, off by default): tunnels until it finds a base, looks at it with Freecam, saves a picture and logs out with "Found base". It goes around caves, mends or swaps its pickaxe, fights mobs and logs out below 7 hearts. Code: `module/impl/utility/BaseHunter.java`, `BaseDetector.java`, `BaseInspector.java`.
- **Built-in AI:** a small neural network that runs inside the mod, with no account or internet. Code: `ai/BaseAi.java`; training: `void-visuals/tools/base-ai/`.
- **Shared parts:** the digging moved out of Auto Miner into `mine/PathDigger.java`. New: `mine/CaveRule.java`, `mine/PickaxeCare.java`, `util/LogOut.java`.

## 2026-12-22 — Free hosting for cosmetics sync #dune #cosmetics
- **Sync can run on free hosting:** `render.yaml` at the top of the repository sets up the cosmetics server on Render. The server reads the port the host gives it and limits requests per player behind a proxy (`VV_PROXY`).
- **Looks come back by themselves:** the mod sends your look again after the server restarted, and keeps a free server awake while you play. Code: `sync/CosmeticSync.java`.

## 2026-12-22 — Dune skies and environment #dune #visuals
- **Dune is the default look** of Custom Sky (sand sky and clouds, amber aurora), the custom fog tints in Atmosphere, dust in Ambient Particles, Shader Skies, World Cubes and Shockwave.
- **New presets:** Dune, Dune Night and Sandstorm in Custom Sky; Dune Haze in Atmosphere. The older ones are still there.
- Saved looks that were still the old default switch over once (`config/DuneLooks.java`). Changed looks, saved configs and share codes stay as they are.

## 2026-12-22 — Dune Client v1, Prime Chunk Finder #dune #utility
- **Renamed:** Void Visuals v3 is now **Dune Client v1**, with the jar `dune-client-v1.jar`. The mod id, config folder and code packages stay `voidvisuals`.
- **Dune theme:** sand-yellow accent and warm dark panels. The old purple default switches over by itself; a color the user picked stays. "Dune" is the first gradient theme in the Panels menu.
- **Prime Chunk Finder** (Utility, off by default): green marks on chunks that very likely hold a base or farm. Code: `module/impl/utility/PrimeChunkFinder.java`, shared part in `ChunkFinder.java`.
- **Fixed:** Sus Chunk Finder could drop a sculk mark while flying away from it.

## 2026-12-22 — Nametags, Tracers, Auto Totem #v3 #visuals #pvp
- **Nametags** (Visuals, off by default): name tags with health, distance, ping, gamemode, gear and enchantments, also for mobs and items. Code: `module/impl/visuals/Nametags.java`, `mixin/PlayerEntityRendererNameMixin.java`.
- **Tracers** (Visuals, off by default): lines to players, mobs and items through walls. Code: `module/impl/visuals/Tracers.java`; the line itself is `WorldDraw.tracer`, shared with Block ESP.
- **Auto Totem** (PvP, off by default): keeps a totem in the offhand, always or at low health, and puts the old item back. Code: `module/impl/pvp/AutoTotem.java`.

## 2026-12-22 — Attack Aura: webs and water #v3 #pvp
- **Fixed:** caught in a cobweb, it stood there waiting for a crit that can't happen in a web. It now pours water, gets out and takes the water back (**Water Out**). Code: `module/impl/pvp/AuraWater.java`.
- **Webbing** and **Wall Trap** for the SMP and UHC modes. Code: `module/impl/pvp/AuraWebs.java`, `AuraPlace.java`.
- **Fight Style** (Balanced, Crits, Combo) replaces the Crits switch. Balanced is the default.
- Splash potions and bottles o' enchanting also come from the inventory, and items that made room go back. Code: `module/impl/pvp/AuraBag.java`.
- It aims at a part of the opponent that no block covers, and hits without a crit if none comes within half a second.

## 2026-12-22 — Auto Miner #v3 #utility
- **Auto Miner** (Utility, off by default): digs to chosen blocks, mines them, collects the drops and fights off mobs. Code: `module/impl/utility/AutoMiner.java`, `mine/`.
- **Fixed:** Attack Aura never stepped back while eating; the movement code only sent "forward". Code: `mixin/AutomationInputMixin.java`.

## 2026-12-22 — Attack Aura #v3 #pvp
- **Attack Aura** (PvP, off by default): fights the nearest visible player. Gamemodes: Sword, Axe, Mace, SMP, Diamond SMP, UHC. Friends list and Toggle Key. The last three also use golden apples, totems, shields, ender pearls and bows. Code: `module/impl/pvp/AttackAura.java`, `module/impl/pvp/AuraItems.java`, `mixin/AutomationInputMixin.java`.
- **Attack Aura care** (SMP and UHC modes): Smart Mend, Potions, food, earlier healing, putting armor on, Aggro and Drain. Code: `module/impl/pvp/AuraCare.java`, `module/impl/pvp/AuraDrain.java`.
- **Warnings:** Attack Aura and Auto Stun Slam say that anti-cheats may flag you each time they turn on.
- **Shieldbreaker, Auto Stun Slam:** also recognise a raised shield when the game hasn't been told yet which item is in use.

## 2026-12-22 — Block ESP, Shieldbreaker, Auto Stun Slam #v3 #utility #pvp
- **Auto Stun Slam** (PvP, off by default): axe to break a shield, then a mace hit, then back to the original item. Code: `module/impl/pvp/AutoStunSlam.java`.
- **Shieldbreaker** (PvP, off by default): hits blocking players with an axe from the hotbar, then switches back. Code: `module/impl/pvp/Shieldbreaker.java`.
- **Block ESP** (Utility, off by default): any blocks through terrain, with a color each, Shape, Fill Opacity, Tracers and Range. Code: `module/impl/utility/BlockEsp.java`, `ui/page/BlockListPage.java`, `setting/BlockListSetting.java`. Screenshot: `files/v3-block-esp.png`.
- **Fixed:** Player ESP's Outline style missed players in areas the game hadn't drawn yet, such as sealed caves. Code: `mixin/PlayerEspWorldMixin.java`.
- **Changed:** Geode Finder now shares its scanner (`scan/`), and past 40,000 blocks it keeps the nearest ones.

## 2026-12-21 — Auto Reconnect, Player ESP, Storage ESP, Sus Chunk Finder, one Freecam #v3 #utility
Same jar name (`files/void-visuals-v3.jar`), rebuilt. Devlog: [[Devlog/2026-12-21]].

- **Auto Reconnect** (Utility, off by default): rejoins after a kick, lost connection or failed connect. Settings: Delay, Max Attempts, Show Countdown; Cancel button on the disconnect screen. Code: `module/impl/utility/AutoReconnect.java`, `mixin/ConnectScreenMixin.java`. Screenshot: `files/v3-auto-reconnect.png`.
- **Player ESP** (Visuals, off by default): players through walls as Outline, Box or 2D, with Outline Color, Distance Colors, Shape, Fill Color, Fill Opacity, Fade Distance and Range. Code: `module/impl/visuals/PlayerEsp.java`, `mixin/PlayerEspMixin.java`. Screenshot: `files/v3-player-esp.png`.
- **Storage ESP** (Utility, off by default): shows containers through terrain, with a switch and color per type, Range, and Outline or Filled. Code: `module/impl/utility/StorageEsp.java`. Screenshot: `files/v3-storage-esp.png`.
- **Sus Chunk Finder** (Utility, off by default): marks chunks with signs of player bases: kelp, vines, amethyst, deepslate, sculk and player blocks, each with a switch and amount, plus a Sensitivity setting. No chat message. Code: `module/impl/utility/SusChunkFinder.java`. Screenshot: `files/v3-sus-chunk-finder.png`.
- **One Freecam:** the colliding Freecam and the Freecam mod bridge are gone, and Noclip Freecam is now **Freecam** (default key F4). Saved Noclip Freecam settings carry over, including its key.

## 2026-12-17 — v3 additions #v3
Same jar name (`files/void-visuals-v3.jar`), rebuilt with the changes below. Devlog: [[Devlog/2026-12-17]].

### Weapon cosmetics #cosmetics
- New **Weapons** slot in the wardrobe. The equipped weapon changes how any held sword looks, in first person, third person and the wardrobe preview. The item, reach and damage don't change. Weapons sync like other cosmetics; older clients ignore the new slot.
- Ten original voxel weapons, based on the user's reference pictures and clip:
  - Ember Greatsword
  - Dawn Axe
  - Nebula Pickaxe
  - Inferno Axe
  - Cinder Scythe
  - Frost Scythe
  - Sunsteel Axe
  - Abyss Sickle
  - Twinblade Axe (`058eb40`)
  - Harvest Scythe (`058eb40`)
- The blade or head takes the cosmetic's colors, so the wardrobe can recolor it. Handles, guards and gems keep their colors. Flame blades flicker, and gems and edges glow.
- With a weapon on and no sword in hand, the wardrobe preview puts a sword in your hand so you can see the weapon.
- Fixed: glowing cosmetics showed dark circles in the wardrobe preview (additive blending into the preview's transparent buffer). The menu now blends glows normally.
- Screenshots:
  - `files/v3-weapons-wardrobe.png`
  - `files/v3-weapons-firstperson.jpg`
  - `files/v3-weapons-designs.png`
  - `files/v3-weapons-wardrobe-2.png` (Twinblade Axe and Harvest Scythe)
- Commit: `f95af26`.

### Freecam: works with the Freecam mod #utility
- **Utility → Freecam** has a new **Engine** setting, "Freecam Mod" or "Void". With the Freecam mod installed and Engine on "Freecam Mod", F4 and the module toggle drive that mod. Its toggle key follows ours, and **Freecam Mod Settings → Open** opens its config.
- With "Void" (or without the mod), our own Freecam runs and the mod is kept off. Noclip Freecam (F6) always uses ours.
- The uploaded `freecam-fabric-1.3.5_mc1.21.10.jar` is **not bundled**: it is built for 1.21.10 and crashes on 1.21.11 (see [[Decisions]]).
- Commit: `6589615`.

### Armor HUD #hud
- HUD Widgets → **Armor HUD** (on by default):
  - Shows worn armor and the held item.
  - **Armor Position:** Hotbar, Left or Right.
  - **Armor Durability:** Percent, Uses or Bar.
- Durability turns yellow at 50%, red at 25%, and pulses under 10%. In Hotbar mode the row sits next to the hotbar, away from the off-hand slot and the attack indicator, and mirrors for left-handed players.
- Screenshot: `files/v3-armor-hud.png`.
- Commit: `b514ebe`.

## 2026-12-17 — v3 #v3
Version **v3** everywhere: jar `files/void-visuals-v3.jar`, mod metadata `3.0.0+v3` (Fabric's version format), and "v3" in the menu and mod description. Devlog: [[Devlog/2026-12-17]].

### Main panel: text only #ui
- Removed every icon and logo from the menu: sidebar, home tiles, module cards, search results, buttons, the Panels menu and the theme grid now use text labels (Back, Edit, Save, on, >). `ui/widget/Icons.java` is deleted.
- The sidebar sizes itself to its longest label, and the Panels menu fits its tallest panel, so nothing overlaps or clips.
- Checked at 1920×1080 with GUI scale 1, 2, 3, 4 and Auto, and at 1280×720.
- Commit: `b39c90a`.

### Freecam: Noclip mode #utility
- Two modules: **Freecam** (collides, F4, as before) and **Noclip Freecam** (passes through blocks like spectator, F6, off by default). Each has its own toggle, key and settings; turning one on turns the other off.
- The real body doesn't move; the camera returns to the player on exit. Chunk culling is turned off while noclipping so the camera can sit inside terrain.
- Checked: F6 flies through the floor, F4 stops at it, switching between them and turning off restore the camera.
- Commit: `572146a`.

### Resource packs removed #packs
- Deleted the `packs` package, the Packs page, the pack settings page and the pack provider mixin. PvP Preset moved into the PvP category. No missing textures or crashes after removal.
- Commit: `572146a`.

### Cosmetics positioning fixed at the source #cosmetics
- Root cause: cosmetics were drawn in the world pass from a guessed `Pose` (yaw, pitch, sneak), so they drifted from the real model while swimming, gliding, riding or sneaking.
- Now a `FeatureRenderer` on the player renderer (`cosmetic/CosmeticFeature.java`) draws each cosmetic in the space of the model part it belongs to: hats, halos and masks on the head; wings and back items on the upper back; capes on the shoulders; auras around the body. Characters use the same path.
- Cosmetic capes hide the vanilla cape; capes hide under an elytra; back items move for a chestplate or a vanilla cape. Capes are double-sided.
- Halo id `halo_crown` renamed to `halo_light_crown` (old saves are migrated).
- Cosmetics page: columns fit the width, so names no longer clip at 1280×720.
- Checked all 49 cosmetics one by one (back and front sheets, slim and wide skins) and three outfits across stand, walk, sprint, sneak, swim, minecart, chestplate and elytra, front and back. Screenshots: `files/v3-cosmetics-*.png`.
- Commit: `34c56a2`.

### Cosmetics sync #cosmetics #sync
- A self-hosted server (`void-visuals/server/server.py`, Python standard library, with a Dockerfile and README) maps UUID → equipped cosmetics, built-in character and emote. Live updates over Server-Sent Events.
- Client: **Cosmetics → Sync** (off by default) and **Server** URL. Nearby players' looks are fetched in batches and cached for two minutes; when the server is down nothing blocks and cached looks stay. Emotes are broadcast and played on the other player's model.
- Only the UUID and cosmetic choices are sent. Sign-in uses Mojang's session check when the server runs with `VV_AUTH=mojang`.
- Checked with two clients on an offline-mode server: each saw the other's cosmetics, character and emotes; killing and restarting the sync server caused no crash and it reconnected. Screenshots: `files/v3-sync-*.png`.
- Commit: `87faf09`.

### Geode Finder #utility
- New Utility module (off by default): outlines budding amethyst, amethyst blocks, clusters and buds through terrain; calcite and smooth basalt optional. Range 16–128, pink color, Outline or Filled.
- Sections with amethyst are copied on the main thread and scanned on one background thread, cached per chunk; block changes rescan only their chunk.
- Checked on a placed geode: 469 blocks outlined through stone, 629 with the shell; breaking blocks updated live; no FPS drop (11.6 off, 12.0 on in software rendering). Screenshots: `files/v3-geode-*.png`.
- Commit: `78fb04f`.

### README and files
- README updated for v3 (fair-play warning for Noclip Freecam and Geode Finder, cosmetics sync, Utility table, packs removed). Jar and screenshots added to `files/`.
- Commit: `755fbca`.

## 2026-12-16 — No Hurt Cam #pvp
- New **No Hurt Cam** module in PvP (`module/impl/pvp/NoHurtCam.java`): removes the screen tilt when you take damage.
  - **Strength:** how much tilt is left (0% = none, the default; 100% = vanilla).
  - **No Death Roll:** keeps the camera level while dying (off by default).
- Built into Void Visuals rather than bundling a separate mod. It scales the same value as vanilla's Damage Tilt accessibility option (`GameRendererMixin`, wraps the option read in `tiltViewWhenHurt`).
- Checked in game with `/damage`: vanilla tilts the horizon hard, and with the module on it stays level. Screenshot: `files/v2-no-hurt-cam.png`.
- Commit: `7f4714a`.

## 2026-12-16 — Hit Effects + Void Config #pvp
- New **Hit Effects** module in PvP (`module/impl/pvp/HitEffects.java`), a purple "Void" take on the user's second reference clip:
  - **Ripple:** a ring wave where the hit lands, facing you, easing outward.
  - **Hit Splash:** a bright flash, glowing blobs and falling sparks.
  - **Crit Stars:** spinning four-point stars on critical hits (or every hit, via Stars On). Crits use vanilla's rule, read before the attack, for visuals only.
  - **Afterglow:** a soft glow pooled under the target, with rising embers.
  - **Kill Beam:** a pillar of light, ground glow and rising particles on the final hit.
  - Color Mode: Void (purple gradient), Theme, Custom (two colors) or Rainbow; Size and Amount.
- **Void Config** (button in Hit Effects): turns on all of the above, a purple Hit Color tint, the Violet Storm sky (clouds off) and purple petals in one click.
- Fair play: drawn locally from your own attacks; attacks, reach and hitboxes are untouched and nothing is sent.
- Checked in game (first person, slowed tick rate): ripple, splash and afterglow on a normal hit; stars only on a jump crit; kill beam after a kill. Screenshot: `files/v2-hit-effects.png`.
- Commit: `61fbfa4`.

## 2026-12-16 — Scene looks from the "This or That" clip #visuals #cosmetics
- Original look-alikes of the effects in the user's reference clip (no assets or branding copied):
  - Custom Sky: new **Storm** mode, glowing smoke tendrils from a domain-warped noise field (`shaders/post/sky.fsh`). New presets: Teal Storm, Gold Storm, Violet Storm, Grey Smoke, Dusk, Snowfall, Pink Mist.
  - Atmosphere: fog **Preset** row: Pink Mist, Teal Haze, Snow Haze, Default (applies to the profile being edited).
  - Ambient Particles: **Petals** (pink) and **Leaves** (teal, faint glow) modes, flat flakes that tumble as they fall.
  - Cosmetics: **Light Crown** halo (ring with light spikes and bloom), **Fairy** wings (sheer, veined), **Spirit Trail** aura (two glowing ribbons spiraling around the body).
- Snow was already in Weather Changer; Day/Night is Time Changer.
- Dev: `-PdevEquip=ids` wears cosmetics; `-PdevModules="Module.Preset=Option"` runs an action preset.
- Checked in game: all storm presets, Grey Smoke, Dusk with petals, Pink Mist sky and fog, leaves, crown, wings from the back, trail. Screenshots: `files/v2-scene-looks.png`, `files/v2-teal-storm.png`.
- Commit: `32e5845`.

## 2026-12-16 — Panels: inline settings #ui
- Right click a module in the Panels menu to expand its settings inside the panel: checkboxes, sliders (drag), modes (left click next, right click back), keybinds (click, press a key; Esc or Backspace unbinds) and color swatches. Settings that only show when another is on hide and show live.
- Colors, text fields and actions, plus the "All settings" row, open the module's page in the full menu.
- Checked in game: expanded Clear View, toggled Clear Lava (Lava Distance hid), dragged Water Distance to 208. Screenshot: `files/v2-panels-inline-settings.png`.
- Commit: `a331acf`.

## 2026-12-16 — Panels menu style #ui
- New **Menu Style** option (Settings): Classic or **Panels** (`ui/PanelScreen.java`), modeled on the user's reference clip.
  - Modules tab: Visuals, PvP, Utility and Client panels side by side; check mark on enabled modules; hover shows the description above; left click toggles, right click opens the module's settings in the full menu; drag a header to move a panel (until restart); scroll long panels.
  - Themes tab: 17 two-color gradient themes (White-Silver to Vaporwave); a click sets the accent and its gradient end (`UiSettings.accentEnd`, `Theme.accentEnd()`).
  - Full Menu tab opens the classic menu. Auto-scales so all panels fit at any GUI scale.
- HUD Widgets hides its watermark and island while the panel menu is open, so the tab bar is clear.
- Checked in game: panels, hover text, toggling, right click to settings, theme pick. Screenshots: `files/v2-panels-menu.png`, `files/v2-panels-themes.png`.
- Commit: `56d5bdc`.

## 2026-12-16 — HUD Widgets #hud
- New **HUD Widgets** module in Utility (`module/impl/utility/HudWidgets.java`), styled after a reference clip the user sent:
  - Watermark bar at the top: Void Visuals, username, FPS, ping, time; separator Dot/Slash/Dash/Arrow/None; each part can be hidden.
  - Dynamic Island above it: clock, name and ping bars; pops up with "<Module> enabled/disabled" (green/red dot) for 1.6 s after a toggle (`Module.addToggleListener`).
  - Keybinds list (menu key plus every bound module key; the key pill is lit while the module is on).
  - Potions list with the effect icon, level, and time left in the effect color.
  - Target HUD: head (skin face for players), name, health bar and absorption for the entity you last hit, shown for 4 s.
  - Settings: each widget on/off, Use Theme (accent color), Scale, Background.
- Checked in game: all five widgets, the island popping on Freecam toggles, and the target card on a hit villager. Screenshots: `files/v2-hud-widgets.png`, `files/v2-hud-island.png`.
- Commit: `a26bfcf`.

## 2026-12-16 — Built-in packs and Keep Armor removed #packs #characters
- Removed the built-in texture packs (Neon Pop, Monochrome, Pastel, Void, Ice, Inferno, Weapon Colors, SpearMace) on request. The Packs page now holds imported zips (tinter, order, live reload) and the PvP Preset row.
- Removed the character **Keep Armor** setting and `ArmorFeatureRendererMixin`: your vanilla armor always draws over a character.
- Checked: build and tests pass; the Packs page in game shows only PvP Preset and the imported test zip.
- Jar: `files/void-visuals-2.0.0.jar`. Commit: `d2f92dd`.

## 2026-12-16 — Packs leave armor vanilla #packs
- Theme packs (Pastel, Void, Ice, Inferno, Neon Pop, PvP) and the tint on imported zips no longer recolor worn armor, armor trims or armor item icons (`packs/Recipes.isArmor`). Weapon Colors and SpearMace never touched armor.
- Built; not checked in game. Jar: `files/void-visuals-2.0.0.jar`.
- Commit: `719a9f5`.

## 2026-12-14 — Showcase video tooling #dev
- Dev only: `-PdevTimeScale=<0.05..1>` slows the UI clock (`ui/anim/UiClock.nanoTime()`). The preview, scroll, sliders, cosmetic and emote timing now read it instead of `System.nanoTime()`. With `/tick rate` slowed by the same factor, footage recorded with software rendering can be sped back up into smooth video. Always 1 in normal play.
- Recorded a 1-minute showcase of cosmetics and texture packs, using an original mascot skin ("Voidy", worn through Nameswitch's cache). The recording scripts are not part of the mod.
- Video: `files/void-visuals-showcase.mp4` (63 s, 1280×720, 30 fps). Rebuilt jar: `files/void-visuals-2.0.0.jar`.
- Commit: `1de09ef`.

## 2026-12-14 — Spotify module #spotify
- New **Spotify** module in Utility (`module/impl/utility/Spotify.java`, `spotify/SpotifyClient.java`).
- Linking: Authorization Code with PKCE (Client ID only, no secret), browser login, and a one-shot callback server on `127.0.0.1:43821`. The refresh token is in `config/voidvisuals/spotify.json`; access tokens stay in memory and refresh automatically. A revoked token unlinks.
- HUD card: cover, title, artist, a pulsing green dot while playing, and a progress bar advanced locally between polls. Settings: corner, scale, offsets, cover, progress, hide when paused, opacity. Fades in.
- Polling: on one background thread, every 3 s while playing (sooner when a song ends), 6 s paused, 8 s idle. Respects `Retry-After` on 429, with exponential backoff (5 s to 5 min) when offline. It only runs while the module is on.
- Covers: Spotify serves JPEG, so they're decoded with ImageIO, scaled to 128 px or less, uploaded as a texture and cached as PNG in `config/voidvisuals/cache/spotify/`.
- Controls: Play/Pause, Next and Previous keys (unbound; need Premium, with clear messages for 403 and no active device).
- Dev: `-PdevSpotifyMock=1` shows a demo track without network.
- Checked: the HUD card in game with the demo track, with the progress advancing; JSON parsing of a song, an ad and a podcast episode in a small test. **Not checked:** real linking and live data, because `accounts.spotify.com` and `api.spotify.com` are blocked in the dev container.
- Screenshot: `files/v2-spotify-hud.png`.
- Commit: `9f7d7ae`.

## 2026-12-14 — Staff Alert: more staff signals #phase8
- **Chat Rank Signal** (new, on): reads received chat lines like `[Admin] Steve: hi`. The text before the first online player's name is their prefix; if it has a keyword, they count as staff until you switch server. Lines where the name comes after a `:` are ignored, so a name mentioned in someone else's message doesn't count.
- **Hidden From Tab Signal** (new, on): a player entity you can see with no tab-list entry (a common vanish sign). Version-2 UUIDs (Citizens NPCs) are skipped.
- The keyword check now also reads the team name and the name tag text, and falls back to the entity's own team when there's no tab entry.
- Permissions (LuckPerms `/ban`, `/vanish`) can't be detected: servers don't send other players' permissions. Fully vanished players aren't sent at all; invisible ones still never get the outline.
- Checked in game on my own player with `-PdevStaffSelf=1` (which now runs the real staff check) and the gamemode signal off: no signal gave no outline, an `[Admin]` team prefix gave an outline, and a `[Mod]` chat line gave an outline. Hidden From Tab could only be checked by logic (singleplayer always lists you).
- Screenshots: `files/v2-staff-signal-team.png`, `files/v2-staff-signal-chat.png`.
- Commit: `28743de`.

## 2026-12-14 — Staff Alert: red outline on staff #phase8
- New **Outline Staff** setting in Staff Alert (on by default), with Outline Color (default red) and Outline Width (default 0.05). Every loaded player the signals flag gets a red outline, refreshed with the 5-tick scan.
- It reuses the Chams inverted-hull outline (`render/ChamsRenderer.staffOutline`), so it is depth-tested: walls hide it, as checked with a stone wall in front of the player. It works whether or not Chams is on.
- Files: `module/impl/utility/StaffAlert.java`, `module/impl/visuals/Chams.java` (`KIND_STAFF`), `mixin/LivingEntityRendererMixin.java`, `render/ChamsRenderer.java`.
- Dev: `-PdevStaffSelf=1` outlines your own player so the look can be checked without other players.
- This was also the first in-game check of the Chams outline path, which works.
- Screenshots: `files/v2-staff-outline.png`, `files/v2-staff-outline-wall.png`.
- Commit: `f342277`.

## 2026-12-14 — Phase 8C: Lightweight pass #phase8
- Profiling: `perf/Perf.java` with **Settings → Debug Overlay**. The overlay shows FPS, frame time, the mod's total time and the top labels: each module's tick and event listeners, plus the Post FX, Custom Sky and Menu UI hooks. The probes cost nothing while the overlay is off.
- Zero cost when off: `event/EventBus.java` finds each listener's owning module once and skips listeners of disabled modules.
- New Performance settings in `config/UiSettings.java`:
  - Potato Mode;
  - Post Effects Quality (Low / Medium / High; Low is quarter resolution with one blur pass; `render/post/PostFx.java`);
  - Particle Density (`AmbientParticles`, `GlowParticles`).
- Disk cache for generated pack textures (`packs/DiskCache.java`, `config/voidvisuals/cache/packs/`, 14-day prune), used by `packs/RecolorPack.java`. Pack work at startup went from 380 ms to about 90 ms on a warm cache.
- UI: cached text widths and ellipsized labels, with a binary-search ellipsis (`render/gui/TextDraw.java`). `ui/VVScreen.java` has a Menu UI probe.
- Jar: Inter fonts subset (1.67 MB → 0.63 MB); jar 1,464,243 B → 1,029,182 B.
- Dev: `-PdevBench=1` logs startup, pack work, FPS and heap; `-PdevMenu=SETTINGS:<label>` scrolls Settings to a row.
- Numbers and method in [[Performance]].
- Screenshots: `files/v2-debug-overlay.png`, `files/v2-performance-settings.png`.
- Commit: `2a489ce`.

## 2026-12-14 — Phase 8B: Staff Alert #phase8
- New `Staff Alert` module in Utility (`module/impl/utility/StaffAlert.java`).
- Signals, each with its own toggle:
  - Creative or Spectator gamemode from the tab list (`PlayerListEntry.getGameMode()`).
  - Keywords in the tab name or team prefix/suffix, editable. Default `owner, admin, mod, helper, staff, op, dev, [A], [M]`. Matching works at word level: "mod" matches "Moderator", "op" doesn't match "Toppy", and bracketed keywords match anywhere.
  - Your staff list, with tools to import from the clipboard, add nearby Creative/Spectator players, or clear it.
- Trigger: entering the radius (8–128, default 32, with 4 blocks of hysteresis so it fires once per approach), or optionally on sight. Per-player cooldown, default 30 s. Scans every 5 ticks. Ignores you.
- Alert:
  - A screen-edge flash in the alert color with adjustable intensity: quick fade in, hold, fade out.
  - A pill banner with a warning sign, skin head, name and live distance, at the top, center or bottom.
  - Optional vanilla sound (Bell, Note Bell, Note Pling, Chime, Experience, Anvil) with volume, and an optional local chat line.
  - Duration from 0.5 to 5 s.
- Per-server profiles: keywords and staff list per server address in `config/voidvisuals/staff_alert.json`. New servers start from the default profile.
- Dev: `-PdevStaffTest=1` shows a test alert. There's also a Test button in the settings.
- Checked in game with the test alert (flash, banner, head, chat line). Real detection needs other players, so it was only checked by logic, including a small keyword-matching test.
- Screenshot: `files/v2-staff-alert.png`.
- Commit: `0bfbca1`.

## 2026-12-14 — Phase 8A: Freecam #phase8
- New Utility sidebar section and `Freecam` module (`module/impl/utility/Freecam.java`).
  - The camera is a client-only `MarkerEntity`, never added to the world, set with `MinecraftClient.setCameraEntity`. Chunk culling (vanilla, and Sodium's) follows the camera with no extra hook.
  - F4 toggles it (rebindable; handled in `input/KeyHandler.java`, so it also works with the card off). It never stays on across restarts.
  - Settings: horizontal and vertical speed, scroll to change speed while flying, sprint to double it, smooth acceleration, show your own body, hide hand, hide HUD, an ON/OFF toast, a return key, and three tripods (save with Shift + key or from the settings row; loading freezes the camera until you move).
  - Collision: always on in multiplayer, optional in singleplayer. The camera moves in 0.15-block steps against block collisions, so it can't tunnel.
  - Turns off on death, dimension change or disconnect.
- Input blocking:
  - `mixin/FreecamInputMixin.java`: no movement input.
  - `mixin/FreecamClientMixin.java`: no attack, use, break or pick; hotbar, drop, swap-hands, perspective and toolbar keys are drained.
  - `mixin/FreecamMouseMixin.java`: mouse look goes to the camera; scroll changes speed.
  - `mixin/FreecamRenderMixin.java` (hand) and `mixin/FreecamEntityRenderMixin.java` (own body) are in the optional render config.
- Checked in game with simulated keys:
  - Flew back, up and sideways while the player stayed by a glass wall.
  - F4 restored the exact view with the "Freecam OFF" toast.
  - With collision on, the camera stopped at the glass.
- Screenshot: `files/v2-freecam.png`.
- Commit: `9b6b019`.

## 2026-12-14 — Phase 7: Final pass, v2.0.0 #phase7
- Performance audit:
  - Particles, shockwaves and ambient particles already used fixed pools, and events skip disabled modules.
  - The v2 render paths (cosmetics, characters, chams, sky) were scanned for per-frame allocations. The first-person character arm allocated a matrix and a sink every frame; it now reuses them (`character/CharacterRenderer.java`).
  - Packs only do work at resource reload, plus a folder check every 2 s.
- Sodium/Iris:
  - The render-pipeline hooks moved to `voidvisuals.render.mixins.json`, where they are optional: fog, game renderer, sky, weather, world renderer, particles, overlays and held items. If another mod rewrites one of those methods, that effect is skipped instead of crashing, and `compat/RenderMixinPlugin.java` logs which one.
  - The existing Iris shader-pack checks (Custom Sky and post effects step aside) are kept.
  - `fabric.mod.json` suggests Sodium and Iris.
  - Checked that every hook still applies without them (sky screenshot, no warnings in the log).
- README: v2 features, a keybind table, every config file and drop-in folder (`capes/`, `characters/`, `packs/`), build steps. Synced to [[Void Visuals - README]].
- Version is now 2.0.0. Jar: `void-visuals/build/libs/void-visuals-2.0.0.jar`, copied to `files/void-visuals-2.0.0.jar`.
- Commit: `467aed4`.

## 2026-12-14 — Phase 6: v1 modules #phase6
- Every v1 module is still registered, saved in `modules.json` and reachable:
  - Visuals list: Custom Sky (Gradient, Aurora, Galaxy and Void, all colors customizable), Atmosphere, Ambient Particles, Time and Weather Changer, Glass Hands, Item View, Chams, Shockwave, Vibrant and Pale.
  - PvP list: Low Fire, Low Shield, Clear View, Hit Color, Totem Pop Visuals, Cart and Crystal Visuals, Custom Crosshair, and Damage Tint with the low-HP vignette.
  - Configs page: save, share codes and per-config keybinds.
- Chams are still depth-tested only (no through-walls mode).
- Dev hooks for checks:
  - `-PdevCmd=cmd;cmd` runs commands in the test world.
  - `-PdevModules=Name,Name.Setting=value` turns modules on.
- Checked in game:
  - Galaxy sky at night with Atmosphere and Ambient Particles.
  - Pale, the Custom Crosshair, and the low-HP vignette (max health set to 2.5 hearts).
  - Low Fire, compared against a run with it off: on, the flame overlay is mostly gone; off, the full flame shows.
  - The PvP list now has 9 modules, with the old Diamond SMP preset moved to the Packs page.
- Screenshots: `files/v2-phase6-galaxy-sky.png`, `files/v2-phase6-lowhp-lowfire.png`.
- Commit: `bec689e`.

## 2026-12-14 — Phase 5: Packs #phase5
- New `packs` package. Built-in packs are generated at load time from the game's own textures: no art from other creators is shipped.
  - Themes: Neon Pop, Monochrome, Pastel, Void, Ice and Inferno (`packs/BuiltinPacks.java`). They recolor weapons, armor, particles, glint, the end crystal, the shield and the hotbar; recoloring blocks is optional.
  - PvP tweaks on by default, done with textures: swords at 80%, a smaller totem, smaller hit particles and a glass hotbar (`packs/Recipes.java`).
  - Weapon Colors: per-weapon color for the sword, axe, mace, spear, totem, shield and crystal; wooden handles keep their color.
  - SpearMace: outlined spear, mace, sword and axe silhouettes, and brighter wind-charge, gust and sweep particles.
- Image pipeline: `packs/Img.java` (shrink per frame, outline, glass), `packs/Grade.java` (gradient map, saturation up to 5×, hue, pale) and `packs/Png.java` (encoder).
- `packs/RecolorPack.java` serves recolored textures as a normal resource pack and caches them.
- `packs/LowerStack.java` makes built-in packs recolor whatever the packs below them provide, so effects chain: for example, SpearMace outlines on top of Weapon Colors, or a theme on top of an imported zip.
- Importer (`packs/Packs.java`):
  - Zips go in `config/voidvisuals/packs/`. Each pack shows its `pack.png` thumbnail and description.
  - Packs can be enabled, disabled and reordered, and they stack with the top one winning. The folder is polled every 2 s, so dropped zips appear and reload without a restart.
  - Packs are registered with the game's pack manager (`mixin/MinecraftClientMixin.java`), so the vanilla pack screen sees them too. Order and per-pack settings are saved in `config/voidvisuals/packs.json`.
- Tinter on any pack: Vibrant (2×, 3.5× or 5×), Pale and Very Pale presets, plus Saturation, Hue Shift and White Lift sliders (`ui/page/PackSettingsPage.java`). Changes regenerate the pack shortly after you stop dragging.
- Packs page (`ui/page/PacksPage.java`): a list with thumbnails, toggles, up/down arrows and settings.
- The v1 "Diamond SMP Pack" module became the **PvP Preset** row at the top of the Packs page (`module/impl/pvp/PvpPreset.java`). It is no longer in the PvP module list.
- Dev: `-PdevGive=item,item` gives items for texture screenshots, and `-PdevMenu=PACKS:<pack>` opens a pack's settings page.
- Checked in game with generated test zips:
  - Neon Pop recolors.
  - Weapon Colors and SpearMace stack.
  - A hue tint on a zip works.
  - A zip added while the game runs appears with its thumbnail.
- Screenshots: `files/v2-packs.png`, `files/v2-packs-weapons-hotbar.png`, `files/v2-packs-weapon-settings.png`.
- Commit: `d2b9cec`.

## 2026-12-14 — Phase 4: Nameswitch #phase4
- New `nameswitch` package: `SkinFetcher` looks names up with the Mojang API (`api.mojang.com` → `sessionserver.mojang.com` textures → PNGs) on Java's async HTTP client; `Nameswitch` caches profiles and PNGs in `config/voidvisuals/nameswitch/cache/`, keeps history (24) and favorites in `config/voidvisuals/nameswitch.json`, and restores the last choice on start.
- Errors: invalid name, not found, rate limit (exponential backoff from 30 s to 10 min, uses the saved skin meanwhile), offline (uses the saved skin). Cached skins are reused for 6 hours without a lookup.
- Your player, first-person hand and tab-list head wear the skin (`mixin/AbstractClientPlayerEntityMixin.java`, `mixin/PlayerListEntryMixin.java`); slim/classic and cape follow the profile; legacy 64×32 skins are upgraded like vanilla does.
- Optional local nametag (third person) and tab-list name, labelled "Only you can see this" (`mixin/PlayerEntityRendererNameMixin.java`, `mixin/PlayerListHudMixin.java`).
- Nameswitch page: username field, Apply, Reset to my skin, status line, history with head icons, favorites (heart), right-click to remove (`ui/page/NameswitchPage.java`).
- Checked in game with planted cache entries (generated test skins): skin on the player in the world and the preview, head icons, favorites, the local nametag, and the offline error path (the dev container can't reach Mojang). Screenshots: `files/v2-nameswitch.png`, `files/v2-nameswitch-nametag.png`.
- Commit: `2a474d9`.

## 2026-12-13 — Phase 3: Characters #phase3
- New `character` package: `Rig` captures the six vanilla part angles after vanilla and emotes pose the model; `CharacterRenderer` hides your own vanilla body (`mixin/PlayerEntityModelMixin.java`) and draws the character in the world pass, the menu preview and as the first-person arm (`mixin/PlayerEntityRendererMixin.java`).
- Six original built-in characters (`character/content/BuiltinCharacters.java`): Iron Tyrant, Sea Sponge Buddy, Void Knight, Neon Ninja, Robo Unit, Shadow Wraith. All use the cosmetic materials and colorways.
- Importer (`character/ModelImporter.java`): `.bbmodel` (embedded or sibling PNG, inline or listed groups) and `.geo.json` + PNG (1.12+ and legacy format, box and per-face UV). The texture is baked into colored quads, so imported models also work in the menu and first person.
- Bone mapping guessed from bone names, with an editor on the character's settings page.
- Per-character settings: colorway, material and colors (built-in) or tint and tint strength (imported), glow, scale, keep vanilla armor (`mixin/ArmorFeatureRendererMixin.java`), first-person arm (character, vanilla or hidden). Saved to `config/voidvisuals/characters.json`.
- Characters page with thumbnails, Reload and Open folder (`ui/page/CharactersPage.java`, `ui/page/CharacterSettingsPage.java`); new sidebar entry.
- Menu 3D: closed shapes now cull faces turned away, and long triangles are split so back-to-front sorting holds (`cosmetic/Brush.java`, `cosmetic/GuiMesh.java`).
- Checked in game with screenshots: built-in and both imported formats in the world, the menu and settings page, the first-person arm, and the Sit emote driving a character's limbs. Screenshots: `files/v2-characters-menu.png`, `files/v2-character-void-knight.png`, `files/v2-characters-imported.png`.
- Commit: `5c08d5e`.

## 2026-12-13 — Phase 2 (part 1): Cosmetics system #phase2
- New `cosmetic` package: `Brush` (transform stack + primitives), `Paint` (9 materials: Solid, Metallic, Glass, Glow, Gradient, Rainbow, Galaxy, Holo, Outline), `Style`, `Colorways` (9 presets), `Wardrobe` (equipped, styles, outfits → `config/voidvisuals/cosmetics.json`).
- Content (all original, procedural): 8 hats, 10 capes (incl. custom PNG from `config/voidvisuals/capes/`), 6 wings, 4 back items, 6 auras, 4 halos, 4 pets (smooth follow), 4 masks.
- Emotes (wave, dab, sit, spin, clap) on a radial wheel (hold B), applied to your own model only (`mixin/PlayerEntityModelMixin.java`).
- Cosmetics page with slot tabs, outfits, tiles, and a style editor; a 3D player preview (drag to spin, scroll to zoom) via `DrawContext.addEntity` + projected `GuiMesh`.
- v1 Cosmetics module now drives the wardrobe (halo, wings, China hat live on as wardrobe items).

## 2026-12-13 — Phase 1 (part 2): UI #phase1
- Saved color swatches in the color picker (`ui/widget/ColorPicker.java`, stored in `settings.json`).
- Sidebar rows shrink to fit short panels (`ui/Sidebar.java`).
- Checked in game with a screenshot: sidebar, top glow, cards with icons and gears, tooltips all render.
- Dev switch `-PdevMenu=SECTION` (+ `-PquickPlay=World`) opens the menu for screenshots.

## 2026-12-13 — Phase 1 (part 1): UI #phase1
- Sidebar with sliding active pill (`ui/Sidebar.java`, `ui/Section.java`); pages offset beside it (`ui/page/Page.java`).
- Panel at 92% opacity with a 1 px `#FFFFFF10` border and an animated accent glow on the top edge (`ui/VVScreen.java`, `ui/Theme.java`).
- Module cards: 2–3 column responsive grid, icons, gear button, tooltips (`ui/widget/ModuleCard.java`, `ui/page/ModuleListPage.java`, `ui/widget/Icons.java`).
- Global search on Ctrl+F that jumps to the setting and highlights it (`ui/page/SearchPage.java`, `ui/page/SettingsList.java`).
- The menu remembers its last section, and a "Config saved" toast appears after autosave (`config/UiSettings.java`, `config/ConfigManager.java`).
- Placeholder pages for Cosmetics, Packs and Nameswitch (`ui/page/PlaceholderPage.java`).
- Build green before the dev menu switch was added; not yet checked in game.

## 2026-12-13 — Setup
- Unpacked the v1 source into `void-visuals/` so it can be built and versioned in the vault repo.
- Created vault notes: [[Overview]], [[Roadmap]], [[Decisions]], [[Known Issues]], [[Devlog/2026-12-13]].
