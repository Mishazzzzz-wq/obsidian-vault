package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Outlines chests, shulker boxes, barrels and other containers through terrain.
 *
 * <p>Off by default. Seeing blocks through terrain is an X-ray, which many servers forbid. Containers are
 * block entities, which every loaded chunk already lists, so finding them needs no block scan: the lists
 * are read twice a second. It only knows what the server sent, so it can't show what a container holds.
 */
public final class StorageEsp extends Module {
    private static final String OUTLINE = "Outline";
    private static final String FILLED = "Filled";
    private static final int REFRESH_TICKS = 10;
    private static final float LINE_WIDTH = 2f;

    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to look, in blocks", 128, 16, 256, 16).suffix(" blocks"));
    private final ModeSetting style = addSetting(new ModeSetting("Style", "Outline: edges with a faint fill · Filled: tinted boxes",
            OUTLINE, List.of(OUTLINE, FILLED)));

    private final Kind chests = new Kind("Chests", "Chests, including copper ones", 0xFFFFA500);
    private final Kind trapped = new Kind("Trapped Chests", "Trapped chests", 0xFFFF4040);
    private final Kind ender = new Kind("Ender Chests", "Ender chests", 0xFF9B4DFF);
    private final Kind shulkers = new Kind("Shulker Boxes", "Shulker boxes of every color", 0xFFFF5FD2);
    private final Kind barrels = new Kind("Barrels", "Barrels", 0xFFC98A4B);
    private final Kind other = new Kind("Other Containers", "Hoppers, droppers, dispensers, crafters, furnaces and brewing stands", 0xFF9AA4B2);

    private List<Found> found = List.of();
    private ClientWorld foundIn;
    private int untilRefresh;

    public StorageEsp() {
        super("Storage ESP", "Shows chests and other containers through terrain (X-ray: check server rules)", Category.UTILITY, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    /** One group of containers with its own switch and color. */
    private final class Kind {
        final BooleanSetting show;
        final ColorSetting color;

        Kind(String name, String description, int argb) {
            show = addSetting(new BooleanSetting(name, description, true));
            color = addSetting(new ColorSetting(name + " Color", "Highlight color", argb));
            color.visibleWhen(show::get);
        }
    }

    private record Found(Box box, Kind kind) {
    }

    @Override
    protected void onEnable() {
        untilRefresh = 0;
    }

    @Override
    protected void onDisable() {
        found = List.of();
        foundIn = null;
    }

    @Override
    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == foundIn && --untilRefresh > 0) {
            return;
        }
        untilRefresh = REFRESH_TICKS;
        foundIn = mc.world;
        found = find(mc.world, mc.player.getBlockPos(), range.get().intValue());
    }

    private List<Found> find(ClientWorld world, BlockPos center, int blocks) {
        List<Found> out = new ArrayList<>();
        double maxSq = (double) blocks * blocks;
        for (int cx = center.getX() - blocks >> 4; cx <= center.getX() + blocks >> 4; cx++) {
            for (int cz = center.getZ() - blocks >> 4; cz <= center.getZ() + blocks >> 4; cz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    Kind kind = kindOf(entity);
                    if (kind == null || !kind.show.get() || entity.getPos().getSquaredDistance(center) > maxSq) {
                        continue;
                    }
                    Box box = boxOf(world, entity);
                    if (box != null) {
                        out.add(new Found(box, kind));
                    }
                }
            }
        }
        return out;
    }

    private Kind kindOf(BlockEntity entity) {
        if (entity instanceof TrappedChestBlockEntity) {
            return trapped; // Before chests: it is a subclass.
        }
        if (entity instanceof ChestBlockEntity) {
            return chests;
        }
        if (entity instanceof EnderChestBlockEntity) {
            return ender;
        }
        if (entity instanceof ShulkerBoxBlockEntity) {
            return shulkers;
        }
        if (entity instanceof BarrelBlockEntity) {
            return barrels;
        }
        return entity instanceof LockableContainerBlockEntity ? other : null;
    }

    /** The block's own outline as one box. A double chest is one box, drawn by its left half; its right half gives null. */
    private static Box boxOf(ClientWorld world, BlockEntity entity) {
        BlockPos pos = entity.getPos();
        BlockState state = entity.getCachedState();
        VoxelShape shape = state.getOutlineShape(world, pos);
        Box box = (shape.isEmpty() ? new Box(0, 0, 0, 1, 1, 1) : shape.getBoundingBox()).offset(pos);
        if (state.contains(ChestBlock.CHEST_TYPE) && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
            BlockPos otherPos = pos.offset(ChestBlock.getFacing(state));
            BlockState otherState = world.getBlockState(otherPos);
            if (otherState.isOf(state.getBlock())) {
                if (state.get(ChestBlock.CHEST_TYPE) == ChestType.RIGHT) {
                    return null;
                }
                return box.union(otherState.getOutlineShape(world, otherPos).getBoundingBox().offset(otherPos));
            }
        }
        return box;
    }

    private void render(WorldDraw d) {
        if (found.isEmpty() || foundIn != MinecraftClient.getInstance().world) {
            return;
        }
        boolean filled = FILLED.equals(style.get());
        VertexConsumer fill = d.xrayColor();
        for (Found f : found) {
            drawFaces(d, fill, f.box, ColorUtil.fade(f.kind.color.resolved(), filled ? 0.38f : 0.09f));
        }
        if (filled) {
            return;
        }
        VertexConsumer lines = d.xrayLines();
        for (Found f : found) {
            drawEdges(d, lines, f.box, f.kind.color.resolved());
        }
    }

    private static void drawFaces(WorldDraw d, VertexConsumer v, Box b, int c) {
        quad(d, v, c, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.minX, b.minY, b.maxZ);
        quad(d, v, c, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ);
        quad(d, v, c, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.minY, b.minZ);
        quad(d, v, c, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ);
        quad(d, v, c, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.minX, b.maxY, b.minZ);
        quad(d, v, c, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ);
    }

    private static void quad(WorldDraw d, VertexConsumer v, int c, double x0, double y0, double z0, double x1, double y1, double z1,
                             double x2, double y2, double z2, double x3, double y3, double z3) {
        d.vertex(v, x0, y0, z0, c);
        d.vertex(v, x1, y1, z1, c);
        d.vertex(v, x2, y2, z2, c);
        d.vertex(v, x3, y3, z3, c);
    }

    /** The twelve edges: four along each axis. */
    private static void drawEdges(WorldDraw d, VertexConsumer v, Box b, int c) {
        for (int i = 0; i < 4; i++) {
            double x = (i & 1) == 0 ? b.minX : b.maxX;
            double y = (i & 1) == 0 ? b.minY : b.maxY;
            double y2 = (i & 2) == 0 ? b.minY : b.maxY;
            double z = (i & 2) == 0 ? b.minZ : b.maxZ;
            d.line(v, b.minX, y, z, b.maxX, y, z, c, LINE_WIDTH);
            d.line(v, x, b.minY, z, x, b.maxY, z, c, LINE_WIDTH);
            d.line(v, x, y2, b.minZ, x, y2, b.maxZ, c, LINE_WIDTH);
        }
    }
}
