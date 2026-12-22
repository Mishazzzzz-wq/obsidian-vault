---
tags: [voidvisuals, issues]
---
# Known Issues

#voidvisuals · [[Roadmap]]

## v3 #v3
- Auto Miner: doesn't place blocks, eat, or pick tools from the inventory. It looks only in loaded chunks and doesn't explore for more. Fights were tested against zombies, skeletons, creepers and spiders, not flying mobs, bosses or the Nether.
- Base Hunter: its AI learned player builds from simulated examples, not real bases, so expect some misses. A stash of about 30 plain chests or fewer with nothing else stays just under 80 %; a lower AI Certainty finds more of those. The grief check also learned from simulated damage: it can't tell looted chests, and doesn't judge bases with fewer than 40 crafted blocks, such as rooms dug into stone. One creeper hole shouldn't count as grief; that was checked only in simulation. Villagers count only as far as the server shows them. It doesn't place blocks or eat. Tested in a stone area with placed rooms, not on a public server, in the Nether or over long distances.
- Schematic Builder: the link to Litematica was tested with a stand-in that answers like Litematica 0.26.17, checked against its source code, not with the real mod running. Tested only on a vanilla server, on flat ground, with builds of up to 203 blocks.
- Schematic Builder: doesn't build lava, fire, potted plants or water inside other blocks, doesn't set repeater delays, comparator modes or the way rails curve, and can't place an observer facing up. Blocks in the way stay, and it reports them. It doesn't take items from chests. Tall builds go slowly, because it puts up and removes scaffold as it goes (203-block house: about 4 minutes at Smoothness 1), and a scaffold block can stay behind inside a closed room; it says so.
- Auto Totem: tested only on a vanilla server. Anti-cheats may detect items moving without the inventory open. It can't save you from two deadly hits before the next totem arrives, or from the void.
- Fast Crystal: tested only on a vanilla server, with 0 and 200 ms ping. Anti-cheats may flag the short place delay. The ping still limits how soon a placed crystal shows up to be hit.
- Auto Anchor: charges and detonates within a tick or so, which anti-cheats may detect. It doesn't check whether the blast hurts you. Glowstone must be in the hotbar, not the offhand. Tested only on a vanilla server.
- Nametags: some servers hide or fake other players' health. Tags of players standing close together overlap, nearest on top. The scoreboard line under vanilla name tags isn't shown. Not tested with Sodium or Iris, or with crowds.
- Tracers: only what the server sends can be shown, usually players within its view distance. Not tested with Sodium or Iris, or with hundreds of mobs.
- Attack Aura webs and water: tested on flat ground on a vanilla server, against an opponent who stood still, blocked or ran straight, not one who fights back, webs again or pours water. Without a water bucket it stays in the web and fights from there. Not tried in the Nether, where it doesn't use water.
- Attack Aura: rarely, a whole session missed that the opponent was blocking, so it kept hitting the shield with a sword (seen in 2 test sessions, both after the opponent had died and respawned). Later runs, before and after a precaution was added, didn't show it again, so the cause isn't confirmed. Rejoining the server cleared it. Tested only on a vanilla server, against an opponent who stood still.
- Auto Stun Slam: sends two attacks at once, which anti-cheats may detect. It uses the first axe and mace in the hotbar. Tested only on a vanilla server. On the ground the mace hit does under one heart, because the game only gives the smash bonus after a fall.
- Shieldbreaker: anti-cheats may detect the instant axe switch, by design. It uses the first axe in the hotbar. Tested only on a vanilla server.
- Block ESP: servers with anti-X-ray can send fake ores, which show up as real. Every block is drawn as a full cube. At most 500 tracers. Lines fade with distance like the fog. Not tested with Sodium or Iris.
- Player ESP: the Outline style has a fixed width and doesn't fade up close. Not tested on players using a custom character model, or with Sodium or Iris.
- Prime Chunk Finder: a mark is a strong hint, not proof. Bases of a few blocks stay unmarked, and so do bases below Y 0 near the deep dark or inside a trial chamber. High Sensitivity or Signs Needed 1 can mark villages and bastions. Not tested on a public server.
- An old `void-visuals` jar next to the new one: Fabric sees the same mod twice and may load the old one, whose version number is higher. Delete the old jar.
- Sus Chunk Finder: a mark is a hint, not proof. Shortening Vine Length below about 16 marks natural jungle and swamp. Some ancient city pieces contain sideways deepslate, so a city can be marked. Anti-X-ray servers that hide or fake blocks can cause misses or false marks. Not tested on a public server or in the Nether or End.
- Storage ESP: chest and hopper minecarts aren't shown. Servers with anti-X-ray may hide containers from the client. FPS with thousands of containers wasn't measured.
- Auto Reconnect retries after every kick, including bans and "logged in from another location". Use Cancel or Max Attempts there. Server transfers and proxies weren't tested.
- **Weapons:** swords, axes, maces and tridents are swapped (not spears). Only the held item changes: a thrown trident, a dropped weapon and the inventory icon look like vanilla. With Sync, others see your size only on weapons with a cosmetic on, at most 3x. A weapon in the off hand is swapped too. Light on held weapons is approximate: the handle darkens at night, and glowing parts stay bright. From behind, the body hides the weapon, as with vanilla swords. On the title screen (no world), the preview shows the weapon without a body.
- **Player ESP, Tracers, Nametags, Freecam, Geode Finder, Storage ESP, Block ESP, Sus Chunk Finder, Prime Chunk Finder, Auto Miner and Base Hunter can see through walls.** All are off by default, but servers that forbid X-ray may ban players who use them. See [[Decisions]].
- Sync: Mojang sign-in (`VV_AUTH=mojang`) is untested; the dev container can't reach Mojang. The offline path (`VV_AUTH=none`) and the "sign-in refused" path were tested.
- Sync: imported characters and custom cape images aren't shared; other players see the cape's pattern and your normal skin instead of an imported character.
- Sync: Nameswitch stays local.
- Sync: the Render setup is untested on Render itself. The same settings were tested locally. Behind a proxy (`VV_PROXY=1`) the rate limit trusts the address the proxy reports, so a determined person could get around it.
- Sync: the sync server operator can see the UUIDs of players near you and your IP address.
- Cosmetics: tall hats (top hat, crown) can overlap the nametag in third person.
- Cosmetics: with a vanilla cape and a back item, the back item sits a little further out so the cape doesn't cover it.
- Geode Finder: FPS was measured only with software rendering (no drop there); not yet on a real GPU.
- The dev run folder still has `packs.json` and `packs/` from v2; the mod ignores them, and players can delete them.

