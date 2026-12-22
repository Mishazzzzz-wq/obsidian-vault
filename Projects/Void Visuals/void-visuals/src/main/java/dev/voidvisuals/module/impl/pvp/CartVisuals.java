package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.world.ShockwaveStyle;
import dev.voidvisuals.render.world.Shockwaves;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.BlockScanner;
import dev.voidvisuals.util.ColorUtil;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

/**
 * TNT-minecart PvP polish: a depth-tested outline (visible only where the cart itself is), a fuse
 * countdown, an explosion wave, less fuse smoke and highlighted rails near you.
 */
public final class CartVisuals extends Module {
    private final BooleanSetting outline = addSetting(new BooleanSetting("Outline", "Outline TNT carts (not through walls)", true));
    private final ColorSetting outlineColor = addSetting(new ColorSetting("Outline Color", "Outline color", 0xE6FF4D4D)
            .visibleWhen(outline::get));
    private final BooleanSetting fuse = addSetting(new BooleanSetting("Fuse Timer", "Seconds left on primed carts", true));
    private final BooleanSetting wave = addSetting(new BooleanSetting("Explosion Wave", "Shockwave when a cart explodes", true));
    private final NumberSetting smoke = addSetting(new NumberSetting("Smoke", "Fuse smoke and blast particles kept", 35, 0, 100, 5).suffix("%"));
    private final BooleanSetting rails = addSetting(new BooleanSetting("Rail Highlight", "Tint rails near you", false));
    private final ColorSetting railColor = addSetting(new ColorSetting("Rail Color", "Rail tint", 0x66FFB84D).visibleWhen(rails::get));
    private final NumberSetting railRadius = addSetting(new NumberSetting("Rail Radius", "Scan distance", 12, 4, 24, 1)
            .suffix(" blocks").visibleWhen(rails::get));

    private final BlockScanner railScanner = new BlockScanner(state -> state.getBlock() instanceof AbstractRailBlock, 2);
    private final ShockwaveStyle waveStyle = new ShockwaveStyle();

    public CartVisuals() {
        super("Cart Visuals", "TNT minecart outline, fuse timer, smoke and rails", Category.PVP, true);
        waveStyle.shape = ShockwaveStyle.DOUBLE_RING;
        waveStyle.colorStart = 0xFFFFE08A;
        waveStyle.colorEnd = 0xFFFF4D2E;
        waveStyle.radius = 5f;
        waveStyle.speed = 12f;
        waveStyle.thickness = 0.45f;
        VoidVisuals.events().subscribe(Events.Explosion.class, e -> {
            if (isEnabled() && wave.get() && e.source == Events.Explosion.Source.TNT_MINECART && !Modules.SHOCKWAVE.handlesExplosions()) {
                Shockwaves.spawn(e.x, e.y, e.z, Math.max(0.8f, e.radius / 4f), waveStyle);
            }
        });
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    /** Fraction of cart smoke / cart blast particles to keep, 0..1. */
    public float smokeKeep() {
        return isEnabled() ? smoke.get().floatValue() / 100f : 1f;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (rails.get() && client.world != null && client.player != null) {
            railScanner.tick(client.world, client.player.getBlockPos(), railRadius.get().intValue());
        } else {
            railScanner.clear();
        }
    }

    @Override
    protected void onDisable() {
        railScanner.clear();
    }

    private void render(WorldDraw draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }
        float td = draw.tickDelta();
        if (outline.get() || fuse.get()) {
            VertexConsumer lines = outline.get() ? draw.lines() : null;
            for (Entity entity : client.world.getEntities()) {
                if (!(entity instanceof TntMinecartEntity cart) || cart.isInvisible()) {
                    continue;
                }
                double x = MathHelper.lerp(td, cart.lastRenderX, cart.getX());
                double y = MathHelper.lerp(td, cart.lastRenderY, cart.getY());
                double z = MathHelper.lerp(td, cart.lastRenderZ, cart.getZ());
                if (lines != null) {
                    Box box = cart.getBoundingBox().offset(x - cart.getX(), y - cart.getY(), z - cart.getZ());
                    int c = outlineColor.get();
                    if (cart.isPrimed()) {
                        float blink = 0.5f + 0.5f * MathHelper.sin((cart.age + td) * 0.8f);
                        c = ColorUtil.lerp(c, 0xFFFFFFFF, blink * 0.6f);
                    }
                    draw.boxLines(lines, box, c, 2.5f);
                }
                if (fuse.get() && cart.isPrimed()) {
                    float seconds = Math.max(0f, (cart.getFuseTicks() - td) / 20f);
                    int c = ColorUtil.lerp(0xFFFF4040, 0xFFFFE070, Math.min(1f, seconds / 4f));
                    draw.text(String.format(Locale.ROOT, "%.1fs", seconds), x, y + 1.35, z, 1.2f, c, 0x70000000);
                }
            }
        }
        if (rails.get()) {
            LongList found = railScanner.results();
            VertexConsumer vc = draw.color();
            int c = railColor.get();
            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int i = 0; i < found.size(); i++) {
                pos.set(found.getLong(i));
                if (!(client.world.getBlockState(pos).getBlock() instanceof AbstractRailBlock)) {
                    continue;
                }
                double x0 = pos.getX() + 0.06;
                double x1 = pos.getX() + 0.94;
                double z0 = pos.getZ() + 0.06;
                double z1 = pos.getZ() + 0.94;
                double y = pos.getY() + 0.07;
                draw.quad(vc, x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0, c, c, c, c);
            }
        }
    }
}
