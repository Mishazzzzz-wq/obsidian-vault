package dev.voidvisuals.render.world;

import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.render.VVLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Immediate-mode helpers for world-space effects. Every method takes absolute world coordinates and
 * writes camera-relative vertices into the frame's vertex consumers, which vanilla flushes at the end
 * of the main pass. Layers are depth-tested, so effects are hidden behind blocks, except the two
 * {@code xray} layers that only the X-ray style modules use.
 * Helpers reuse fields instead of allocating.
 */
public final class WorldDraw {
    private static final Matrix4f IDENTITY = new Matrix4f();
    /** Tracers start this far in front of the camera and are cut at the second distance, so none passes behind it. */
    private static final double TRACER_START = 2;
    private static final double TRACER_CUT = 0.5;
    private final Vector3f look = new Vector3f();
    private final Matrix4f textMatrix = new Matrix4f();
    private VertexConsumerProvider consumers;
    private double camX;
    private double camY;
    private double camZ;
    private float tickDelta;

    public void begin(VertexConsumerProvider consumers, float tickDelta) {
        this.consumers = consumers;
        this.camX = FrameState.cameraPos.x;
        this.camY = FrameState.cameraPos.y;
        this.camZ = FrameState.cameraPos.z;
        this.tickDelta = tickDelta;
    }

    public void end() {
        consumers = null;
    }

    public float tickDelta() {
        return tickDelta;
    }

    public double cameraX() {
        return camX;
    }

    public double cameraY() {
        return camY;
    }

    public double cameraZ() {
        return camZ;
    }

    /** Translucent flat-color quads. */
    public VertexConsumer color() {
        return consumers.getBuffer(VVLayers.COLOR);
    }

    /** Additive flat-color quads. */
    public VertexConsumer additive() {
        return consumers.getBuffer(VVLayers.COLOR_ADDITIVE);
    }

    /** Soft round additive sprites. */
    public VertexConsumer glow() {
        return consumers.getBuffer(VVLayers.GLOW);
    }

    /** Flat-color quads drawn over terrain (X-ray style modules only). */
    public VertexConsumer xrayColor() {
        return consumers.getBuffer(VVLayers.XRAY_COLOR);
    }

    /** Lines drawn over terrain (X-ray style modules only). */
    public VertexConsumer xrayLines() {
        return consumers.getBuffer(VVLayers.XRAY_LINES);
    }

    /** Vanilla depth-tested lines. */
    public VertexConsumer lines() {
        return consumers.getBuffer(RenderLayers.lines());
    }

    /** One vertex of a flat-color quad. */
    public void vertex(VertexConsumer vc, double x, double y, double z, int color) {
        vc.vertex(IDENTITY, (float) (x - camX), (float) (y - camY), (float) (z - camZ)).color(color);
    }

    /** The six faces of a box. */
    public void boxFaces(VertexConsumer vc, Box b, int c) {
        quad(vc, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.minX, b.minY, b.maxZ, c, c, c, c);
        quad(vc, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, c, c, c, c);
        quad(vc, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.minY, b.minZ, c, c, c, c);
        quad(vc, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, c, c, c, c);
        quad(vc, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.minX, b.maxY, b.minZ, c, c, c, c);
        quad(vc, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, c, c, c, c);
    }

    /** The twelve edges of a box: four along each axis. */
    public void boxEdges(VertexConsumer vc, Box b, int color, float width) {
        for (int i = 0; i < 4; i++) {
            double x = (i & 1) == 0 ? b.minX : b.maxX;
            double y = (i & 1) == 0 ? b.minY : b.maxY;
            double y2 = (i & 2) == 0 ? b.minY : b.maxY;
            double z = (i & 2) == 0 ? b.minZ : b.maxZ;
            line(vc, b.minX, y, z, b.maxX, y, z, color, width);
            line(vc, x, b.minY, z, x, b.maxY, z, color, width);
            line(vc, x, y2, b.minZ, x, y2, b.maxZ, color, width);
        }
    }

