---
project: Void Visuals
type: minecraft-mod
loader: fabric
minecraft: 1.21.11
version: 2.0.0
status: built, partly tested in game
updated: 2026-12-13
tags: [void-visuals, minecraft-mod, fabric, project]
---

# Void Visuals

A client-side Fabric visuals mod for Minecraft 1.21.11: custom sky, fog, color grading, world
effects, PvP readability tweaks, a settings menu and shareable configs. It changes only what you see.
It works on vanilla servers and sends no packets a vanilla client wouldn't.

![[void-visuals-screens.jpg]]

## Files

- Mod jar (put it in `mods`): [void-visuals-2.0.0.jar](files/void-visuals-2.0.0.jar) (v1: [void-visuals-1.0.0.jar](files/void-visuals-1.0.0.jar))
- Full source: [void-visuals-src.zip](files/void-visuals-src.zip). It includes the build files, so
  `./gradlew build` rebuilds the jar.
- Docs: [[Void Visuals - README]] and [[Void Visuals - API uncertainties]]

## Install

1. Install Fabric Loader 0.20.1 or newer for Minecraft 1.21.11.
2. Put **Fabric API** (0.141.7+1.21.11 or newer) and `void-visuals-2.0.0.jar` in the `mods` folder.
3. Use Java 21.
4. In game, press **Right Shift** to open the menu. You can rebind it in Settings.

## What's in it

**Visuals (14):**
1. Custom Sky
2. Atmosphere (fog)
3. Ambient Particles
4. Time Changer
5. Weather Changer
6. Shader Skies
7. Glass Hands
8. Item View (swing speed and item position)
9. Chams
10. Cosmetics (halo, wings, China hat)
11. World Cubes and fireflies
12. Vibrant
13. Pale
14. Shockwave

**PvP (10, all off by default):**
1. Low Fire
2. Low Shield
3. Clear View (water and lava)
4. Hit Color
5. Totem Pop Visuals
6. Cart Visuals (TNT minecart)
7. Crystal Visuals (crystals and anchors)
8. Diamond SMP Pack (one-click preset you can undo)
9. Custom Crosshair
10. Damage Tint

**Menu:** Home, Visuals and PvP pages with search, per-module settings, saved configs with share
codes, and Settings (accent color, blur, animation speed, GUI scale, menu key).
- Font: Inter, drawn as SDF text.
- Panels: SDF rounded rectangles drawn by a custom shader.
- Background blur: vanilla's own screen blur.

Full module details are in [[Void Visuals - README]].

## Fair-play rules

These come from the original spec. Each is reflected in the code.

- No ESP through walls, no X-ray, no reach or hitbox changes, no automation.
- **Chams were kept and are depth-tested only.** There is no through-walls option, and invisible
  players are skipped.
- No extra packets. The mod only reads what the client already receives.
- Time and weather changes are visual only. They apply only while a frame is drawn, so gameplay
  checks such as trident riptide still use the server's real weather and time.
- Swing speed changes only the animation. The swing packet is sent exactly as in vanilla.

## Build setup

| Thing | Version |
|---|---|
| Minecraft | 1.21.11 |
| Yarn mappings | 1.21.11+build.6 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.141.7+1.21.11 |
| Loom | 1.17.21 (Gradle 9.9.4) |
| Java | 21 |

- Build the jar: `./gradlew build`, which writes `build/libs/void-visuals-2.0.0.jar`.
- Run a dev client: `./gradlew runClient`. Add `-PquickPlay="New World"` to join a world directly.
- If Maven Central rate-limits the build, add `--max-workers=1`.
- The jar is remapped to intermediary names, so it runs in normal launchers.

## Test results (2026-12-13, dev client, no Sodium or Iris)

**Loads cleanly:**
- All 24 modules register.
- All 22 mixins apply, with strict "must match" checking on.
- Every custom shader compiles. No runtime errors in the log.

**Seen working in game:**
- Custom sky with stars and aurora.
- Vibrant grading, fog blur and sky glow.
- Glass hands.
- Hand chams and self chams (fill and outline).
- Halo.
- World cubes and fireflies.
- Custom crosshair.
- TNT-cart fuse timer and explosion.
- Shockwave ring that follows the ground, with the distortion ripple.
- Hit Color: a purple hurt tint replaces vanilla red.
- The menu pages.
- Diamond SMP Pack: turning it on applied every change, and Undo restored the exact previous values.

**Not checked by eye yet:**
- Crystal and anchor visuals.
- Totem pops.
- Low Fire, Low Shield, Clear View, Damage Tint.
- Time and Weather Changer.
- Pale.
- Wings and China hat.
- Atmosphere's per-dimension profiles.

They compile and their hooks load. Also untested: Sodium, Iris, and real multiplayer servers.

**Tweaks made during testing:**
- Notifications now draw above the menu instead of behind its blur.
- Vibrant's default saturation went from 2.5 to 1.6.

## Next steps

- [ ] Test crystals, anchors and totem pops on a server, or in singleplayer with `/summon`.
- [ ] Test with Sodium and Iris installed.
- [ ] Look at the wings and China hat in third person.
- [ ] Maybe make the Shockwave ring a little thicker by default. It is thin when seen from eye level.

## Related

- [[VAMP - Opus 5.5 visuals]]: the TikTok looked at earlier in the same session, captioned "Vamp
  Visuals Showcase".
- Index: [[Projects Index]]
