package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.ai.BaseAi;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.world.ClientWorld;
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
import java.util.concurrent.CompletableFuture;

/** Flies Freecam to a possible base, takes a picture and has it judged. Your player stays where it is. */
final class BaseInspector {
    /** Ticks for the game to draw the place, at least and at most. */
    private static final int MIN_LOOK = 30;
    private static final int MAX_LOOK = 120;
    /** Blocks around the middle of the place where the camera may go, and how far it looks. */
    private static final int AROUND = 7;
    private static final int SIGHT = 16;
    private static final int THINGS = 24;
    private static final int PICTURE_WIDTH = 1280;

    record Result(boolean good, String text) {
    }

    private record View(Vec3d eye, Vec3d at) {
    }

    private BaseDetector.Place place;
    private boolean askAi;
    private int goodRating;
    private boolean flying;
    private int looked;
    private String picture;
    private volatile CompletableFuture<Result> judging;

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

    void start(MinecraftClient client, ClientPlayerEntity self, BaseDetector.Place place, int goodRating, boolean askAi) {
        this.place = place;
        this.goodRating = goodRating;
        this.askAi = askAi;
        looked = 0;
        picture = null;
        judging = null;
        Modules.FREECAM.setEnabled(true);
        flying = Freecam.active;
        if (flying) {
            View view = view(client.world, self, place);
            Modules.FREECAM.moveTo(view.eye, view.at);
            // No names, chat or coordinates in the picture. Freecam brings the HUD back.
            client.options.hudHidden = true;
        }
    }

    /** One tick. Returns the verdict once there is one, else null. */
    Result tick(MinecraftClient client) {
        if (flying) {
            looked++;
            if (!Freecam.active) {
                flying = false; // Turned off by hand: judge without a picture.
                judge(null);
            } else if (looked >= MIN_LOOK && client.worldRenderer.isTerrainRenderComplete() || looked >= MAX_LOOK) {
                shoot(client);
                land();
            }
            return null;
        }
        CompletableFuture<Result> future = judging;
        if (future == null && looked == 0) {
            judge(null); // Freecam couldn't start.
        }
        if (future == null || !future.isDone()) {
            return null;
        }
        return future.join();
    }

    void cancel() {
        land();
        place = null;
        judging = null;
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
        BaseDetector.Place shown = place;
        // The picture is copied from the graphics card a little later.
        ScreenshotRecorder.takeScreenshot(client.getFramebuffer(), image -> {
            byte[] small = null;
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeTo(file);
                small = askAi ? shrink(image) : null;
            } catch (IOException e) {
                VoidVisuals.LOGGER.warn("Base Hunter could not save its picture", e);
            }
            if (place == shown) {
                judge(small);
            }
        });
    }

    private static byte[] shrink(NativeImage image) throws IOException {
        int width = Math.min(PICTURE_WIDTH, image.getWidth());
        int height = Math.max(1, image.getHeight() * width / image.getWidth());
        Path file = Files.createTempFile("base", ".png");
        try (NativeImage small = new NativeImage(width, height, false)) {
            image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), small);
            small.writeTo(file);
            return Files.readAllBytes(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private void judge(byte[] image) {
        Result own = new Result(place.rating() >= goodRating, null);
        if (!askAi || image == null) {
            judging = CompletableFuture.completedFuture(own);
            return;
        }
        judging = BaseAi.judge(image, place.contents())
                .thenApply(v -> new Result(v.good(), v.reason()))
                .exceptionally(error -> {
                    Throwable cause = error.getCause() == null ? error : error.getCause();
                    VoidVisuals.LOGGER.warn("Base Hunter's AI check failed: {}", cause.toString());
                    MinecraftClient.getInstance().execute(() -> Notifications.push("Base Hunter: AI check failed (" + cause.getMessage() + "), using its own rating"));
                    return own;
                });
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
