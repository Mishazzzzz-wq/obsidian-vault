---
tags: [voidvisuals, performance]
---
# Performance

#voidvisuals · [[Roadmap]] · [[Changelog]] · [[Known Issues]]

Before and after numbers for the Phase 8C lightweight pass.

## How it was measured
- The dev container has no GPU, so Minecraft runs with software rendering (llvmpipe) under Xvfb at 1280×720. FPS is very low in absolute terms. Compare the numbers **with each other**, not with a real PC.
- Bench run (`-PdevBench=1`):
  - A flat dev world at night, third-person back view.
  - Modules on: Custom Sky, Atmosphere, Ambient Particles, Cosmetics and Vibrant.
  - Resource packs on: Neon Pop, Weapon Colors and Spear & Mace.
  - FPS and heap are averaged over 20 s after an 8 s warmup.
  - Startup is measured from launch to the first frame with the loading overlay gone, so it includes the resource reload with the generated packs.
- Every run was repeated at least twice; the table shows the range.

## Results

| Metric | Before 8C | After 8C | Change |
|---|---|---|---|
| FPS, default settings (High) | 10.6–11.7 | 11.3 | same (within noise) |
| FPS, Post Effects Quality Low | not available | 12.3 | about +9% vs High |
| FPS, Potato Mode | not available | 12.05 | about +7% vs High |
| Frame time, High | 85–94 ms | about 88 ms | same |
| Frame time, Low | not available | about 81 ms | −7 ms |
| Startup to first frame | 14.4–14.9 s | 13.4–14.7 s with a warm pack cache | about −0.5 s |
| Startup, first run (cold cache) | 14.4–14.9 s | 14.4–15.7 s | same or slightly slower (it writes the cache) |
| Pack recolor work at startup | 380 ms | 68–123 ms with a warm cache | −70% |
| Heap used in game | 419–420 MB | 414–416 MB | −4 MB |
| Jar size | 1,464,243 B | 1,029,182 B | −30% |
| Bundled fonts (uncompressed) | 1.67 MB | 0.63 MB | −62% |

## Debug overlay sample
Per-frame cost on the same scene (High quality, software rendering), from **Settings → Debug Overlay**:

| Label | ms per frame |
|---|---|
| Post FX (sky bloom, fog blur, grading) | 9.45 |
| Custom Sky | 1.56 |
| Cosmetics | 0.73 |
| Ambient Particles | 0.09 |
| Staff Alert | 0.01 |
| **Mod total** | **11.87** (of 85.8 ms per frame) |

On a real GPU these passes are far cheaper. The order matters, though: Post FX is where the Quality setting helps most.

## What changed
- **Profiling first:** `perf/Perf.java` adds timing probes. They cost nothing when off, because `start()` returns 0. The overlay shows per-module tick and listener time, plus the Post FX, Custom Sky and Menu UI render hooks.
- **Zero cost when off:** the event bus now skips listeners whose module is disabled. Before this, every listener ran and checked for itself.
- **Quality settings:** Post Effects Quality (Low: quarter-res, 1 blur pass; Medium: half-res, 1 pass; High: half-res, full passes), Particle Density, and Potato Mode (forces Low and caps particles at 35%). The default stays High, so nothing looks different out of the box.
- **Disk cache:** generated pack textures are stored in `config/voidvisuals/cache/packs/`, keyed by a hash of the recipe and the source image. A changed source or setting makes a new entry, and old files are pruned after 14 days.
- **UI:** text widths and ellipsized labels are cached, and long labels are ellipsized with a binary search instead of a character-by-character loop. Hidden pages were already skipped.
- **Jar:**
  - The Inter fonts are subset to Latin, Latin Extended, IPA, Greek, Cyrillic, punctuation and symbols.
  - The shaping tables were dropped too (GSUB, GPOS, GDEF), since Minecraft's TTF loader doesn't use them.
  - Glyphs outside the subset fall back to the Minecraft font.

## Checked for visual regressions
- **Fonts:** an A/B screenshot of the menu with the original and the subset fonts showed identical text. The only pixel differences were in the animated accent glow.
- **Quality settings:** the default (High) renders exactly as before; Low and Potato are opt-in.
- Nothing had to be reverted.

## Not done
- Startup work is not moved off the main thread. Pack generation runs when the game loads resources; the disk cache cuts most of that work instead.
- Textures are not unloaded when a page closes; thumbnails and skins stay loaded once seen.
- The menu still redraws every frame; only the text measuring is cached.
