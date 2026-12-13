---
tags: [voidvisuals, changelog]
---
# Changelog

#voidvisuals · [[Roadmap]]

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