    /** A line from the middle of the screen to a point in the world. */
    public void tracer(VertexConsumer vc, double x, double y, double z, int color, float width) {
        FrameState.UP.cross(FrameState.RIGHT, look);
        double sx = camX + look.x * TRACER_START;
        double sy = camY + look.y * TRACER_START;
        double sz = camZ + look.z * TRACER_START;
        double dx = x - sx;
        double dy = y - sy;
        double dz = z - sz;
        // How far the end is in front of the camera; one behind it is cut where it leaves the view.
        double depth = TRACER_START + dx * look.x + dy * look.y + dz * look.z;
        double t = depth >= TRACER_CUT ? 1 : (TRACER_START - TRACER_CUT) / (TRACER_START - depth);
        line(vc, sx, sy, sz, sx + dx * t, sy + dy * t, sz + dz * t, color, width);
    }

    /** A flat-color quad from four world-space corners. */
    public void quad(VertexConsumer vc, double x1, double y1, double z1, double x2, double y2, double z2,
                     double x3, double y3, double z3, double x4, double y4, double z4, int c1, int c2, int c3, int c4) {
        vertex(vc, x1, y1, z1, c1);
        vertex(vc, x2, y2, z2, c2);
        vertex(vc, x3, y3, z3, c3);
        vertex(vc, x4, y4, z4, c4);
    }

    /** A triangle written as a quad with a repeated last corner (quad layers only take quads). */
    public void triangle(VertexConsumer vc, double x1, double y1, double z1, double x2, double y2, double z2,
                         double x3, double y3, double z3, int c1, int c2, int c3) {
        vertex(vc, x1, y1, z1, c1);
        vertex(vc, x2, y2, z2, c2);
        vertex(vc, x3, y3, z3, c3);
        vertex(vc, x3, y3, z3, c3);
    }

    /** A camera-facing soft sprite into {@link #glow()}. */
    public void sprite(VertexConsumer vc, double x, double y, double z, float size, int color) {
        float rx = FrameState.RIGHT.x * size;
        float ry = FrameState.RIGHT.y * size;
        float rz = FrameState.RIGHT.z * size;
        float ux = FrameState.UP.x * size;
        float uy = FrameState.UP.y * size;
        float uz = FrameState.UP.z * size;
        float cx = (float) (x - camX);
        float cy = (float) (y - camY);
        float cz = (float) (z - camZ);
        vc.vertex(IDENTITY, cx - rx - ux, cy - ry - uy, cz - rz - uz).texture(0, 1).color(color);
        vc.vertex(IDENTITY, cx + rx - ux, cy + ry - uy, cz + rz - uz).texture(1, 1).color(color);
        vc.vertex(IDENTITY, cx + rx + ux, cy + ry + uy, cz + rz + uz).texture(1, 0).color(color);
        vc.vertex(IDENTITY, cx - rx + ux, cy - ry + uy, cz - rz + uz).texture(0, 0).color(color);
    }

