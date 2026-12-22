package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.BlockScanner;
import dev.voidvisuals.util.ColorUtil;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.List;

/**
 * End crystal and respawn anchor polish: crystal size, spin and bounce, an optional tint, fewer
 * explosion particles, and a soft glow on charged anchors (depth-tested).
 */
public final class CrystalVisuals extends Module {
    private final NumberSetting scale = addSetting(new NumberSetting("Scale", "Crystal model size", 1, 0.3, 1.5, 0.05).suffix("x"));
    private final NumberSetting spin = addSetting(new NumberSetting("Spin Speed", "Crystal rotation speed", 1, 0, 3, 0.1).suffix("x"));
    private final BooleanSetting noBounce = addSetting(new BooleanSetting("No Bounce", "Stop the up / down bob", false));
    private final BooleanSetting tint = addSetting(new BooleanSetting("Tint", "Recolor crystals", false));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Tint source", ColorUtil.MODE_THEME,
            List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW)).visibleWhen(tint::get));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Custom tint", 0xFF8B7CFF)
            .visibleWhen(() -> tint.get() && colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final NumberSetting particles = addSetting(new NumberSetting("Explosion Particles", "Crystal blast particles kept",
            40, 0, 100, 5).suffix("%"));
    private final BooleanSetting anchorGlow = addSetting(new BooleanSetting("Anchor Glow", "Glow on charged respawn anchors", true));
    private final ColorSetting anchorColor = addSetting(new ColorSetting("Anchor Color", "Anchor glow color", 0xCCB86BFF)
            .visibleWhen(anchorGlow::get));

    private final BlockScanner anchors = new BlockScanner(state -> state.isOf(Blocks.RESPAWN_ANCHOR)
            && state.get(RespawnAnchorBlock.CHARGES) > 0, 3);

    public CrystalVisuals() {
        super("Crystal Visuals", "Crystal scale, spin, tint, particles and anchor glow", Category.PVP, true);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled() && anchorGlow.get()) {
                renderAnchors(e.draw);
            }
        });
    }

    public float modelScale() {
        return isEnabled() ? scale.get().floatValue() : 1f;
    }

    public float spinSpeed() {
        return isEnabled() ? spin.get().floatValue() : 1f;
    }

    public boolean noBounce() {
        return isEnabled() && noBounce.get();
    }

    /** ARGB tint for the crystal model, or -1 (white, no tint). */
    public int tintColor() {
        return isEnabled() && tint.get() ? (ColorUtil.resolve(colorMode, color, 0f) | 0xFF000000) : -1;
    }

    /** Fraction of crystal / anchor explosion particles to keep, 0..1. */
    public float particleKeep() {
        return isEnabled() ? particles.get().floatValue() / 100f : 1f;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (anchorGlow.get() && client.world != null && client.player != null) {
            anchors.tick(client.world, client.player.getBlockPos(), 16);
        } else {
            anchors.clear();
        }
    }

    @Override
    protected void onDisable() {
        anchors.clear();
    }

    private void renderAnchors(WorldDraw draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }
        LongList found = anchors.results();
        if (found.isEmpty()) {
            return;
        }
        BlockPos.Mutable pos = new BlockPos.Mutable();
        VertexConsumer lines = draw.lines();
        int c = anchorColor.get();
        float pulse = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 300.0);
        for (int i = 0; i < found.size(); i++) {
            pos.set(found.getLong(i));
            BlockState state = client.world.getBlockState(pos);
            if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
                continue;
            }
            int charges = state.get(RespawnAnchorBlock.CHARGES);
            if (charges <= 0) {
                continue;
            }
            Box box = new Box(pos).expand(0.004);
            draw.boxLines(lines, box, ColorUtil.fade(c, pulse), 2f);
        }
        VertexConsumer glow = draw.glow();
        for (int i = 0; i < found.size(); i++) {
            pos.set(found.getLong(i));
            BlockState state = client.world.getBlockState(pos);
            if (!state.isOf(Blocks.RESPAWN_ANCHOR) || state.get(RespawnAnchorBlock.CHARGES) <= 0) {
                continue;
            }
            float strength = state.get(RespawnAnchorBlock.CHARGES) / 4f;
            draw.sprite(glow, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0.9f + strength * 0.5f,
                    ColorUtil.fade(c, (0.35f + 0.4f * strength) * pulse));
        }
    }
}
