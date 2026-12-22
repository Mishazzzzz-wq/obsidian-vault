package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Util;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Flies Freecam to a possible base and saves a picture of it. Your player stays where it is. */
final class BaseInspector {
    /** Ticks for the game to draw the place, at least and at most. */
    private static final int MIN_LOOK = 30;
    private static final int MAX_LOOK = 120;
    /** Blocks around the middle of the place where the camera may go, and how far it looks. */
    private static final int AROUND = 7;
    private static final int SIGHT = 16;
    private static final int THINGS = 24;

    private record View(Vec3d eye, Vec3d at) {
    }

    private BaseDetector.Place place;
    private boolean flying;
    private int looked;
    private String picture;

    boolean isBusy() {
        return place != null;
    }

    /** Whether the camera is away from the player right now. */
    boolean isFlying() {
        return flying;
    }

    BaseDetector.Place place() {
        return place;
    }

    void start(MinecraftClient client, ClientPlayerEntity self, BaseDetector.Place place) {
        this.place = place;
        looked = 0;
        picture = null;
        Modules.FREECAM.setEnabled(true);
        flying = Freecam.active;
        if (flying) {
            View view = view(client.world, self, place);
            Modules.FREECAM.moveTo(view.eye, view.at);
            // No names, chat or coordinates in the picture. Freecam brings the HUD back.
            client.options.hudHidden = true;
        }
    }

    /** One tick. Returns whether the look is over, with or without a {@link #picture()}. */
    boolean tick(MinecraftClient client) {
        if (!flying) {
            return true; // Freecam couldn't start.
        }
        looked++;
        if (!Freecam.active) {
            flying = false; // Turned off by hand.
            return true;
        }
        if (looked >= MIN_LOOK && client.worldRenderer.isTerrainRenderComplete() || looked >= MAX_LOOK) {
            shoot(client);
            land();
            return true;
        }
        return false;
    }

    void cancel() {
        land();
        place = null;
    }

    private void land() {
        if (flying) {
            flying = false;
            Modules.FREECAM.setEnabled(false);
        }
    }

    private void shoot(MinecraftClient client) {
        BlockPos at = place.middle();
        picture = "base_" + at.getX() + "_" + at.getY() + "_" + at.getZ() + ".png";
        Path file = client.runDirectory.toPath().resolve(ScreenshotRecorder.SCREENSHOTS_DIRECTORY).resolve(picture);
        // The picture is copied from the graphics card a little later, also after leaving the server.
        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> Util.getIoWorkerExecutor().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeTo(file);
            } catch (IOException e) {
                VoidVisuals.LOGGER.warn("Base Hunter could not save its picture", e);
            }
        }));
    }

    /** The file name of the picture, or null. */
    String picture() {
        return picture;
    }

    /** An open spot near the middle from which the most of the place is in view, or one above it, looking through the ground. */
    private static View view(ClientWorld world, ClientPlayerEntity self, BaseDetector.Place place) {
        BlockPos middle = place.middle();
        List<BlockPos> things = place.things().stream().filter(p -> p.isWithinDistance(middle, SIGHT))
                .sorted(Comparator.comparingDouble(p -> p.getSquaredDistance(middle))).limit(THINGS).toList();
        View best = null;
        int most = 0;
        for (BlockPos cell : BlockPos.iterate(middle.add(-AROUND, -2, -AROUND), middle.add(AROUND, 5, AROUND))) {
            // Every fifth cell is enough.
            if (Math.floorMod(cell.getX() + 2 * cell.getY() + 3 * cell.getZ(), 5) != 0 || !world.getBlockState(cell).isAir()) {
                continue;
            }
            Vec3d eye = Vec3d.ofCenter(cell);
            List<Vec3d> seen = new ArrayList<>();
            for (BlockPos thing : things) {
                Vec3d at = Vec3d.ofCenter(thing);
                if (eye.squaredDistanceTo(at) > 4 && eye.squaredDistanceTo(at) < SIGHT * SIGHT) {
                    BlockHitResult hit = world.raycast(new RaycastContext(eye, at, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, self));
                    if (hit.getBlockPos().equals(thing)) {
                        seen.add(at);
                    }
                }
            }
            if (seen.size() > most) {
                most = seen.size();
                best = new View(eye, seen.stream().reduce(Vec3d.ZERO, Vec3d::add).multiply(1.0 / seen.size()));
            }
        }
        Vec3d at = Vec3d.ofCenter(middle);
        return best != null ? best : new View(at.add(-8, 8, -8), at);
    }
}
