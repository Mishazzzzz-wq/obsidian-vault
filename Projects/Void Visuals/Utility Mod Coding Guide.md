---
tags: [voidvisuals, guide, fabric, coding]
---
# Utility Mod Coding Guide

#voidvisuals · [[Overview]] · [[Decisions]] · [[Known Issues]] · [[Changelog]]

What was learned building the utility and PvP modules of Dune Client (formerly Void Visuals), for whoever codes the next one.
Everything is for **Minecraft 1.21.11, Fabric, Yarn names, Java 21**. Other versions rename and move things.
Paths are relative to `void-visuals/src/main/java/dev/voidvisuals/`.

## Contents
1. [[#Project setup]]
2. [[#Anatomy of a module]]
3. [[#Adding a module, step by step]]
4. [[#Mixins]]
5. [[#Acting for the player]]
6. [[#Combat facts]]
7. [[#Webs, water and placing]]
8. [[#Items, armor and potions]]
9. [[#Finding blocks]]
10. [[#Drawing through walls]]
11. [[#Route finding and digging]]
12. [[#Fighting mobs]]
13. [[#Disconnecting and reconnecting]]
14. [[#Testing in the real game]]
15. [[#Bugs worth remembering]]
16. [[#House rules]]

## Project setup
| Thing | Value |
|---|---|
| Minecraft | 1.21.11 |
| Yarn mappings | 1.21.11+build.6 |
| Fabric Loader / API | 0.20.1 / 0.141.7+1.21.11 |
| Java | 21 |

```bash
./gradlew build
```
The jar lands in `build/libs/dune-client-v1.jar`. `./gradlew runClient` starts the game with the mod.

To check a name or a method's behavior, read the mapped game jar instead of guessing:
```bash
javap -p -c -cp <minecraft-merged jar> net.minecraft.entity.LivingEntity
```
The jar is under `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged/`. Names from memory are often from
another version: `FlyingEntity`, for example, doesn't exist in 1.21.11.

## Anatomy of a module
```java
public final class Example extends Module {
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to look", 64, 16, 128, 16).suffix(" blocks"));
    private final BooleanSetting extra = addSetting(new BooleanSetting("Extra", "Shows more options", false));
    private final ModeSetting mode = addSetting(new ModeSetting("Mode", "How to do it", "A", List.of("A", "B")).visibleWhen(extra::get));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns it on or off", KeybindSetting.UNBOUND));

    public Example() {
        super("Example", "One line about it", Category.UTILITY, false); // false = off by default
    }

    @Override protected void onEnable() { }
    @Override protected void onDisable() { }   // give back every key, slot and cache you took
    @Override public void onTick() { }         // end of each client tick, only while enabled
}
```
- Settings: `BooleanSetting`, `NumberSetting`, `ModeSetting`, `ColorSetting`, `KeybindSetting`, `TextSetting`, `BlockListSetting`. The menu and saving work by themselves.
- `onKeyPressed(int key)` runs only while the module is enabled and no screen is open. A **toggle** key therefore has to be handled in `input/KeyHandler.java`.
- `Notifications.push("...")` shows a short message at the bottom right.
- `Events` (in `event/`) has `WorldRender`, `HudRender`, `Attack`, `Kill`, `Land`, `Explosion` and more. Subscribe in the constructor and check `isEnabled()` in the handler.

## Adding a module, step by step
1. Write the class in `module/impl/<category>/`.
2. Add a field and an entry in the list in `module/Modules.java`.
3. Toggle key? Add it to `input/KeyHandler.java`.
4. New mixin? Add it to the right JSON file (see [[#Mixins]]).
5. Build, then test in the game ([[#Testing in the real game]]).
6. Update `README.md` (Fair play, features, numbered table), [[Overview]], [[Changelog]], [[Decisions]], [[Known Issues]] and the day's Devlog.
7. Copy the jar to `files/`.

## Mixins
- `voidvisuals.mixins.json` is **required**: if a hook doesn't fit, the game doesn't start. Use it for logic the mod can't do without.
- `voidvisuals.render.mixins.json` is **optional** (`defaultRequire: 0`), so a clash with Sodium or Iris turns one effect off instead of crashing.
- Prefer MixinExtras (`@ModifyReturnValue`, `@WrapOperation`) over `@Redirect`: several mods can then use the same place.
- Prefix added methods with `vv$` or `voidvisuals$`.
- Keep mixins thin: call into the module and let it decide.

| Mixin | Purpose |
|---|---|
| `ClientPlayerInteractionManagerMixin` | before and after every attack (Shieldbreaker, Auto Stun Slam), before every click on a block (Auto Anchor) |
| `UseDelayMixin` | shortens the wait between uses (Fast Crystal), tells new clicks from a held key (Auto Anchor) |
| `SpearAttackMixin` | turns a spear stab into a normal attack when a shield module wants it; stabs never reach `attackEntity` |
| `AutomationInputMixin` | presses movement keys (Attack Aura, Auto Miner, Base Hunter, Schematic Builder) |
| `BlockItemAccessor` | asks the game which block a click would place (Schematic Builder) |
| `FreecamInputMixin` | stops movement while the camera flies |
| `PlayerEspMixin`, `PlayerEspWorldMixin` | outlines, also in areas the game hasn't drawn |

## Acting for the player
**Movement.** Inject at the tail of `KeyboardInput.tick` and set *both* fields:
```java
this.playerInput = input; // forward, backward, left, right, jump, sneak, sprint
this.movementVector = new Vec2f(0f, input.forward() ? 1f : input.backward() ? -1f : 0f);
```
`playerInput` alone doesn't move the player; `movementVector` does.

**Turning.** `util/Aim.java` turns by at most 30 degrees per tick. Hit or dig only once `client.crosshairTarget` really is the target: vanilla reach and walls then apply by themselves.

**Order within a tick.** Key handling and the crosshair are updated before the end-of-tick hook where modules run. After turning, the new crosshair target is there on the *next* tick.

**Holding an item** (eating, shield, bow):
```java
client.interactionManager.interactItem(self, Hand.MAIN_HAND);
client.options.useKey.setPressed(true);   // or the game stops the item on the next tick
// later
client.options.useKey.setPressed(false);
client.interactionManager.stopUsingItem(self); // a drawn bow fires here
```

**Digging.** Hold `client.options.attackKey` with `setPressed(true)`. Calling `updateBlockBreakingProgress` yourself doesn't work, because the game cancels digging every tick the key isn't down. It needs a focused window and no open screen.

**Slots.** `getInventory().setSelectedSlot(i)` is enough before an attack or item use, which send the slot first. Before a raw packet such as `SWAP_ITEM_WITH_OFFHAND`, wait one tick so the server knows the slot.

**Always clean up.** Release keys in `onDisable`, on world change, on death and when a screen opens.

## Combat facts
- Attack charge: `getAttackCooldownProgress(0.5f) >= 1f` is a full hit.
- A crit needs falling, not on the ground, not in water, not climbing, and **no sprint**. A jump starts to fall after about 6 ticks, so jump that long before the charge is full.
- `target.isBlocking()` is true only 5 ticks after the shield goes up. A shield only covers the front, so compare the target's head yaw with the direction to you.
- An axe hit disables a shield. The server handles it at once, so a mace hit sent right after it lands.
- A mace smash needs a fall of more than 1.5 blocks: `MaceItem.shouldDealAdditionalDamage(self)`. Its bonus doesn't depend on attack charge. After one smash the fall is used up.
- A wind charge thrown at your own feet while jumping launches you high enough for a smash.
- Armor loses `max(1, damage / 4)` durability per hit, so full crits wear it down faster than quick weak hits.
- Projectiles: ender pearl speed 1.5, gravity 0.03 (slows down *before* moving each tick); full bow speed 3.0, gravity 0.05 (slows down *after* moving); drag 0.99. `AuraItems.launchPitch` simulates the flight and takes the flattest angle.
- Keep a shield up about 15 ticks after the shot: when the bow is let go, the arrow is still in the air.

## Webs, water and placing
- In a cobweb your fall is reset every tick, so there are no crits in one. Waiting for a crit there means waiting forever.
- Flowing water breaks cobwebs, at 5 ticks per block. It can't enter a pressure plate's block.
- With your eyes inside a web, every click lands on that web, on the side behind you. Looking at the opponent pours water behind you.
- To place something, find a face whose neighbor is the wanted block, check the line of sight past the opponent, turn, and click a tick later.
- Blocks that look at the player (observers, pistons, dispensers, barrels, wall items) use the server's head angle, which is a tick behind. Hold still for about 3 ticks before clicking those. Stairs and the like use the body angle and need no wait.
- Work out where to look from the middle of a block **and** a little beside it. Nobody stops exactly in the middle.
- Water plants need water at full level, and flowing water sets off observers: pour everything, wait about 40 ticks, then plant.
- A web also blocks hits aimed through it. Aim at a part of the opponent that no block covers.
- `clickSlot(..., slot, hotbar, SlotActionType.SWAP, self)` moves an item from the inventory (9–35) to the hotbar (0–8), ready at once.

## Items, armor and potions
- Other players' health, held items and armor are known to the client. Hunger is known only for yourself.
- Below 18 hunger, natural healing stops; at 6 or less you can't sprint.
- Food: `DataComponentTypes.FOOD`. Skip food whose `CONSUMABLE` has side effects (golden apples, rotten flesh).
- Potions: `DataComponentTypes.POTION_CONTENTS`, then `getEffects()`. Splash potions are quickest thrown straight down.
- Mending: `EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.REPAIR_WITH_XP)`. XP goes to a random damaged piece, so take off nearly whole ones first.
- Armor slots in the inventory screen are 5 (head) to 8 (feet), the main inventory 9–35, the hotbar 36–44. `clickSlot(..., SlotActionType.QUICK_MOVE, self)` puts armor on or takes it off.
- After a potion or an offhand swap, wait 10–15 ticks for the server's answer, or it's done twice.
- A cobweb placed into a water source replaces it. Click the floor *under* the water.
- Swap with the offhand: `clickSlot(handler.syncId, slot.id, 40, SlotActionType.SWAP, self)`. It works in any open container, but the server doesn't report offhand changes while one is open.

## Finding blocks
- Ask the section first: `ChunkSection.hasAny(predicate)` checks only its palette. Most sections are ruled out without looking at a single block.
- `scan/BlockScanner.java`: for showing blocks. Copies matching sections on the main thread, searches them on its own thread, caches per chunk and rescans on changes.
- `mine/BlockFinder.java`: for the single nearest block. Sorts sections by distance and stops as soon as no closer one is possible.
- Only chunks the server has sent can be searched. Servers with anti-X-ray send fake ores.
- Sus Chunk Finder scores signs of players (long kelp and vines, sideways deepslate, blocks that never generate) and adds them up.
- Prime Chunk Finder counts blocks that also generate naturally, so its amounts were measured: score untouched chunks around every structure and stay above the highest. When a chunk can't be judged without its neighbors, keep its old mark, or marks vanish as you leave.
- Wait for the chunks around a place before judging it, or half a room gets judged. Measure on many structures: a rule tuned without mansions called their chest rooms a base.

## Drawing through walls
- Draw in the `WorldRender` event through `WorldDraw`: `xrayLines()` and `xrayColor()` ignore depth. Draw fills before lines.
- Merge touching blocks into one shape (`scan/BlockMesh.java`): far fewer lines, and it looks better.
- Set a cap (40,000 blocks, nearest first) so choosing "stone" doesn't freeze the game.
- For text and items, use the HUD instead: `FrameState.VIEW_PROJ` turns a camera-relative position into a screen position (skip it when `w` isn't positive).
- Entity outlines miss players in chunk sections the game has never drawn. `PlayerEspWorldMixin` fixes that.

## Route finding and digging
`mine/MinePlanner.java` is A* over places to stand:
- Moves: one step sideways, optionally one up or down, or a drop of up to 3 through open air. Every place needs a floor, so it can never dig straight down.
- Cost: walking time plus digging time of each block in the way.
- The distance guess assumes *stone* on the way. With plain walking distance the search spreads in all directions and takes far too long.
- 1,500 places per tick, 40,000 at most, then the block is skipped.

Safety rules (`mine/Digging.java`):
- Never dig a block with water or lava beside or above it, also not through a stack of sand or gravel.
- Never stand beside lava or on magma. Never break blocks with contents.
- Put a tool away with fewer than 10 uses left.

Dig cells from the top down, so the lower ones are in view. Check every step again before taking it, because the world changes.

## Fighting mobs
`mine/MobGuard.java`:
- `Monster` covers hostile mobs. Neutral ones (`Angerable`) count only while `isAttacking()`, endermen while `isAngry()`.
- Creepers light up at 3 blocks and go out again at 7. Wait with a charged weapon, hit, back away until the fuse is out, repeat.
- Walk up to archers; let melee mobs come to you.
- Leave a mob alone after 6 seconds without a hit: it may be behind a fence.
- `self.getRecentDamageSource()` tells whether a mob did the damage, even unseen.

## Disconnecting and reconnecting
- `client.disconnect(Text)` leaves properly. Queue it with `client.send(...)`, never in the middle of a tick.
- Being kicked or losing the connection opens `DisconnectedScreen`; leaving on purpose doesn't. Auto Reconnect uses exactly that difference.
- Count client ticks for waiting. `Thread.sleep` freezes the game.

## Testing in the real game
A build that compiles proves little. Every module here was tested with a local server:
1. Run a vanilla 1.21.11 server with `online-mode=false`, a flat world and a named pipe as its console, so scripts can send commands.
2. Start one or two clients: `./gradlew runClient --args="--username Alice --quickPlayMultiplayer 127.0.0.1:25599"`. The second needs its own `--gameDir`, with **no spaces** in the path.
3. Without a monitor, use `Xvfb` for the screen and `xdotool` for keys and mouse.
4. Set up each case with commands (`/tp`, `/item replace`, `/damage`, `/effect`, `/summon`), and read results from the server with `/data get entity`. The server's view is the one that counts.
5. Take screenshots for everything drawn.

Tips:
- Saved configs with a hotkey switch between test setups without the menu.
- Give the victim 400 health (`/attribute Bob max_health base set 400`), or it dies before the later checks.
- Turn natural healing off when measuring damage.
- Test what should **not** happen too: friends, walls, lakes, calm endermen.
- Clear the test area before the next test. `/fill` fails in unloaded chunks.

## Bugs worth remembering
| Symptom | Cause | Lesson |
|---|---|---|
| Stood still in cobwebs | waited for a crit, which webs prevent | every wait needs a way out |
| Ran into its own web | the web was aimed at someone flying off | web only those on the ground, walk around webs |
| Backing away did nothing | only "forward" was put into `movementVector` | check movement by position, not by code |
| Crash when the miner ran out of blocks | `setEnabled(false)` clears fields, and the same tick went on | after anything that can stop the module, return |
| The arrow still hit | the shield went down as soon as the bow was let go | think of things still in flight |
| Mace swung every tick | no memory of the smash already made | remember one-time actions |
| Apple eaten right after a healing potion | the server's answer hadn't arrived | wait before judging again |
| Shield sometimes not noticed | not confirmed; maybe "using an item" arrives before the item | still open, see [[Known Issues]] |
| Searched for the same spot forever | the plan was for the block's middle, the player stood beside it | step to the middle, and count every failed try |
| Drowned in its own kelp farm | it stood inside the tank while pouring | never stand where the plan has water |
| A preview vanished with the module off | the event bus skips listeners of disabled modules | listen from a class of its own |
| Outline missing in caves | the game skips entities in undrawn sections | test far away and enclosed |

## House rules
- Anything that sees through walls or plays by itself is **off by default**, listed under Fair play in the README, and says that servers may ban it. Attack Aura, Auto Stun Slam, Auto Miner, Base Hunter, Schematic Builder, Fast Crystal, Auto Anchor and Auto Totem also show a warning when they turn on.
- Nothing hides from anti-cheats or staff. Use these modules on your own server or with people who agreed.
- Normal reach, normal digging speed, normal item times.
- Meteor Client is GPL: look at what a feature does, but never copy its code.
- Write down in [[Known Issues]] what wasn't tested.

## Where things are
| Module | Files |
|---|---|
| Freecam | `module/impl/utility/Freecam.java` |
| Auto Reconnect | `module/impl/utility/AutoReconnect.java` |
| Storage ESP, Block ESP, Geode Finder | `module/impl/utility/`, `scan/`, `geode/` |
| Sus Chunk Finder, Prime Chunk Finder | `module/impl/utility/`; the scanning and drawing they share is `ChunkFinder.java` |
| Player ESP, Tracers, Nametags | `module/impl/visuals/PlayerEsp.java`, `Tracers.java`, `Nametags.java` |
| Shieldbreaker, Auto Stun Slam, Auto Totem, Fast Crystal, Auto Anchor | `module/impl/pvp/` |
| Attack Aura | `module/impl/pvp/AttackAura.java`, `AuraItems.java`, `AuraCare.java`, `AuraDrain.java`, `AuraWater.java`, `AuraWebs.java`, `AuraPlace.java`, `AuraBag.java` |
| Auto Miner | `module/impl/utility/AutoMiner.java`, `mine/` |
| Base Hunter | `module/impl/utility/BaseHunter.java`, `BaseDetector.java`, `BaseInspector.java`, `GriefCheck.java`, `mine/`; its AI is `ai/BaseAi.java` and `ai/BlockKinds.java`, trained by `void-visuals/tools/base-ai/train.py` |
| Schematic Builder | `module/impl/utility/SchematicBuilder.java`, `schematic/`; the link to Litematica is `schematic/LitematicaLink.java` |

## Not built yet
Attack Aura modes Pot, NethPot, Spear Mace, Cart and Mole (how Mole is played still has to be explained).

## Smooth 3D models
- Build a `Mesh` once with `MeshBuilder` (`loft`, `tube`, `ball`, `sheet`, `grid`) and draw it with `Brush.mesh(mesh, palette, warp)`. A warp bends cloth while it is drawn.
- Try shapes in a plain Java program that draws the mesh to a PNG: seconds per try instead of a game start.
- Only see-through layers need `RenderSetup.translucent()`. It sorts every quad by distance each frame, which is expensive for big solid models.

## Grouping modules
- Pass the parts to a parent with `addPart` (see `PvpOverlay`) and list the parent after its parts in `Modules.all()`.
- Use `isEnabled()` in render and tick code, `isSwitchedOn()` for switches and saving, and `turnOn()` when code turns a part on.
- Lists in the menu use `ModuleManager.listed()`; saving and ticking use `all()`.