    /** A horizontal ring (annulus) centered at (cx, y, cz). */
    public void ring(VertexConsumer vc, double cx, double y, double cz, float radius, float thickness,
                     int innerColor, int outerColor, int segments) {
        float inner = Math.max(0f, radius - thickness * 0.5f);
        float outer = radius + thickness * 0.5f;
        double step = Math.PI * 2 / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = i * step;
            double a1 = a0 + step;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            quad(vc, cx + c0 * inner, y, cz + s0 * inner, cx + c0 * outer, y, cz + s0 * outer,
                    cx + c1 * outer, y, cz + s1 * outer, cx + c1 * inner, y, cz + s1 * inner,
                    innerColor, outerColor, outerColor, innerColor);
        }
    }

    /** Twelve edges of a box as depth-tested lines. */
    public void boxLines(VertexConsumer vc, Box box, int color, float width) {
        double x0 = box.minX;
        double y0 = box.minY;
        double z0 = box.minZ;
        double x1 = box.maxX;
        double y1 = box.maxY;
        double z1 = box.maxZ;
        line(vc, x0, y0, z0, x1, y0, z0, color, width);
        line(vc, x0, y0, z1, x1, y0, z1, color, width);
        line(vc, x0, y1, z0, x1, y1, z0, color, width);
        line(vc, x0, y1, z1, x1, y1, z1, color, width);
        line(vc, x0, y0, z0, x0, y0, z1, color, width);
        line(vc, x1, y0, z0, x1, y0, z1, color, width);
        line(vc, x0, y1, z0, x0, y1, z1, color, width);
        line(vc, x1, y1, z0, x1, y1, z1, color, width);
        line(vc, x0, y0, z0, x0, y1, z0, color, width);
        line(vc, x1, y0, z0, x1, y1, z0, color, width);
        line(vc, x0, y0, z1, x0, y1, z1, color, width);
        line(vc, x1, y0, z1, x1, y1, z1, color, width);
    }

    /** One line segment; the normal carries the direction as vanilla's line shader expects. */
    public void line(VertexConsumer vc, double xa, double ya, double za, double xb, double yb, double zb, int color, float width) {
        float dx = (float) (xb - xa);
        float dy = (float) (yb - ya);
        float dz = (float) (zb - za);
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0e-6f) {
            return;
        }
        dx /= len;
        dy /= len;
        dz /= len;
        vc.vertex(IDENTITY, (float) (xa - camX), (float) (ya - camY), (float) (za - camZ)).color(color).normal(dx, dy, dz).lineWidth(width);
        vc.vertex(IDENTITY, (float) (xb - camX), (float) (yb - camY), (float) (zb - camZ)).color(color).normal(dx, dy, dz).lineWidth(width);
    }

    /** Six translucent faces of a box rotated around its center by yaw/pitch (radians). */
    public void cube(VertexConsumer vc, double cx, double cy, double cz, float half, float yaw, float pitch, int color) {
        float cyw = (float) Math.cos(yaw);
        float syw = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        double[] px = CORNER_X;
        double[] py = CORNER_Y;
        double[] pz = CORNER_Z;
        for (int i = 0; i < 8; i++) {
            float x = ((i & 1) == 0 ? -half : half);
            float y = ((i & 2) == 0 ? -half : half);
            float z = ((i & 4) == 0 ? -half : half);
            float y2 = y * cp - z * sp;
            float z2 = y * sp + z * cp;
            float x3 = x * cyw + z2 * syw;
            float z3 = -x * syw + z2 * cyw;
            px[i] = cx + x3;
            py[i] = cy + y2;
            pz[i] = cz + z3;
        }
        int[] f = CUBE_FACES;
        for (int face = 0; face < 6; face++) {
            int a = f[face * 4];
            int b = f[face * 4 + 1];
            int c = f[face * 4 + 2];
            int d = f[face * 4 + 3];
            quad(vc, px[a], py[a], pz[a], px[b], py[b], pz[b], px[c], py[c], pz[c], px[d], py[d], pz[d],
                    color, color, color, color);
        }
    }

    private static final double[] CORNER_X = new double[8];
    private static final double[] CORNER_Y = new double[8];
    private static final double[] CORNER_Z = new double[8];
    private static final int[] CUBE_FACES = {
            0, 1, 3, 2,
            4, 6, 7, 5,
            0, 4, 5, 1,
            2, 3, 7, 6,
            0, 2, 6, 4,
            1, 5, 7, 3
    };

    /** Camera-facing, depth-tested text centered at the given point. */
    public void text(String text, double x, double y, double z, float scale, int color, int background) {
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer renderer = client.textRenderer;
        float s = 0.025f * scale;
        textMatrix.translation((float) (x - camX), (float) (y - camY), (float) (z - camZ))
                .rotate(FrameState.CAMERA_ROTATION)
                .scale(s, -s, s);
        float w = renderer.getWidth(text);
        renderer.draw(text, -w / 2f, 0f, color, false, textMatrix, consumers, TextRenderer.TextLayerType.NORMAL,
                background, LightmapTextureManager.MAX_LIGHT_COORDINATE);
    }
}
