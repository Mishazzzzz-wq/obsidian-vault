---
tags: [voidvisuals, roadmap]
---
# Roadmap

#voidvisuals · [[Overview]] · [[Changelog]] · [[Known Issues]]

## Next steps
- Phase 4 (Nameswitch) is next: username field, async Mojang profile and skin fetch with disk cache, history and favorites, local nametag option, "Reset to my skin". Mojang hosts are blocked in this dev container, so the live fetch can only be tested on a real client.
- Phase 8 waits until Phases 1–7 are done.

## Phases
- [x] Phase 1: UI fix and upgrade #phase1
- [x] Phase 2: Cosmetics system #phase2
- [x] Phase 3: Characters #phase3
- [ ] Phase 4: Nameswitch #phase4
- [ ] Phase 5: Packs #phase5
- [ ] Phase 6: Keep v1 modules working #phase6
- [ ] Phase 7: Final pass (performance, Sodium/Iris, README) #phase7
- [ ] Phase 8: Freecam, Staff Alert, lightweight pass #phase8 (queued: start only once Phases 1–7 are ticked and the build passes)
  - [ ] 8A: Freecam (Utility category, F4, tripod slots, input blocking, Sodium/Iris)
  - [ ] 8B: Staff Alert (gamemode, keyword and list signals; edge flash and banner; per-server profiles)
  - [ ] 8C: Lightweight pass (profile first, zero cost when off, no allocations, lazy loading, quality settings, Potato mode, `Performance.md`)
