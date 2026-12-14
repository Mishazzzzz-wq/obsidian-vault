---
tags: [voidvisuals, changelog]
---
# Changelog

#voidvisuals · [[Roadmap]]

## 2026-12-14 — Phase 4: Nameswitch #phase4
- New `nameswitch` package: `SkinFetcher` looks names up with the Mojang API (`api.mojang.com` → `sessionserver.mojang.com` textures → PNGs) on Java's async HTTP client; `Nameswitch` caches profiles and PNGs in `config/voidvisuals/nameswitch/cache/`, keeps history (24) and favorites in `config/voidvisuals/nameswitch.json`, and restores the last choice on start.
- Errors: invalid name, not found, rate limit (exponential backoff from 30 s to 10 min, uses the saved skin meanwhile), offline (uses the saved skin). Cached skins are reused for 6 hours without a lookup.
- Your player, first-person hand and tab-list head wear the skin (`mixin/AbstractClientPlayerEntityMixin.java`, `mixin/PlayerListEntryMixin.java`); slim/classic and cape follow the profile; legacy 64×32 skins are upgraded like vanilla does.
- Optional local nametag (third person) and tab-list name, labelled "Only you can see this" (`mixin/PlayerEntityRendererNameMixin.java`, `mixin/PlayerListHudMixin.java`).
- Nameswitch page: username field, Apply, Reset to my skin, status line, history with head icons, favorites (heart), right-click to remove (`ui/page/NameswitchPage.java`).
- Checked in game with planted cache entries (generated test skins): skin on the player in the world and the preview, head icons, favorites, the local nametag, and the offline error path (the dev container can't reach Mojang). Screenshots: `files/v2-nameswitch.png`, `files/v2-nameswitch-nametag.png`.
- Commit: see [[Devlog/2026-12-14]].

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
