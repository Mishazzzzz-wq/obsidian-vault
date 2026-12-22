package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.geode.GeodeFilter;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.scan.BlockMesh;
import dev.voidvisuals.scan.BlockScanner;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;

import java.util.List;

/**
 * Highlights amethyst geodes (budding amethyst, amethyst blocks, buds and clusters, and optionally
 * calcite and smooth basalt) with a glowing outline or fill that shows through terrain.
 *
 * <p>Off by default. Seeing blocks through terrain is an X-ray: many servers forbid it, so check a
 * server's rules before turning it on there. Scanning runs on a background thread with a per-chunk
 * cache (see {@link BlockScanner}); the render thread only draws the finished mesh.
 */
public final class GeodeFinder extends Module {
    private static final String OUTLINE = "Outline";
    private static final String FILLED = "Filled";
    /** Brightness per kind: budding amethyst, amethyst, buds, calcite, smooth basalt. */
    private static final float[] KIND_ALPHA = {1f, 0.8f, 0.9f, 0.4f, 0.28f};
    private static final float[] KIND_WIDTH = {3f, 2f, 1.5f, 1.5f, 1.5f};

    public final BlockScanner scanner = new BlockScanner("VV Geode Scan", GeodeFilter.RULES);
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to look, in blocks", 64, 16, 128, 16).suffix(" blocks"));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Highlight color", 0xFFFF4FD8));
    private final ModeSetting style = addSetting(new ModeSetting("Style", "Outline: glowing edges · Filled: tinted blocks",
            OUTLINE, List.of(OUTLINE, FILLED)));
    private final BooleanSetting calcite = addSetting(new BooleanSetting("Calcite", "Also show the geode's calcite layer", false));
    private final BooleanSetting basalt = addSetting(new BooleanSetting("Smooth Basalt", "Also show the geode's outer smooth basalt layer", false));

    public GeodeFinder() {
        super("Geode Finder", "Shows amethyst geodes through terrain (X-ray: check server rules)", Category.UTILITY, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    @Override
    public void onTick() {
        scanner.tick(MinecraftClient.getInstance(), range.get().intValue(),
                new GeodeFilter(calcite.get(), basalt.get()));
    }

    @Override
    protected void onDisable() {
        scanner.reset();
    }

    private void render(WorldDraw d) {
        BlockMesh m = scanner.mesh();
        if (m.isEmpty()) {
            return;
        }
        int base = color.get();
        float t = UiClock.nowSeconds();
        float pulse = 0.82f + 0.18f * (float) Math.sin(t * 2.2f);
        boolean filled = FILLED.equals(style.get());
        // Faces: a soft glow in outline mode, the main look in filled mode.
        VertexConsumer fill = d.xrayColor();
        float fillAlpha = filled ? 0.38f : 0.09f;
        float[] q = m.quads;
        for (int i = 0, n = m.quadKinds.length; i < n; i++) {
            int c = ColorUtil.fade(base, KIND_ALPHA[m.quadKinds[i]] * fillAlpha * pulse);
            int o = i * 12;
            d.vertex(fill, m.originX + q[o], m.originY + q[o + 1], m.originZ + q[o + 2], c);
            d.vertex(fill, m.originX + q[o + 3], m.originY + q[o + 4], m.originZ + q[o + 5], c);
            d.vertex(fill, m.originX + q[o + 6], m.originY + q[o + 7], m.originZ + q[o + 8], c);
            d.vertex(fill, m.originX + q[o + 9], m.originY + q[o + 10], m.originZ + q[o + 11], c);
        }
        if (filled) {
            return;
        }
        VertexConsumer lines = d.xrayLines();
        float[] l = m.lines;
        for (int i = 0, n = m.lineKinds.length; i < n; i++) {
            int kind = m.lineKinds[i];
            int c = ColorUtil.fade(base, KIND_ALPHA[kind] * pulse);
            int o = i * 6;
            d.line(lines, m.originX + l[o], m.originY + l[o + 1], m.originZ + l[o + 2],
                    m.originX + l[o + 3], m.originY + l[o + 4], m.originZ + l[o + 5], c, KIND_WIDTH[kind]);
        }
    }
}
