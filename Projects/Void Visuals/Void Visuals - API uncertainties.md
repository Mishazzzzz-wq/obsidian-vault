---
tags: [void-visuals, minecraft-mod, api]
---

# Void Visuals - API uncertainties (1.21.11)

Everything below was checked against the decompiled 1.21.11 client, using Yarn `1.21.11+build.6`,
Fabric API `0.141.7+1.21.11` and Loader `0.20.1`. Every mixin applies and every shader compiles in the
dev client, with no Sodium or Iris installed.

These are the places most likely to break on another Yarn build, a hotfix, or alongside other mods.
**Risk** is how likely that is.

## Rendering API (new in 1.21.9 to 1.21.11)

| Area | What we rely on | Risk |
|---|---|---|
| Render layers | `RenderLayer.of(String, RenderSetup)` and `RenderSetup.builder(pipeline)…build()`; vanilla layers in `RenderLayers` | Medium: Yarn names for this API are new and still moving. |
| Pipelines | `RenderPipeline.builder(...)`: `withBlend`, `withDepthBias`, `withUniform(name, UniformType.UNIFORM_BUFFER)`, `withSampler`; `RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET` with `core/screenquad` | Medium |
| GPU objects | `GpuDevice.createTexture(label, usage, format, w, h, layers, mips)`, `createBuffer`, `CommandEncoder.createRenderPass`, `writeToBuffer`, `RenderSystem.getSamplerCache()` | Medium: signatures changed several times across 1.21.x. |
| Uniform layout | One std140 block `VVPost` (2 × mat4, 8 × vec4, 4 + 4 ring vec4s = 384 bytes) shared by every post shader | Low: our own layout; it must match `include/vvpost.glsl`. |
| World render event | `WorldRenderEvents.END_MAIN` fires before the main pass's final `immediate.draw()`, so geometry we add to `ctx.consumers()` is flushed by vanilla | Medium: Fabric reworked these events in 1.21.9. |
| Post-effect anchors | The world stage runs before the **only** `clearDepthTexture` call in `GameRenderer.renderWorld`. The GUI stages run around `fogRenderer.rotate()` and `guiRenderer.render(...)` in `GameRenderer.render` | Medium: a second depth clear in `renderWorld` would need an `ordinal`. |
| Entity rendering | Command queue: the 10-argument `submitModel`, the default 8-argument version, and `submitModelPart` overloads. Blended layers are drawn after opaque ones, back to front, and `setAngles(state)` runs before each model draw | Medium |

## Hooked methods (mixin targets)

| Target | Assumption |
|---|---|
| `WorldRenderer.render(...)` | 10 parameters. `basicProjectionMatrix` is the projection actually used (with bobbing). `renderClouds(FrameGraphBuilder, CloudRenderMode, Vec3d, long, float, int color, float height)` is called inside it. |
| `SkyRendering` | Methods `renderTopSky(int)`, `renderGlowingSky`, `renderStars`, `renderSun`, `renderMoon` and `updateRenderState(ClientWorld, float, Camera, SkyRenderState)`. `SkyRenderState` fields `sunAngle`, `starAngle`, `rainGradient`, `starBrightness`, `skyColor`. |
| `FogRenderer` | The public `applyFog(Camera, int, RenderTickCounter, float, ClientWorld)` calls the private `applyFog(ByteBuffer, int, Vector4f, 6 floats)`. The returned `Vector4f` is also the clear color. |
| Environment attributes | Sky, fog and light colors come from `EnvironmentAttributeInterpolator`. It computes values lazily on the first `get()` after each tick, which happens during rendering, so the render-scoped time and weather overrides reach them. If Mojang moves that computation into the tick, Time and Weather Changer would need a hook on the interpolator instead. |
| `World.getTimeOfDay()` / `getRainGradient` / `getThunderGradient` | `ClientWorld` doesn't override them. |
| `WeatherRendering` | Private `getPrecipitationAt(World, BlockPos)`. `renderPieces` builds vertex color with `ColorHelper.getWhite(float)`. `addParticlesAndSound(...)` runs during the client tick. |
| `HeldItemRenderer.renderFirstPersonItem` | The first `matrices.push()` (ordinal 0) comes before any per-item transform. `equipProgress` is float parameter ordinal 3. |
| `HeldItemRenderer.renderItem(LivingEntity, ItemStack, ItemDisplayContext, MatrixStack, OrderedRenderCommandQueue, int)` | Has no early return that skips a `RETURN` injection. |
| `PlayerEntityRenderer.renderArm` (private) | Submits the arm through the 6-argument `submitModelPart` with `RenderLayers.entityTranslucent(skin)`. |
| `LivingEntityRenderer.render` / `updateRenderState` | Erased descriptors `(LivingEntityRenderState, MatrixStack, OrderedRenderCommandQueue, CameraRenderState)` and `(LivingEntity, LivingEntityRenderState, float)`. `getTexture(S)` and field `model`. |
| `LivingEntity.getHandSwingDuration()` (private) | Affects only the animation; `swingHand` sends `HandSwingC2SPacket` unconditionally. |
| `OverlayTexture.texture` (private field) | Rows 0 to 7 of the 16×16 image are the hurt tint (vanilla `0xB3FF0000`). `NativeImageBackedTexture.upload()` re-uploads it. |
| `InGameHud.renderCrosshair` (private) | The first `drawGuiTexture` call is the crosshair sprite. Vanilla's visibility checks come before it. |
| `InGameOverlayRenderer` | `renderFireOverlay` has one `MatrixStack.translate(FFF)` and four `color(FFFF)` calls. `renderUnderwaterOverlay(MinecraftClient, MatrixStack, VertexConsumerProvider)` is private static. `renderFloatingItem` scales once. |
| `ClientPlayNetworkHandler` | `onEntityStatus` status **35** is a totem pop. `ExplosionS2CPacket` record accessors are `center()` and `radius()`. The explosion packet arrives **before** the entity-removal packet, so the crystal or cart is still in the world when we classify the source. `NetworkThreadUtils.forceMainThread` re-runs the handler on the main thread, so HEAD hooks check `isOnThread()`. |
| `ClientPlayerInteractionManager.attackEntity(PlayerEntity, Entity)` | Called once per attack. Read only. |
| `EndCrystalEntityRenderer.render` | Calls `matrixStack.scale(2,2,2)` first, then the 8-argument `submitModel`. |
| `EndCrystalEntityModel.setAngles` | The first float local is the spin angle (`age * 3`). It calls `EndCrystalEntityRenderer.getYOffset(float)` for the bob. |
| `TntMinecartEntity.tick` | Fuse smoke goes through `World.addParticleClient`. The client learns `fuseTicks` from entity status 10. |
| `ParticleManager.addParticle(ParticleEffect, 6 doubles)` | Returns the `Particle` or null. Explosion block particles are scheduled later and still pass through it. `TotemParticle` extends `BillboardParticle` with public `setColor(r, g, b)`. |

