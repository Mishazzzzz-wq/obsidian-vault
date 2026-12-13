package dev.voidvisuals.cosmetic;

import dev.voidvisuals.render.world.WorldDraw;
import net.minecraft.client.render.VertexConsumer;

/** Sends cosmetic geometry into the world pass through {@link WorldDraw}, offset by the player's position. */
public final class WorldSink implements Sink {
    private WorldDraw draw;
    private double ox;
    private double oy;
    private double oz;

    public WorldSink begin(WorldDraw draw, double x, double y, double z) {
        this.draw = draw;
        this.ox = x;
        this.oy = y;
        this.oz = z;
        return this;
    }

    @Override
    public void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                         int c1, int c2, int c3, boolean add) {
        // Fetch the buffer every time: the immediate provider ends a layer's buffer when another layer is requested.
        VertexConsumer vc = add ? draw.additive() : draw.color();
        draw.triangle(vc, ox + x1, oy + y1, oz + z1, ox + x2, oy + y2, oz + z2, ox + x3, oy + y3, oz + z3, c1, c2, c3);
    }

    @Override
    public void glow(float x, float y, float z, float size, int c) {
        draw.sprite(draw.glow(), ox + x, oy + y, oz + z, size, c);
    }
}
