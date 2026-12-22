# Block ESP: design

**Why:** find chosen blocks (ores, debris, spawners) through walls, which Storage ESP and Geode Finder don't cover.
Meteor's Block ESP is the reference for features, not code (it is GPL). Approved by the user on 2026-12-21.

## What it does
- Utility → Block ESP, off by default, described as something many servers ban.
- **Blocks:** Edit opens a searchable page of every block with icon, on/off switch and color. Starts with diamond ore,
  deepslate diamond ore, ancient debris and spawners. Each block has a sensible starting color.
- **Shape:** Lines, Fill or Both, with Fill Opacity. Touching blocks of one type merge into one shape.
- **Tracers:** a line from the crosshair to each group. Off by default.
- **Range:** 16 to 128 blocks, limited to loaded chunks.
- Mined and placed blocks update right away.
- At most 40,000 blocks are shown, nearest first.

## Limits
- No defence against fake ores sent by anti-X-ray servers. No per-block shape or tracer settings.

## Approaches
1. **Own module, background scanner like Geode Finder's, and a picker page** (picked): easy to use, no frame cost.
2. Block names typed into a text field: quicker to build, slow and error-prone to use.
3. Extra blocks in Geode Finder: mixes two tools.

## Left to the builder
Class layout, page styling within the existing theme, how starting colors are derived.
