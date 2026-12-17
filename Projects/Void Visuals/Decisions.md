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
- **Imported textures are baked to colored quads** (one per run of same-colored texels, max 24k quads per model) instead of uploading a texture. Pixel-art models look the same, and no GPU texture lifecycle is needed.
- **Menu 3D has no depth buffer**, so the `GuiMesh` culls back faces of closed shapes (boxes, imported cubes) and splits long triangles before sorting back to front.
- **Nameswitch overrides the skin at the getters** (`AbstractClientPlayerEntity.getSkin`, `PlayerListEntry.getSkinTextures`) for your own UUID only, with textures registered from the disk cache. Nothing is sent to the server, and the game profile is untouched.
- **Packs are generated, not shipped.** Built-in packs reprocess the textures already loaded from the game (or the enabled packs below them) at resource-reload time, so no third-party art is bundled and the result follows whatever version of the game is installed.
- **Pack PvP tweaks are texture-only** (shrunken sword/totem sprites, smaller hit particles, glass hotbar). Nothing changes reach, hitboxes or what is visible through walls.
- **Our packs are normal resource-pack profiles** (ids start with `voidvisuals/`), added to the client's pack manager. The game's own options keep which packs are enabled; `packs.json` keeps their order and settings. This means the vanilla pack screen and our page agree.
- **Render hooks are optional, everything else is required.** Hooks into classes that Sodium and Iris also change live in a second mixin config with `defaultRequire: 0`, so a clash turns off one effect instead of crashing the game. Hooks on our own features (menu, packs, skins, characters) stay required, so a broken mapping fails loudly in development.
- **v2 ships as 2.0.0** next to the v1 jar in `files/`, so the old download link keeps working.
- **Freecam is a camera entity, not a moved player.** The real player stays put and gets no input, so nothing about it changes for the server. Collision is forced on in multiplayer so freecam can't be used to look through walls, which keeps the fair-play rule.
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
- **Fair-play exception, on the user's request.** The original limits were: no through-wall rendering, no X-ray, no reach or hitbox changes, no automation, and no packets a vanilla client wouldn't send. The v3 spec asked for **Noclip Freecam** and a **Geode Finder** visible through terrain, which cross the first two. Both were built as asked, are **off by default**, and say so in their descriptions and the README. They may get players banned on servers that forbid X-ray or seeing through walls. Everything else keeps the original limits, and the normal Freecam still collides in multiplayer.
- **Packs removed entirely**, not hidden: the code, page, settings, mixin and menu entries are gone, so nothing can reference a missing pack. PvP Preset (which doesn't need packs) stays, in the PvP category.
- **Cosmetics are a feature renderer on the player model**, replacing the world-pass `Pose` approach from v2. Each cosmetic is drawn in its model part's space (`root` then part transform), so vanilla's own posing (swim, glide, ride, sneak, arm and leg swings) moves it. The v2 decision "cosmetics are procedural world geometry, not model parts" is superseded. Pets and the first-person aura stay in the world pass (they aren't attached to a part).
- **Cosmetics sync is a separate, self-hosted server**, not the Minecraft server: it works on any server, including vanilla ones, without plugins or extra packets. One Python file with no dependencies so anyone can run it; a Dockerfile for hosting.
- **Sync privacy:** the client sends only its UUID and cosmetic choices (item ids, styles, built-in character id, emote name). Imported characters and custom cape images are not uploaded. The server keeps no request logs. Looking up nearby players reveals their UUIDs and the client's IP to the sync server operator; this is noted in the server README.
- **Sync sign-in:** with `VV_AUTH=mojang`, the client proves it owns the UUID through Mojang's join-server check (the same one used when joining an online-mode server); the server never sees the access token. `VV_AUTH=none` is for testing and offline servers.
- **Sync failure mode:** reads and writes are on background threads, with backoff up to 5 minutes and cached looks kept on screen, so a dead server never blocks the game.
- **Geode Finder threading:** the main thread only checks each section's palette and copies sections that contain amethyst; one worker thread scans and builds the mesh, with a generation counter to drop stale work. This keeps the per-frame cost to drawing one cached mesh.
- **Version format:** the jar is `void-visuals-v3.jar` and the menu shows "v3", but `fabric.mod.json` uses `3.0.0+v3`, because Fabric Loader warns about a plain "v3".
