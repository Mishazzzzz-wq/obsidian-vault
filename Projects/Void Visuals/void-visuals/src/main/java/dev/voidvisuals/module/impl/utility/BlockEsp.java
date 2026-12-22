package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.scan.BlockMesh;
import dev.voidvisuals.scan.BlockScanner;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.registry.Registries;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shows chosen blocks through walls, each in its own color. Scanning runs on a background thread (see
 * {@link BlockScanner}); a block's kind there is its registry number, so colors can change without a rescan.
 *
 * <p>Off by default: this is an X-ray, which many servers ban.
 */
public final class BlockEsp extends Module {
    private static final String LINES = "Lines";
    private static final String FILL = "Fill";
    private static final String BOTH = "Both";
    private static final float LINE_WIDTH = 2f;
    private static final float TRACER_WIDTH = 1.5f;
    /** Tracers start this far in front of the camera and are cut at the second distance, so none passes behind it. */
    private static final double TRACER_START = 2;
    private static final double TRACER_CUT = 0.5;

    /** Compares by the set of blocks, so only adding or removing one starts the scan over. */
    private record Wanted(Set<Block> blocks) implements BlockScanner.Filter {
        @Override
        public int kind(BlockState state) {
            Block b = state.getBlock();
            return blocks.contains(b) ? Registries.BLOCK.getRawId(b) : -1;
        }
    }

    public final BlockScanner scanner = new BlockScanner("VV Block Scan", new BlockMesh.Rules() {
        @Override
        public boolean joins(int a, int b) {
            return a == b;
        }

        @Override
        public boolean groups() {
            return true;
        }
    });

    private final BlockListSetting blocks = addSetting(new BlockListSetting("Blocks", "Pick the blocks to show and their colors",
            List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.ANCIENT_DEBRIS, Blocks.SPAWNER)));
    private final ModeSetting shape = addSetting(new ModeSetting("Shape", "How blocks are marked", BOTH, List.of(LINES, FILL, BOTH)));
    private final NumberSetting fillOpacity = addSetting(new NumberSetting("Fill Opacity", "How solid the fill is", 20, 5, 100, 5)
            .suffix("%").visibleWhen(this::fills));
    private final BooleanSetting tracers = addSetting(new BooleanSetting("Tracers", "Lines from your crosshair to each group of blocks", false));
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to look, in blocks (only loaded chunks)", 64, 16, 128, 16).suffix(" blocks"));

    /** Copy of the block list the current filter was made from. */
    private Map<Block, Integer> filterSource;
    private Wanted filter;

    public BlockEsp() {
        super("Block ESP", "Shows chosen blocks through walls (X-ray: many servers ban this)", Category.UTILITY, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    private boolean fills() {
        return !shape.get().equals(LINES);
    }

    @Override
    public void onTick() {
        Map<Block, Integer> chosen = blocks.get();
        if (chosen.isEmpty()) {
            scanner.reset();
            return;
        }
        if (chosen != filterSource) {
            filterSource = chosen;
            filter = new Wanted(Set.copyOf(chosen.keySet()));
        }
        scanner.tick(MinecraftClient.getInstance(), range.get().intValue(), filter);
    }

    @Override
    protected void onDisable() {
        scanner.reset();
    }

    /** The color of a kind, or 0 for a block that was just removed from the list. */
    private int color(int kind) {
        return blocks.get().getOrDefault(Registries.BLOCK.get(kind), 0);
    }

    private void render(WorldDraw d) {
        BlockMesh m = scanner.mesh();
        if (m.isEmpty()) {
            return;
        }
        // Fills first: the lines are a different layer, and asking for it may flush this one.
        if (fills()) {
            drawFaces(d, m);
        }
        boolean edges = !shape.get().equals(FILL);
        if (edges || tracers.get()) {
            VertexConsumer lines = d.xrayLines();
            if (edges) {
                drawEdges(d, lines, m);
            }
            if (tracers.get()) {
                drawTracers(d, lines, m);
            }
        }
    }

    private void drawFaces(WorldDraw d, BlockMesh m) {
        VertexConsumer vc = d.xrayColor();
        float opacity = (float) (fillOpacity.get() / 100);
        float[] q = m.quads;
        int last = -1;
        int c = 0;
        for (int i = 0, n = m.quadKinds.length; i < n; i++) {
            if (m.quadKinds[i] != last) {
                last = m.quadKinds[i];
                c = ColorUtil.fade(color(last), opacity);
            }
            for (int o = i * 12, end = o + 12; o < end; o += 3) {
                d.vertex(vc, m.originX + q[o], m.originY + q[o + 1], m.originZ + q[o + 2], c);
            }
        }
    }

    private void drawEdges(WorldDraw d, VertexConsumer vc, BlockMesh m) {
        float[] l = m.lines;
        int last = -1;
        int c = 0;
        for (int i = 0, n = m.lineKinds.length; i < n; i++) {
            if (m.lineKinds[i] != last) {
                last = m.lineKinds[i];
                c = color(last);
            }
            int o = i * 6;
            d.line(vc, m.originX + l[o], m.originY + l[o + 1], m.originZ + l[o + 2],
                    m.originX + l[o + 3], m.originY + l[o + 4], m.originZ + l[o + 5], c, LINE_WIDTH);
        }
    }

    private void drawTracers(WorldDraw d, VertexConsumer vc, BlockMesh m) {
        Vector3f look = FrameState.UP.cross(FrameState.RIGHT, new Vector3f());
        double sx = d.cameraX() + look.x * TRACER_START;
        double sy = d.cameraY() + look.y * TRACER_START;
        double sz = d.cameraZ() + look.z * TRACER_START;
        for (int i = 0; i < m.groupKinds.length; i++) {
            double dx = m.originX + m.groups[i * 3] - sx;
            double dy = m.originY + m.groups[i * 3 + 1] - sy;
            double dz = m.originZ + m.groups[i * 3 + 2] - sz;
            // How far the end is in front of the camera; one behind it is cut where it leaves the view.
            double depth = TRACER_START + dx * look.x + dy * look.y + dz * look.z;
            double t = depth >= TRACER_CUT ? 1 : (TRACER_START - TRACER_CUT) / (TRACER_START - depth);
            d.line(vc, sx, sy, sz, sx + dx * t, sy + dy * t, sz + dz * t, color(m.groupKinds[i]), TRACER_WIDTH);
        }
    }
}
