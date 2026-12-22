---
tags: [voidvisuals, overview]
---
# Dune Client: Overview

Formerly Void Visuals; the folder, notes and mod id keep the old name.

#voidvisuals

A client-side, purely cosmetic Fabric mod for **Minecraft 1.21.11** (Java 21, Fabric Loader 0.20.1+, Fabric API).
It is fair-play by default: no through-wall rendering, no X-ray, no reach or hitbox changes, no automation, and no packets a vanilla client wouldn't send. It adds eighteen opt-in exceptions, Shieldbreaker, Auto Stun Slam and Auto Anchor (automate part of a fight), Attack Aura (fights for you), Auto Miner (mines for you), Base Hunter (tunnels and looks for bases for you), Schematic Builder (builds for you), Auto Totem (handles totems for you), Fast Crystal (speeds up your own crystals), Player ESP, Tracers, Nametags, Block ESP, Freecam (passes through blocks), Geode Finder, Storage ESP and Sus Chunk Finder (off by default, may be bannable; see [[Decisions]]).

Current version: **v1** (`files/dune-client-v1.jar`), the successor of Void Visuals v3.

- Roadmap: [[Roadmap]] · Changelog: [[Changelog]] · Decisions: [[Decisions]] · Known issues: [[Known Issues]] · Performance: [[Performance]]
- Coding guide: [[Utility Mod Coding Guide]]
- v1 notes: [[Void Visuals]] · [[Void Visuals - README]] · [[Void Visuals - API uncertainties]]

## Features (v2 target)
- **UI:** text-only sidebar menu (Home, Visuals, Cosmetics, Characters, Nameswitch, PvP, Utility, Configs, Settings), module cards, global search (Ctrl+F)
- **Cosmetics:** hats, capes, wings, back items, auras, halos, pets, masks, emotes, outfits; material modes and colorways
- **Characters:** Doom, a sculpted 3D player-model replacement, and a `.bbmodel` / `.geo.json` importer
- **Nameswitch:** shows another player's skin and name on your own player, and skins and names you choose on other players, locally only
- **Cosmetics sync (v3):** optional self-hosted server so other Dune Client users see your cosmetics, character and emotes
- **Utility:** Freecam, Geode Finder, Storage ESP, Block ESP, Sus Chunk Finder, Prime Chunk Finder, Auto Miner, Base Hunter, Auto Reconnect, Staff Alert, Spotify, HUD Widgets
- **v1 modules:** sky, fog, particles, time and weather, glass hands, item view, chams, shockwave, PvP visuals, crosshair, configs

## Keybinds
| Key | Action |
|---|---|
| Right Shift | Open menu (rebindable) |
| Esc | Back one page, then close |
| Ctrl+F | Global search (in the menu) |
| B (hold) | Emote wheel (rebindable in Visuals › Cosmetics) |
| F4 | Freecam (passes through blocks; module off by default) |

## Folders (inside `.minecraft/config/voidvisuals/`)
| Folder | Purpose |
|---|---|
| `modules.json`, `settings.json`, `configs.json` | autosaved state |
| `capes/` | custom cape PNGs |
| `characters/` | `.bbmodel` / `.geo.json` + PNG characters |
| `skins/` | Nameswitch skin cache |
| `cosmetics.json` | wardrobe, styles, outfits |

## Screenshots
![[v2-visuals-menu.png]]
![[v2-cosmetics-menu.png]]
![[v2-cosmetics-world.png]]

## Source
`Projects/Void Visuals/void-visuals/` (Gradle project). Build: `./gradlew build` → `build/libs/`.
