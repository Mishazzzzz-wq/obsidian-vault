package dev.voidvisuals.schematic;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.render.world.WorldDraw;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Shows what is still to be built as see-through blocks in their map color, and red where something is in the way. */
public final class BuildPreview {
    private static final int RANGE = 48;
    private static final int MAX = 3000;
    private static final int EVERY = 10;
    private static final int BLOCKED = 0x90FF3B30;
    private static final int FRAME = 0xFFE8B84A;

    private record Ghost(Box box, int color) {
    }

    private List<Ghost> ghosts = List.of();
    private Blueprint shown;
    private int wait;

    private BuildPreview() {
    }

    /**
     * Shows a schematic from now on, also while the builder is off: you place it first. That works because this class
     * subscribes itself; the event bus skips what a module that is off subscribed.
     */
    public static void show(Supplier<Blueprint> placed) {
        BuildPreview preview = new BuildPreview();
        VoidVisuals.events().subscribe(Events.Tick.class, e -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                preview.tick(client, placed.get());
            }
        });
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> preview.draw(e.draw));
    }

    private void tick(MinecraftClient client, Blueprint plan) {
        if (plan == shown && --wait > 0) {
            return;
        }
        shown = plan;
        wait = EVERY;
        if (plan == null) {
            ghosts = List.of();
            return;
        }
        List<Ghost> next = new ArrayList<>();
        BlockPos eye = client.player.getBlockPos();
        for (BlockPos pos : plan.order) {
            if (next.size() >= MAX) {
                break;
            }
            if (!pos.isWithinDistance(eye, RANGE) || isInside(plan, pos)) {
                continue;
            }
            BlockState wanted = plan.at(pos);
            Placing.Status status = Placing.status(client.world, pos, wanted);
            if (status != Placing.Status.DONE) {
                var shape = wanted.getOutlineShape(client.world, pos);
                Box box = (shape.isEmpty() ? new Box(0, 0, 0, 1, 1, 1) : shape.getBoundingBox()).offset(pos);
                next.add(status == Placing.Status.BLOCKED ? new Ghost(box.expand(0.01), BLOCKED)
                        : new Ghost(box.contract(0.03), 0x70000000 | wanted.getMapColor(client.world, pos).color));
            }
        }
        ghosts = next;
    }

    /** Hidden by the blocks around it. */
    private static boolean isInside(Blueprint plan, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockState beside = plan.at(pos.offset(side));
            if (beside == null || !beside.isOpaqueFullCube()) {
                return false;
            }
        }
        return true;
    }

    private void draw(WorldDraw d) {
        if (shown == null) {
            return;
        }
        VertexConsumer faces = d.color();
        for (Ghost g : ghosts) {
            d.boxFaces(faces, g.box, g.color);
        }
        d.boxLines(d.lines(), Box.enclosing(shown.min, shown.max).expand(0.02), FRAME, 2f);
    }
}