## Third-party mods

| Mod | Assumption | Risk |
|---|---|---|
| Sodium (1.21.11 builds) | Doesn't overwrite the vanilla methods above. It replaces terrain and, in some versions, the cloud renderer, but our cloud hook is on the `WorldRenderer.renderClouds` **call**, so cloud color and height still apply if Sodium keeps calling it. | Low to medium |
| Iris | `net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse()`, called by reflection. With a pack active we step aside (see the README). | Low |
| Mods with other mixins on the same methods | We use `@WrapOperation`, `@ModifyExpressionValue` and `@Inject`, which chain with other mods. `@ModifyVariable` on the crystal spin and `@ModifyArg` on the fire overlay could clash with another mod's `@Redirect` on the same call. | Low |

## Verified in the dev client

- All 22 mixins apply, with `defaultRequire = 1`, so any missed target would fail at startup.
- These shaders compile and run: sky, threshold, blur, grade, fog blur, sky composite, ripple,
  world glow, chams fill and outline, glass, and the rounded-rect UI.
- Seen working in game:
  - the custom sky with stars and aurora;
  - Vibrant grading and fog blur;
  - glass hands and hand chams;
  - the custom crosshair, world cubes and fireflies;
  - the TNT-cart fuse timer and explosion;
  - the menu and its pages;
  - Diamond SMP Pack apply and undo, which restores exact values.

Back to [[Void Visuals]].

## Studio update (2026-12-14)
- **Armor Studio**: Tint / Glass / Glow / Rainbow / Hidden, color, strength, opacity, shine. Own armor only.
- **Item Studio**: same styles for own held items (first + third person).
- **Lightning Sky**: purple (or custom) bolts at night, frequency/size/brightness.
- 27 modules total. Visual only, local only.

## Studio update 2
- Armor Studio: Color Mode Single / Per Piece (helmet, chest, legs, boots) / Per Material (leather, chainmail, copper, iron, gold, diamond, turtle, netherite). Paint layer. Hide each piece. Trim color + glow.
- Netherite looks: Molten, Gilded, Ancient, Void, Frost, Blood, Emerald, Obsidian, Rainbow, Custom. Finish, strength, paint, pulse + speed, shine.
- Elytra: Original / Same as Armor / Tint / Glass / Glow / Rainbow / Hidden, own color, opacity, shine.
- Item Studio: color per tool (sword, axe, pickaxe, shovel, hoe, spear, mace, trident, bow, crossbow, blocks, other). Tools-only toggle. Netherite tools match the netherite armor look.

## Glow update
- Armor Studio: Netherite Glow (off by default) + Netherite Glow Strength. Works with any netherite look.
- Item Studio: Netherite Tools Brighten (0 = off), Netherite Tools Glow (off by default) + strength.
