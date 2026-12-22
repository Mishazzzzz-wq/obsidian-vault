package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * A screen-edge vignette that flashes when you take damage and pulses while your health is low.
 * Uses only your own health, which vanilla already shows in the hotbar.
 */
public final class DamageTint extends Module {
    private final BooleanSetting hurtFlash = addSetting(new BooleanSetting("Hurt Flash", "Flash the screen edges when hurt", true));
    private final ColorSetting flashColor = addSetting(new ColorSetting("Flash Color", "Hurt flash color", 0xFFFF2A2A).visibleWhen(hurtFlash::get));
    private final NumberSetting flashStrength = addSetting(new NumberSetting("Flash Strength", "Hurt flash opacity", 0.45, 0.1, 1, 0.05)
            .visibleWhen(hurtFlash::get));
    private final BooleanSetting lowHp = addSetting(new BooleanSetting("Low HP Vignette", "Red edges while health is low", true));
    private final NumberSetting threshold = addSetting(new NumberSetting("Low HP At", "Start below this many hearts", 4, 1, 10, 0.5)
            .suffix(" hearts").visibleWhen(lowHp::get));
    private final ColorSetting lowColor = addSetting(new ColorSetting("Low HP Color", "Low health color", 0xFFB30000).visibleWhen(lowHp::get));
    private final BooleanSetting pulse = addSetting(new BooleanSetting("Pulse", "Heartbeat pulse at low health", true).visibleWhen(lowHp::get));
    private final NumberSetting radius = addSetting(new NumberSetting("Size", "How far the vignette reaches in", 0.55, 0.2, 0.9, 0.05));

    private float flash;
    private int lastHurtTime;
    private long lastNanos = System.nanoTime();
    private float frameStrength;
    private int frameColor;

    public DamageTint() {
        super("Damage Tint", "Hurt flash and low-health vignette", Category.PVP, true);
    }

    @Override
    public void onTick() {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }
        if (player.hurtTime > lastHurtTime && hurtFlash.get()) {
            flash = 1f;
        }
        lastHurtTime = player.hurtTime;
    }

    /** Current vignette strength (0..1); advances the flash decay once per frame. */
    public float vignetteStrength() {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        flash = Math.max(0f, flash - dt * 1.8f);
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        float hurt = hurtFlash.get() ? flash * flash * flashStrength.get().floatValue() : 0f;
        float low = 0f;
        if (lowHp.get() && player != null && !player.isCreative() && !player.isSpectator() && player.isAlive()) {
            float limit = threshold.get().floatValue() * 2f;
            float health = player.getHealth() + player.getAbsorptionAmount();
            if (health < limit) {
                low = (limit - health) / limit;
                if (pulse.get()) {
                    float beat = (float) Math.pow(Math.max(0.0, Math.sin(now / 1.0e9 * (4.0 + low * 4.0))), 6.0);
                    low *= 0.55f + 0.45f * beat;
                }
                low *= 0.75f;
            }
        }
        if (hurt >= low) {
            frameStrength = hurt;
            frameColor = flashColor.get();
        } else {
            frameStrength = low;
            frameColor = lowColor.get();
        }
        return frameStrength;
    }

    /** Writes the damage vignette into the grade parameters (P5, P6). */
    public void fillVignette(float[] p) {
        p[20] = ColorUtil.red(frameColor) / 255f;
        p[21] = ColorUtil.green(frameColor) / 255f;
        p[22] = ColorUtil.blue(frameColor) / 255f;
        p[23] = frameStrength;
        float r = radius.get().floatValue();
        p[24] = 1f - r;
        p[25] = r * 0.8f;
    }

    @Override
    protected void onDisable() {
        flash = 0f;
        frameStrength = 0f;
    }
}
