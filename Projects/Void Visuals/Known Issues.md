---
tags: [voidvisuals, issues]
---
# Known Issues

#voidvisuals · [[Roadmap]]

- Still not checked by eye from v1: crystal and anchor visuals, totem pops, Low Shield, Clear View, Shockwave, Chams, wings and China hat. (Low Fire, Damage Tint, Time Changer, Pale, Custom Sky, Atmosphere, Ambient Particles and the crosshair were checked in Phase 6.)
- The emote wheel hasn't been checked by eye; the Sit emote was checked on a character (`cosmetic/EmoteWheelScreen.java`).
- In the menu preview, cosmetics are drawn over the player model and anything behind the body plane is culled; overlapping parts near the body can look slightly off (`ui/widget/PlayerPreview.java`).
- The cosmetics follow the head and body, but not arm or leg swings (they are drawn in the world pass, not on model parts).
- Characters stand upright while swimming, gliding or sleeping (vanilla tilts the whole body there; the character only follows part angles) (`character/CharacterRenderer.java`).
- Cosmetics still anchor to vanilla proportions, so on short or tall characters hats can float or sink.
- Characters are drawn without world fog and use a simple light factor instead of the lightmap.
- Imported models: only cubes (no mesh elements); face UV rotation and up/down face orientation follow Blockbench's convention as far as it could be checked with generated test models, not real community models.
- The first-person character arm follows the vanilla arm's pivot, so very differently shaped arms can sit off-center.
- Nameswitch: a live lookup against Mojang hasn't been tested (the dev container blocks those hosts); only cached skins and the offline error were checked.
- Nameswitch: other mods that read the skin from the network profile directly won't see the switched skin.
- Packs: only tried with generated test zips, not real community packs. Very large packs with a tint generate every texture at reload, which can make that reload slow.
- Packs: reordering in the vanilla pack screen is allowed, but our page puts Void Visuals packs back on top in its own order the next time you change something there.
- Sodium and Iris haven't been run with Void Visuals: Modrinth isn't reachable from the dev container. The render hooks are optional so a clash shouldn't crash, but an effect could silently be off; check the log for "did not hook".
- Freecam: vanilla only draws the hotbar and hearts for a player camera, so they disappear while flying even with Hide HUD off.
- Freecam: multiplayer collision was checked in singleplayer with the collision option on, not on a real server.
- Freecam with Sodium/Iris is untested (they can't be downloaded here). Culling follows the camera entity, so it should work.
- Staff Alert: detection of other players hasn't been tested on a real server (singleplayer has nobody else); only the alert visuals and keyword matching were checked. Vanished staff (not sent to the client) can't be detected.
- Performance was only measured with software rendering in the dev container; real-GPU numbers are still to do ([[Performance]]).
- The menu redraws every frame (only text measuring is cached), and textures stay loaded once seen; see "Not done" in [[Performance]].
- Characters outside the font subset (e.g. CJK) render in the Minecraft font instead of Inter.
- Freecam multiplayer collision and Staff Alert detection weren't tested on a real server.
- Staff Alert can't see permissions (LuckPerms `/ban`, `/vanish`) or fully vanished players; it relies on ranks shown in tab, name tags or chat. Hidden From Tab can flag NPC plugins that don't use version-2 UUIDs; turn that signal off on such servers.
- Spotify: real linking and live now-playing weren't tested (Spotify hosts are blocked in the dev container). Only the demo track and the JSON parsing were checked.
- Cosmetics preview: zooming out (scroll on the preview) shrinks the player body but leaves the cosmetics misplaced, e.g. the crown at the waist (`ui/widget/PlayerPreview.java`; the GUI entity renderer and the cosmetic mesh use different pivots when zoom != 1). Zoom 1 is correct. Found while recording the showcase; not fixed yet.
- Panels menu: picking a color in the classic Accent Color picker keeps the last gradient theme's end color for gradients; pick a theme again (or reset settings) to match.
- Glow cosmetics (Light Crown, Spirit Trail) wash out to white against very bright skies such as Pink Mist, because they are drawn additively.
- The Storm sky costs more GPU time than the other sky modes (about 30 noise samples per sky pixel); not yet timed on a real GPU (see [[Performance]]).
- Void Config has no undo; it changes Hit Color, Custom Sky and Ambient Particles settings directly (turn those off by hand to go back).
- Hit Effects were only tried on a villager in singleplayer; on servers the hit visuals show on every click on an entity, even if the server rejects the hit (the kill beam needs the death to be seen).
