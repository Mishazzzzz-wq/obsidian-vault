---
tags: [voidvisuals, decisions]
---
# Decisions

#voidvisuals · [[Overview]]

- **Source location:** the Gradle project lives in the vault repo at `Projects/Void Visuals/void-visuals/`, so every phase is committed and pushed and nothing is lost when a session ends.
- **Vault folder:** the notes live in `Projects/Void Visuals/` next to the v1 notes, rather than in a new top-level `Void Visuals/` folder.
- **Cosmetics are procedural world geometry, not model parts.** They are drawn in the world pass (`WorldRenderEvents.END_MAIN` → `WorldDraw`) from a per-frame `Pose` (head/body yaw, pitch, sneak, speed). This keeps them independent of entity-model internals and lets the same code draw into the menu preview through a projected `GuiMesh`.
- **Menu player preview** uses `DrawContext.addEntity(state, scale, translation, rotation, …)` (public in 1.21.11) so the body can spin 360°; `InventoryScreen.drawEntity` only turns about ±30°.
- **Custom capes** are sampled into a 12×18 color grid on load (no GPU texture), cropping 64×32 vanilla cape layouts to their front panel.
- **Emotes** use a TAIL inject on `PlayerEntityModel.setAngles(PlayerEntityRenderState)`, matched to `state.id == client.player.getId()`, so only your own model is posed.
- **Characters draw from captured part angles, not by replacing the model.** `CharacterRenderer` poses the player model itself each frame (`updateRenderState` + `setAngles`), copies the six part angles into a `Rig`, and draws the character with the cosmetics `Brush`. The vanilla body is hidden by setting its parts invisible for your own entity id only. One drawing path serves the world, the menu preview and the first-person arm (through `OrderedRenderCommandQueue.submitCustom`).
- **Doom is sculpted in code, not loaded from a model file.** The reference picture was only looked at; the shapes are curves and formulas in `DoomSculpt`, built once when first drawn. That keeps colors, materials and cloth movement adjustable, and nobody else's model is bundled in the public repository.
- **Worn armor stays hidden on characters.** The armor uses the same player model class whose parts are hidden, and boxy armor over a sculpted body looks wrong. (An older changelog entry says armor always shows; since 1.21.11 it doesn't.)
- **Imported textures are baked to colored quads** (one per run of same-colored texels, max 24k quads per model) instead of uploading a texture. Pixel-art models look the same, and no GPU texture lifecycle is needed.
- **Menu 3D has no depth buffer**, so the `GuiMesh` culls back faces of closed shapes (boxes, imported cubes) and splits long triangles before sorting back to front.
- **Nameswitch overrides the skin at the getters** (`AbstractClientPlayerEntity.getSkin`, `PlayerListEntry.getSkinTextures`) for your own UUID only, with textures registered from the disk cache. Nothing is sent to the server, and the game profile is untouched.
- **PvP Overlay's parts are still modules.** A module can have parts: they save, tick and draw as before, but `isEnabled()` also needs the parent to be on, and the menu lists only the parent. That kept every mixin and saved setting unchanged. `isSwitchedOn()` is the part's own switch.
- **Names chosen for other players only change what is drawn.** Staff Alert, Attack Aura and the rest keep reading the real profile, and chat stays untouched, so `/msg` and reports go to the right player. The look for everyone skips players made up by server plugins (UUID version 2), such as shop keepers.
- **Packs are generated, not shipped.** Built-in packs reprocess the textures already loaded from the game (or the enabled packs below them) at resource-reload time, so no third-party art is bundled and the result follows whatever version of the game is installed.
- **Pack PvP tweaks are texture-only** (shrunken sword/totem sprites, smaller hit particles, glass hotbar). Nothing changes reach, hitboxes or what is visible through walls.
- **Our packs are normal resource-pack profiles** (ids start with `voidvisuals/`), added to the client's pack manager. The game's own options keep which packs are enabled; `packs.json` keeps their order and settings. This means the vanilla pack screen and our page agree.
- **Render hooks are optional, everything else is required.** Hooks into classes that Sodium and Iris also change live in a second mixin config with `defaultRequire: 0`, so a clash turns off one effect instead of crashing the game. Hooks on our own features (menu, packs, skins, characters) stay required, so a broken mapping fails loudly in development.
- **v2 ships as 2.0.0** next to the v1 jar in `files/`, so the old download link keeps working.
- **Freecam is a camera entity, not a moved player.** The real player stays put and gets no input, so nothing about it changes for the server. Collision is forced on in multiplayer so freecam can't be used to look through walls, which keeps the fair-play rule. (Superseded on 2026-12-21: the colliding Freecam was removed; Freecam now passes through blocks. See below.)
- **Freecam is our own code.** No code was taken from the Freecam mod on Modrinth, so no `LICENSE-THIRDPARTY` entry is needed.
- **Staff Alert only reads what the client already has** (tab list, teams, loaded players). It shows nothing in the world, so it doesn't break the no-through-walls rule.
- **Lightweight pass defaults:** Post Effects Quality defaults to High, so nothing looks different out of the box; Low and Potato Mode are opt-in. Measurements were taken with software rendering in the container, so [[Performance]] compares runs only with each other.
- **Off means off:** the event bus resolves each listener's owning module once (the subscribing class, found at subscribe time) and skips it while the module is disabled, instead of every listener checking for itself.
- **Pack disk cache** keys on a hash of the recipe and the source image bytes, so changing a pack below or a setting makes a new entry instead of serving a stale image.
- **Font subset:** Latin, Greek, Cyrillic, IPA, punctuation and symbols, without shaping tables (Minecraft's TTF loader doesn't shape). Anything else falls back to the Minecraft font.
- **Showcase footage is recorded in slow motion.** The container renders in software at about 10–12 fps, so a dev-only time scale slows the UI clock and `/tick rate` slows the world by the same factor; the recording is sped back up afterwards. The video wears an original mascot skin rather than a copyrighted character.
- **No built-in texture packs** (user request, superseding "Packs are generated, not shipped"): Void Visuals only manages packs you import. Armor is never recolored or hidden.
- **HUD Widgets take only the look from the reference clip** (a cheat client). None of its combat or movement features were copied; the target card only shows health the client already receives.
- **Panels is a second menu, not a replacement:** module settings, cosmetics and the other pages stay in the classic menu, which Panels opens on right click or from the Client panel. One menu key; Settings > Menu Style picks which opens.
- **Reference clips become original effects.** For the "This or That" clip, the swirl skies, mist, petals, crown, wings and trail were rebuilt as procedural shaders and geometry in existing modules (Custom Sky, Atmosphere, Ambient Particles, Cosmetics), not copied assets, and nothing carries the other client's name.
- **Storm sky is not tied to the day cycle** (like Galaxy and Void), so the swirl looks the same at any time; Gradient and Aurora still dim at night.
- **Hit Effects is a separate module from Hit Color.** Hit Color keeps the hurt tint and small sparks; Hit Effects adds the bigger ripple, splash, stars, afterglow and kill beam. Void Config sets both, plus the sky and petals.
- **Crit Stars read vanilla's crit rule on the client** at the start of your attack (cooldown, falling, not on ground, no water, ladder, blindness, vehicle or sprint). It only picks which visual to show.
- **No Hurt Cam is a module, not a bundled mod.** It scales vanilla's own Damage Tilt value, so it is as fair as the accessibility slider and needs no other download.

## v3 (2026-12-17) #v3
- **Fair-play exception, on the user's request.** The original limits were: no through-wall rendering, no X-ray, no reach or hitbox changes, no automation, and no packets a vanilla client wouldn't send. The v3 spec asked for **Noclip Freecam** and a **Geode Finder** visible through terrain, which cross the first two. Both were built as asked, are **off by default**, and say so in their descriptions and the README. They may get players banned on servers that forbid X-ray or seeing through walls. Everything else keeps the original limits, and the normal Freecam still collides in multiplayer (until 2026-12-21, see below).
- **Packs removed entirely**, not hidden: the code, page, settings, mixin and menu entries are gone, so nothing can reference a missing pack. PvP Preset (which doesn't need packs) stays, in the PvP category.
- **Cosmetics are a feature renderer on the player model**, replacing the world-pass `Pose` approach from v2. Each cosmetic is drawn in its model part's space (`root` then part transform), so vanilla's own posing (swim, glide, ride, sneak, arm and leg swings) moves it. The v2 decision "cosmetics are procedural world geometry, not model parts" is superseded. Pets and the first-person aura stay in the world pass (they aren't attached to a part).
- **Cosmetics sync is a separate, self-hosted server**, not the Minecraft server: it works on any server, including vanilla ones, without plugins or extra packets. One Python file with no dependencies so anyone can run it; a Dockerfile for hosting.
- **Sync privacy:** the client sends only its UUID and cosmetic choices (item ids, styles, built-in character id, emote name). Imported characters and custom cape images are not uploaded. The server keeps no request logs. Looking up nearby players reveals their UUIDs and the client's IP to the sync server operator; this is noted in the server README.
- **Sync sign-in:** with `VV_AUTH=mojang`, the client proves it owns the UUID through Mojang's join-server check (the same one used when joining an online-mode server); the server never sees the access token. `VV_AUTH=none` is for testing and offline servers.
- **Sync on free hosting:** stored looks may vanish at any restart, so the mod sends its look again on every reconnect instead of the server needing a paid disk.
- **Sync failure mode:** reads and writes are on background threads, with backoff up to 5 minutes and cached looks kept on screen, so a dead server never blocks the game.
- **Geode Finder threading:** the main thread only checks each section's palette and copies sections that contain amethyst; one worker thread scans and builds the mesh, with a generation counter to drop stale work. This keeps the per-frame cost to drawing one cached mesh.
- **Weapons replace the held sword's model, not the item.** The held-item renderers call `ItemRenderState.render`; the mixins wrap that call and draw the weapon instead, after applying the sword's own display transform. So the hand, swing, arm pose and other mods' hand tweaks stay vanilla's. Only swords (`ItemTags.SWORDS`) are swapped, in either hand. Reach, damage and packets are untouched.
- **Weapons are voxel models from shape functions** (`VoxelArt`), like a high-resolution item sprite extruded per cell with its own thickness. They are original designs drawn from the user's reference pictures; no image pixels are used. The blade takes the cosmetic's gradient so the wardrobe can recolor it.
- **First-person weapons are drawn at 70%** so the bigger ones (greatsword, scythes) don't cover the view.
- **Wardrobe preview glows blend normally.** Additive blending into the preview's transparent buffer left low alpha, which darkened the menu behind it. Glows and additive parts use translucent blending only there; in the world they stay additive.
- **The Freecam mod is supported but not bundled.** The uploaded jar is for 1.21.10. On 1.21.11 its mixins needed patching, and toggling it still crashed. A reference check found calls to methods that no longer exist: `FreeCamera` → `method_65352(Z)V`, and `MathHelper.method_15374(F)F`, now `(D)F`. Its bundled Cloth Config 20.0.148 calls removed methods too. Bundling it would crash on F4. Instead, `compat/FreecamMod.java` found an installed Freecam by reflection (classes loaded without initializing) and drove it. The Engine setting defaulted to "Freecam Mod" and fell back to Void when the mod was missing. (Removed on 2026-12-21 with the colliding Freecam, see below.)
- **Version format:** the jar is `void-visuals-v3.jar` and the menu shows "v3", but `fabric.mod.json` uses `3.0.0+v3`, because Fabric Loader warns about a plain "v3".

## 2026-12-21 — one Freecam #utility
- **One Freecam, the noclip one, on the user's request.** The regular Freecam (stopped at blocks, forced collision in multiplayer, optional Freecam mod engine) was removed. Noclip Freecam was renamed **Freecam**, keeps passing through blocks in singleplayer and multiplayer, and is still off by default. Its default key is now **F4** (the old Freecam key); F6 is free.
- **The Freecam mod bridge went with it.** `compat/FreecamMod.java` and the Engine and Freecam Mod Settings options only served the regular Freecam, so they were deleted rather than left unused. The Freecam mod by hashalite is no longer driven by Void Visuals; if it is installed, it runs on its own key.
- **Saved settings carry over.** Configs are keyed by module name, so a saved "Noclip Freecam" entry would otherwise be dropped and the old regular Freecam's entry would load instead. `ConfigManager.applyModules` moves a "Noclip Freecam" entry onto "Freecam" when present, for `modules.json` and saved configs alike, so the noclip camera's speeds, tripods and key (F6 if it was never changed) are kept. Saves without it (v2) load the old Freecam entry, whose settings use the same names.

## 2026-12-21 — Auto Reconnect #utility
- **Triggered by vanilla's disconnected screen.** Pressing Disconnect or cancelling a connect goes to a menu instead, so on-purpose leaving needs no flag; reaching a menu also forgets the server.
- **Failed first connects are retried too** (server offline or full), not only drops from a server you had already joined.
- **Server transfers keep the first address,** because transferred-to servers usually refuse direct joins.

## 2026-12-21 — Storage ESP #utility
- **A third fair-play exception, on the user's request.** Off by default, with the X-ray warning in its description and the README.
- **Own code, not Meteor's** (which is GPL). It reads each loaded chunk's block entity list twice a second, so it needs no block scan, thread or mixin.

## 2026-12-21 — Sus Chunk Finder #utility
- **Our own take on the idea in Krypton client,** which is closed; none of its code was seen or used. Off by default, a fourth fair-play exception on the user's request.
- **Signs were checked against the game's data.** Kelp generates at age 20–23, so 25 means it grew. Blocks found in structure files (hoppers, repeaters, brewing stands...) are left out. Player blocks aren't counted in the End, because end cities have ender chests and shulker boxes.
- **Counts per section, 4 chunks per tick on the main thread.** The palette check skips almost every section, so it needs no worker thread.
- **Vines, amethyst and sculk were added on request, with limits measured on 2,711 untouched chunks** (seed 12345): the longest natural vines were under 20 blocks, no geode had 10 crystals that were nearly all full clusters, and all sculk was within one chunk of deep dark. Min Score became Sensitivity plus an amount per sign.

## 2026-12-21 — Player ESP #visuals
- **A fifth fair-play exception, on the user's request.** Off by default, separate from Chams, which stays depth-tested.
- **Meteor's ESP was the reference for features, not code** (it is GPL): styles, line or fill shape, fill opacity, fade distance and distance colors.
- **The outline is vanilla's glowing effect,** turned on through `MinecraftClient.hasOutline`, which is also where other mods look before skipping hidden entities. Invisible players are left out on purpose.

## 2026-12-22 — Block ESP #utility
- **A sixth fair-play exception, on the user's request.** Meteor's Block ESP was the reference for features, not code (it is GPL).
- **One scanner for both modules.** Geode Finder's background scanner is now `scan/BlockScanner`, with `scan/BlockMesh` for the shapes. Each module has its own.
- **A page to pick blocks** instead of a text field for names. The list is a new setting type, `BlockListSetting`.
- **Design and plan:** `void-visuals/docs/superpowers/`.

## 2026-12-22 — Shieldbreaker #pvp
- **The first module that automates part of a fight, on the user's request.** Off by default and listed with the fair-play exceptions.
- **Nothing hides it.** The request was for an undetectable version; evading anti-cheats and staff checks is left out on purpose.
- **The switch happens inside the attack,** so the game's own code sends the slot change right before the hit.

## 2026-12-22 — Dune skies and environment #dune #visuals
- **Every setting is saved, so new defaults don't reach existing users by themselves.** `DuneLooks` removes a saved look only when all of its values are the old defaults, once, marked by `duneLooks` in `modules.json`.
- **Atmosphere still matches the sky** by default, because a fixed sand fog would glow at night.

## 2026-12-22 — Dune Client v1, Prime Chunk Finder #dune #utility
- **Only the visible name changed.** The mod id, config folder and packages stay `voidvisuals`; changing them would lose everyone's settings, saved configs and share codes. The vault folder keeps its name so links work.
- **Prime Chunk Finder needs two different signs,** so a village field or a mansion's chest room isn't enough.
- **Its amounts were measured on about 10,500 untouched chunks** (seeds 12345 and 777) with villages, mansions, strongholds, trial chambers, ancient cities, bastions, fortresses and more: none is marked at the defaults. Ancient cities and trial chambers needed their own rules, because they contain repeaters, hoppers and dispensers.

## 2026-12-22 — Nametags, Tracers, Auto Totem #visuals #pvp
- **Nametags are drawn on the HUD** at each player's screen position, so text and item icons stay sharp and show through walls. The vanilla tag is hidden for whoever gets one.
- **Off by default and listed with the fair-play exceptions.** Tracers and Nametags follow Meteor Client's features, with no code from it (GPL).
- **Auto Totem isn't hidden.** An undetectable version was requested and left out, like Shieldbreaker's; it shows a warning instead.
- **A used totem is noticed by the pop itself** while a chest is open, because the server doesn't update the offhand then.

## 2026-12-22 — Auto Miner #utility
- **Off by default and listed with the fair-play exceptions:** it finds blocks through terrain and plays by itself.
- **No reaction to staff.** Stopping, going AFK or logging out when an admin is detected was requested and left out, because it would hide the module from them.
- **It digs with the attack key** on what the crosshair is on, so reach, speed and tool rules are the game's own.
- **It doesn't place blocks,** so it can't cross gaps or lava. Anything touching a fluid is left alone.
- **It fights mobs instead of stopping,** since standing still among them is worse. Bosses and Wardens stop it.

## 2026-12-22 — Attack Aura #pvp
- **Fights for the player, on the user's request.** Off by default and listed with the fair-play exceptions.
- **Nothing hides it.** Requests for a Grim bypass and a "ghost" mode were left out on purpose; it shows a warning instead.
- **It hits only what the crosshair is on,** so vanilla reach and walls apply without extra checks.
- **Fixed rules per gamemode** instead of learning from recordings of top players.
- **Aim isn't disguised.** Making the tracking look less obvious was requested and left out, for the same reason as "ghost" mode.
- **Water goes a few blocks away on the far side** and flows in, so the opponent can hardly web it. The spot is random among the best ones.
- **A plate, not a web, at the feet in the trap:** water flows into webs and breaks them, but can't enter a plate's block.
- **Built in phases:** Sword, Axe and Mace first; then SMP, Diamond SMP, UHC (both done); then Pot, NethPot; then Spear Mace, Cart, Mole.

## 2026-12-22 — Auto Stun Slam #pvp
- **Same terms as Shieldbreaker:** off by default, only extends your own attack, nothing hides it.
- **Both hits go out together.** The server drops the shield on the axe hit, so the mace hit right after it lands.
- **Only When Falling is on by default,** because a mace only gets its smash bonus after a fall of over 1.5 blocks. (Superseded the same day: in a normal jump it then only broke the shield, which looked broken. The mace now always follows; **Smash Only** brings the old way back. The setting has a new name so that old saved settings don't keep the problem.)

## 2026-12-22 — Base Hunter #utility
- **Own module, not an Auto Miner mode.** Both use the same digging code (`mine/PathDigger.java`).
- **Chunk marks are only a hint.** Marks or containers make it look closer; the AI decides.
- **The AI is built in.** A first version asked Claude with an API key. It was replaced before release: no account, no cost, and nothing leaves the computer.
- **It judges block counts, not the picture.** A network that understands pictures would make the mod many times bigger.
- **Trained on real terrain and made-up bases.** The terrain is real (about 11,500 untouched chunks with villages, mansions, strongholds, bastions and more). The player builds are simulated in `tools/base-ai/train.py`, because there is no list of real bases.
- **80 % by default.** The surest natural place, a mansion, gets 34 %.
- **One answer per type,** because a base can be a home and a farm at once. The surest answer counts.
- **Grief is judged by a second network,** only close to the middle and only from crafted blocks, so caves around a base don't look like damage. It learned from simulated buildings, whole and damaged.
- **It doesn't react to staff,** and nothing hides it from anti-cheats.

## 2026-12-22 — Fast Crystal #pvp
- **It only speeds up your own clicks.** No aiming, hitting or placing by itself; that would be a Crystal Aura.
- **A hidden crystal comes back if the server keeps it,** after your ping plus half a second. Otherwise you'd run into crystals you can't see.
- **The delay is fixed and yours to set, not random.** Random timing or made-up speed patterns would only serve to look human to anti-cheats, and nothing in this mod hides from them.

## 2026-12-22 — Auto Anchor #pvp
- **It takes a new click, not a held button.** Otherwise holding use after placing an anchor would blow it up in your face.
- **The delay is fixed and yours to set, not random,** for the same reason as in Fast Crystal.
- **One glowstone is enough,** because the blast is the same with one charge or four.
- **Same terms as Shieldbreaker:** off by default, only extends your own click, nothing hides it.

## 2026-12-22 — Schematic Builder #utility
- **Litematica's selected placement comes first,** because that's where people already place schematics. It's looked up by name at runtime, so the mod neither needs Litematica nor contains any of its code.
- **The meter changes real speed and smoothness, not consistency.** The pace is steady at every level. Making it uneven on purpose would only disguise it as a person, and nothing in this mod does that.
- **Safe before fast:** bottom up, sneaking at edges, no drop over three blocks, only its own scaffold is dug away, and it never stands where water is to go.
- **All water before any kelp.** Flowing water sets off a kelp farm's observers, and the pistons then break the kelp just planted.
- **It asks the game what a click would place** instead of keeping a table of block rules. That's how stairs, observers and logs come out the right way.
- **Same terms as Auto Miner:** off by default, warns when it turns on, nothing hides it.

## 2026-12-22 — More weapon looks and size sliders #cosmetics
- **One wardrobe slot per weapon type,** so a sword and an axe can look different at once. The sword slot is still called `WEAPONS` in saves and on the sync server, so nothing saved is lost and older clients just ignore the new slots.
- **The size slider belongs to the weapon type, not the design.** It works on vanilla weapons too and stays when you change designs. Each design keeps its own Scale on top.
- **Sync sends the two multiplied** as the design's scale, so the protocol and server didn't change.
- **Tridents are held around the middle of the shaft,** because vanilla draws them as a 3D model there, not as a sprite.
- **Maces are drawn at 55% in first person** (other sprite weapons at 70%), because their heads are thick and vanilla holds maces closer. Tridents stay at full size.
