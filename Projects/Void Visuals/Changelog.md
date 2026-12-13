---
tags: [voidvisuals, changelog]
---
# Changelog

#voidvisuals · [[Roadmap]]

## 2026-12-13 — Phase 1 (part 1, WIP): UI #phase1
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
