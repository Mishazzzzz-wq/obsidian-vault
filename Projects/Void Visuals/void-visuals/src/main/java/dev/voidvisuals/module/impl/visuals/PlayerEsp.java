package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Shows other players through walls. The Outline style is vanilla's glowing effect, switched on for this
 * client only and recolored (see PlayerEspMixin and LivingEntityRendererMixin); the box styles are drawn here.
 *
 * <p>Off by default: many servers treat it as cheating. Invisible players are never shown. The depth-tested
 * Chams module stays the fair alternative.
 */
public final class PlayerEsp extends Module {
    private static final String OUTLINE = "Outline";
    private static final String BOX = "Box";
    private static final String FLAT = "2D";
    private static final String LINES = "Lines";
    private static final String FILL = "Fill";
    private static final String BOTH = "Both";
    private static final float LINE_WIDTH = 2f;
    /** The 2D rectangle is a little bigger than the player. */
    private static final double FLAT_MARGIN = 0.1;
    private static final int NEAR = 0xFFFF3030;
    private static final int MIDDLE = 0xFFFFE030;
    private static final int FAR = 0xFF30FF50;

    private final ModeSetting style = addSetting(new ModeSetting("Style",
            "Outline: follows the player's shape · Box: 3D box · 2D: flat rectangle facing you", OUTLINE, List.of(OUTLINE, BOX, FLAT)));
    private final ColorSetting color = addSetting(new ColorSetting("Outline Color", "Color of the outline and box lines", 0xFFFF3B5C));
    private final BooleanSetting distanceColors = addSetting(new BooleanSetting("Distance Colors",
            "Color by distance instead: red is close, green is far", false));
    private final ModeSetting shape = addSetting(new ModeSetting("Shape", "What the box is made of", BOTH, List.of(LINES, FILL, BOTH))
            .visibleWhen(this::drawsBoxes));
    private final ColorSetting fillColor = addSetting(new ColorSetting("Fill Color", "Color inside the box", 0xFFFF3B5C)
            .visibleWhen(() -> fills() && !usesDistanceColors()));
    private final NumberSetting fillOpacity = addSetting(new NumberSetting("Fill Opacity", "How solid the inside of the box is", 20, 0, 100, 5)
            .suffix("%").visibleWhen(this::fills));
    private final NumberSetting fade = addSetting(new NumberSetting("Fade Distance", "Boxes fade out when a player is closer than this", 3, 0, 12, 0.5)
            .suffix(" blocks").zeroLabel("Off").visibleWhen(this::drawsBoxes));
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to show players, in blocks", 128, 16, 256, 16).suffix(" blocks"));

