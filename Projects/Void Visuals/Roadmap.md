---
tags: [voidvisuals, roadmap]
---
# Roadmap

#voidvisuals · [[Overview]] · [[Changelog]] · [[Known Issues]]

## Next steps
- Freecam: install the official Freecam build for 1.21.11 and test **Engine → Freecam Mod** end to end (F4, settings button, key sync).
- Weapons: maybe a size slider per weapon, and swapping axes, maces and tridents too. Check them on a real GPU and in PvP.
- v3 is done: `files/void-visuals-v3.jar`. See [[Changelog]].
- Test the sync server with real Mojang sign-in (`VV_AUTH=mojang`) on a host that can reach Mojang; only the offline path was tested here.
- Sync: share imported characters and custom cape images (needs uploads and size limits on the server).
- Cosmetics: keep tall hats from covering the nametag.
- Geode Finder: re-check FPS on a real GPU.
- Hit Effects: an undo for Void Config (like PvP Preset's snapshot), and maybe bigger effects on hit streaks.
- Scene looks: maybe a one-click "Scene" preset that sets sky, fog, particles and cosmetics together; the clip's "Glass Floor" wasn't built (unclear what it shows).
- Panels menu: save dragged panel positions to disk; an inline color picker.
- HUD Widgets: maybe hide the vanilla effect icons (top right) while the Potions widget is on, and let widgets be dragged.
- Test the Spotify module with a real account: link, live song, cover, and keys with Premium.
- All phases (1–8) are done. The v2 jar is `files/void-visuals-2.0.0.jar`.
- Test on a real PC with a GPU: re-run the [[Performance]] checks there (Debug Overlay, Post Effects Quality Low vs High, Potato Mode).
- Check on a real client: Sodium and Iris together with Void Visuals, including Freecam (they can't be downloaded in the dev container).
- Check on a real server: Freecam block collision in multiplayer, and Staff Alert detection with real staff players.
- Check on a real client: a live Nameswitch lookup (Mojang hosts are blocked in the dev container).
- Check by eye: the v1 visuals listed in [[Known Issues]].

## Phases
- [x] Phase 1: UI fix and upgrade #phase1
- [x] Phase 2: Cosmetics system #phase2
- [x] Phase 3: Characters #phase3
- [x] Phase 4: Nameswitch #phase4
- [x] Phase 5: Packs #phase5
- [x] Phase 6: Keep v1 modules working #phase6
- [x] Phase 7: Final pass (performance, Sodium/Iris, README) #phase7
- [x] Phase 8: Freecam, Staff Alert, lightweight pass #phase8
  - [x] 8A: Freecam (Utility category, F4, tripod slots, input blocking, Sodium/Iris)
  - [x] 8B: Staff Alert (gamemode, keyword and list signals; edge flash and banner; per-server profiles)
  - [x] 8C: Lightweight pass (profile first, zero cost when off, no allocations, lazy loading, quality settings, Potato mode, `Performance.md`)
- [x] Extra: Spotify now-playing module #spotify
- [x] Extra: HUD Widgets #hud
- [x] Extra: Panels menu style #ui
- [x] v3: text-only menu, Noclip Freecam, packs removed, cosmetics anchored to model parts, cosmetics sync server, Geode Finder #v3