## Older

- Still not checked by eye from v1: crystal and anchor visuals, totem pops, Low Shield, Clear View, Shockwave, Chams, wings and China hat. (Low Fire, Damage Tint, Time Changer, Pale, Custom Sky, Atmosphere, Ambient Particles and the crosshair were checked in Phase 6.)
- The emote wheel hasn't been checked by eye; the Sit emote was checked on a character (`cosmetic/EmoteWheelScreen.java`).
- Characters stand upright while swimming, gliding or sleeping (vanilla tilts the whole body there; the character only follows part angles) (`character/CharacterRenderer.java`).
- Cosmetics still anchor to vanilla proportions, so on short or tall characters hats can float or sink.
- Worn armor isn't visible on a character, also not on other mod users playing as one (`mixin/PlayerEntityModelMixin.java`).
- Doom's cape can cut through the ground or the legs in extreme poses, such as some emotes.
- Characters are drawn without world fog and use a simple light factor instead of the lightmap.
- Imported models: only cubes (no mesh elements); face UV rotation and up/down face orientation follow Blockbench's convention as far as it could be checked with generated test models, not real community models.
- The first-person character arm follows the vanilla arm's pivot, so very differently shaped arms can sit off-center.
- Nameswitch: a live lookup against Mojang hasn't been tested (the dev container blocks those hosts); only cached skins and the offline error were checked.
- Nameswitch, Other players: names in chat, death messages and the scoreboard stay the real ones.
- Nameswitch: other mods that read the skin from the network profile directly won't see the switched skin.
- Sodium and Iris haven't been run with Dune Client: Modrinth isn't reachable from the dev container. The render hooks are optional so a clash shouldn't crash, but an effect could silently be off; check the log for "did not hook".
- Freecam: vanilla only draws the hotbar and hearts for a player camera, so they disappear while flying even with Hide HUD off.
- Freecam with Sodium/Iris is untested (they can't be downloaded here). Culling follows the camera entity, so it should work.
- Staff Alert: detection of other players hasn't been tested on a real server (singleplayer has nobody else); only the alert visuals and keyword matching were checked. Vanished staff (not sent to the client) can't be detected.
- Performance was only measured with software rendering in the dev container; real-GPU numbers are still to do ([[Performance]]).
- The menu redraws every frame (only text measuring is cached), and textures stay loaded once seen; see "Not done" in [[Performance]].
- Characters outside the font subset (e.g. CJK) render in the Minecraft font instead of Inter.
- Staff Alert detection wasn't tested on a real server.
- Staff Alert can't see permissions (LuckPerms `/ban`, `/vanish`) or fully vanished players; it relies on ranks shown in tab, name tags or chat. Hidden From Tab can flag NPC plugins that don't use version-2 UUIDs; turn that signal off on such servers.
- Spotify: real linking and live now-playing weren't tested (Spotify hosts are blocked in the dev container). Only the demo track and the JSON parsing were checked.
- Cosmetics preview: zooming out (scroll on the preview) shrinks the player body but leaves the cosmetics misplaced, e.g. the crown at the waist (`ui/widget/PlayerPreview.java`; the GUI entity renderer and the cosmetic mesh use different pivots when zoom != 1). Zoom 1 is correct. Found while recording the showcase; not fixed yet.
- Panels menu: picking a color in the classic Accent Color picker keeps the last gradient theme's end color for gradients; pick a theme again (or reset settings) to match.
- Glow cosmetics (Light Crown, Spirit Trail) wash out to white against very bright skies such as Pink Mist, because they are drawn additively.
- The Storm sky costs more GPU time than the other sky modes (about 30 noise samples per sky pixel); not yet timed on a real GPU (see [[Performance]]).
- Void Config has no undo; it changes Hit Color, Custom Sky and Ambient Particles settings directly (turn those off by hand to go back).
- Hit Effects were only tried on a villager in singleplayer; on servers the hit visuals show on every click on an entity, even if the server rejects the hit (the kill beam needs the death to be seen).