    public PlayerEsp() {
        super("Player ESP", "Shows players through walls (many servers ban this: check the rules)", Category.VISUALS, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled() && drawsBoxes()) {
                drawBoxes(e.draw);
            }
        });
    }

    private boolean drawsBoxes() {
        return !style.get().equals(OUTLINE);
    }

    private boolean fills() {
        return drawsBoxes() && !shape.get().equals(LINES);
    }

    private boolean usesDistanceColors() {
        return distanceColors.get();
    }

    /** Whether this entity gets the shape outline. */
    public boolean outlines(Entity entity) {
        return isEnabled() && !drawsBoxes() && isTarget(entity);
    }

    /** The line color for this player, always opaque: vanilla's outline reads 0 as "no outline". */
    public int outlineColor(Entity entity) {
        return (distanceColors.get() ? distanceColor(entity) : color.resolved()) | 0xFF000000;
    }

    /** Red next to you, yellow halfway through the range, green at its end. */
    private int distanceColor(Entity entity) {
        return colorAt((float) Math.min(1, entity.distanceTo(MinecraftClient.getInstance().player) / range.get()));
    }

    /** The distance color for a share of the range, from 0 to 1. */
    static int colorAt(float t) {
        return t < 0.5f ? ColorUtil.lerp(NEAR, MIDDLE, t * 2) : ColorUtil.lerp(MIDDLE, FAR, t * 2 - 1);
    }

    private boolean isTarget(Entity entity) {
        ClientPlayerEntity self = MinecraftClient.getInstance().player;
        return entity instanceof PlayerEntity && self != null && entity != self && !entity.isInvisible() && !entity.isSpectator()
                && entity.squaredDistanceTo(self) <= range.get() * range.get();
    }

    private void drawBoxes(WorldDraw d) {
        // Fills first: the lines are a different layer, and asking for it may flush this one.
        if (fills()) {
            draw(d, d.xrayColor(), true);
        }
        if (!shape.get().equals(FILL)) {
            draw(d, d.xrayLines(), false);
        }
    }

    private void draw(WorldDraw d, VertexConsumer vc, boolean fill) {
        for (PlayerEntity player : MinecraftClient.getInstance().world.getPlayers()) {
            if (!isTarget(player)) {
                continue;
            }
            // Where the player is drawn this frame, not where they were at the last tick.
            Box box = player.getBoundingBox().offset(player.getLerpedPos(d.tickDelta()).subtract(player.getEntityPos()));
            int c = fill && !distanceColors.get() ? fillColor.resolved() | 0xFF000000 : outlineColor(player);
            float alpha = closeness(d, box) * (fill ? (float) (fillOpacity.get() / 100) : 1f);
            if (alpha <= 0) {
                continue;
            }
            c = ColorUtil.fade(c, alpha);
            if (style.get().equals(BOX)) {
                if (fill) {
                    d.boxFaces(vc, box, c);
                } else {
                    d.boxEdges(vc, box, c, LINE_WIDTH);
                }
            } else {
                drawFlat(d, vc, box, c, fill);
            }
        }
    }

    /** 0 at the camera, 1 from Fade Distance on. */
    private float closeness(WorldDraw d, Box box) {
        if (fade.get() <= 0) {
            return 1f;
        }
        double distance = box.getCenter().distanceTo(new Vec3d(d.cameraX(), d.cameraY(), d.cameraZ()));
        return (float) Math.min(1, distance / fade.get());
    }

    /** A rectangle around the player that always faces the camera. */
    private static void drawFlat(WorldDraw d, VertexConsumer vc, Box box, int c, boolean fill) {
        Vec3d mid = box.getCenter();
        double w = box.getLengthX() / 2 + FLAT_MARGIN;
        double h = box.getLengthY() / 2 + FLAT_MARGIN;
        double rx = FrameState.RIGHT.x * w;
        double ry = FrameState.RIGHT.y * w;
        double rz = FrameState.RIGHT.z * w;
        double ux = FrameState.UP.x * h;
        double uy = FrameState.UP.y * h;
        double uz = FrameState.UP.z * h;
        double x1 = mid.x - rx - ux, y1 = mid.y - ry - uy, z1 = mid.z - rz - uz;
        double x2 = mid.x + rx - ux, y2 = mid.y + ry - uy, z2 = mid.z + rz - uz;
        double x3 = mid.x + rx + ux, y3 = mid.y + ry + uy, z3 = mid.z + rz + uz;
        double x4 = mid.x - rx + ux, y4 = mid.y - ry + uy, z4 = mid.z - rz + uz;
        if (fill) {
            d.quad(vc, x1, y1, z1, x2, y2, z2, x3, y3, z3, x4, y4, z4, c, c, c, c);
            return;
        }
        d.line(vc, x1, y1, z1, x2, y2, z2, c, LINE_WIDTH);
        d.line(vc, x2, y2, z2, x3, y3, z3, c, LINE_WIDTH);
        d.line(vc, x3, y3, z3, x4, y4, z4, c, LINE_WIDTH);
        d.line(vc, x4, y4, z4, x1, y1, z1, c, LINE_WIDTH);
    }
}
