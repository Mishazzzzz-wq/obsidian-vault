package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.widget.KeybindButton;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * HUD widgets: a watermark bar, a Dynamic Island that pops up when a module is toggled, a list of
 * your keybinds, your potion effects, your armor with durability and a card for the entity you last
 * hit. Everything shown is information the client already has.
 */
public final class HudWidgets extends Module {
    private static final List<String> SEPARATORS = List.of("Dot", "Slash", "Dash", "Arrow", "None");
    private static final List<String> ARMOR_POSITIONS = List.of("Hotbar", "Left", "Right");
    private static final List<String> ARMOR_TEXT = List.of("Percent", "Uses", "Bar");
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final float ROW = 12f;
    private static final long TARGET_MS = 4000L;
    private static final long ISLAND_MS = 1600L;

    private final BooleanSetting watermark = addSetting(new BooleanSetting("Watermark", "Bar at the top: name, username, FPS, ping, time", true));
    private final BooleanSetting island = addSetting(new BooleanSetting("Dynamic Island", "Top pill with the time; pops up when a module is toggled", true));
    private final BooleanSetting keybinds = addSetting(new BooleanSetting("Keybinds", "List of your bound keys; lit while the module is on", true));
    private final BooleanSetting potions = addSetting(new BooleanSetting("Potions", "Your effects with level and time left", true));
    private final BooleanSetting target = addSetting(new BooleanSetting("Target HUD", "Card with the head and health of what you last hit", true));
    private final BooleanSetting armor = addSetting(new BooleanSetting("Armor HUD", "Your armor and held item with durability left", true));
    private final ModeSetting armorPosition = addSetting(new ModeSetting("Armor Position",
            "Next to the hotbar, or a column on the left or right", "Hotbar", ARMOR_POSITIONS).visibleWhen(() -> armor.get()));
    private final ModeSetting armorText = addSetting(new ModeSetting("Armor Durability",
            "Percent left, uses left, or only a bar", "Percent", ARMOR_TEXT).visibleWhen(() -> armor.get()));
    private final BooleanSetting armorHand = addSetting(new BooleanSetting("Armor Held Item",
            "Also show the item in your main hand", true).visibleWhen(() -> armor.get()));
    private final ModeSetting separator = addSetting(new ModeSetting("Separator", "Between the watermark parts", "Dot", SEPARATORS));
    private final BooleanSetting showUser = addSetting(new BooleanSetting("Show Username", "Watermark part", true));
    private final BooleanSetting showFps = addSetting(new BooleanSetting("Show FPS", "Watermark part", true));
    private final BooleanSetting showPing = addSetting(new BooleanSetting("Show Ping", "Watermark part", true));
    private final BooleanSetting showTime = addSetting(new BooleanSetting("Show Time", "Watermark part", true));
    private final BooleanSetting themed = addSetting(new BooleanSetting("Use Theme", "Accent color on names, keys and bars", true));
    private final NumberSetting scale = addSetting(new NumberSetting("Scale", "Size of every widget", 1, 0.6, 1.6, 0.05).suffix("x"));
    private final NumberSetting background = addSetting(new NumberSetting("Background", "Widget opacity", 0.8, 0, 1, 0.05));

    private LivingEntity lastTarget;
    private long lastHitAt;
    private Module islandModule;
    private long islandAt;
    private float islandW = -1f;
    /** Right edge of the cards in the left column this frame (Keybinds, Potions). */
    private float leftEdge;

    public HudWidgets() {
        super("HUD Widgets", "Watermark, Dynamic Island, keybinds, potions, armor and target HUD", Category.UTILITY);
        VoidVisuals.events().subscribe(Events.HudRender.class, e -> render(e.context));
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            if (e.target instanceof LivingEntity living) {
                lastTarget = living;
                lastHitAt = System.currentTimeMillis();
            }
        });
        Module.addToggleListener(m -> {
            if (m != this) {
                islandModule = m;
                islandAt = System.currentTimeMillis();
            }
        });
    }

    @Override
    protected void onDisable() {
        lastTarget = null;
        islandModule = null;
        islandW = -1f;
    }

    @Override
    protected void onSettingChanged(Setting<?> setting) {
        islandW = -1f;
    }

    private int accent() {
        return themed.get() ? Theme.accent() : 0xFFFFFFFF;
    }

    private int bg() {
        return (Math.round(background.get().floatValue() * 255f) << 24) | 0x0E0E12;
    }

    private void card(DrawContext ctx, float x, float y, float w, float h, float r) {
        int bg = bg();
        Shapes.shadow(ctx, x, y, w, h, r, 6f, (((bg >>> 24) / 2) << 24));
        Shapes.rect(ctx, x, y, w, h, r, bg);
        Shapes.outline(ctx, x, y, w, h, r, 0.75f, ColorUtil.fade(accent(), 0.25f));
    }

    // ------------------------------------------------------------------ render

    private void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!isEnabled() || mc.player == null || mc.options.hudHidden) {
            return;
        }
        float s = scale.get().floatValue();
        float sw = ctx.getScaledWindowWidth() / s;
        float sh = ctx.getScaledWindowHeight() / s;
        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor() * s);
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(s, s);
        long now = System.currentTimeMillis();
        float top = 4f;
        boolean panels = mc.currentScreen instanceof dev.voidvisuals.ui.PanelScreen;
        if (island.get() && !panels) {
            top = renderIsland(ctx, mc, sw, top, now) + 4f;
        }
        if (watermark.get() && !panels) {
            renderWatermark(ctx, mc, sw, top);
        }
        float left = sh * 0.3f;
        leftEdge = 0f;
        if (keybinds.get()) {
            left = renderKeybinds(ctx, 6f, left) + 6f;
        }
        if (potions.get()) {
            left = renderPotions(ctx, mc.player, 6f, left);
        }
        if (armor.get()) {
            renderArmor(ctx, mc, s, sw, sh, left);
        }
        if (target.get()) {
            renderTarget(ctx, mc, sw, sh, now);
        }
        m.popMatrix();
        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor());
    }

    private float renderIsland(DrawContext ctx, MinecraftClient mc, float sw, float y, long now) {
        LocalTime t = LocalTime.now();
        String clock = String.format("%02d:%02d", t.getHour(), t.getMinute());
        boolean popped = islandModule != null && now - islandAt < ISLAND_MS;
        String text = popped ? islandModule.name() + (islandModule.isSwitchedOn() ? " enabled" : " disabled") : VoidVisuals.NAME;
        float h = 14f;
        float target = TextDraw.width(clock, FontStyle.CAPTION) + TextDraw.width(text, FontStyle.SMALL_MEDIUM) + 36f;
        islandW = islandW < 0f ? target : islandW + (target - islandW) * 0.25f;
        float w = islandW;
        float x = (sw - w) * 0.5f;
        Shapes.shadow(ctx, x, y, w, h, h * 0.5f, 6f, 0x60000000);
        Shapes.rect(ctx, x, y, w, h, h * 0.5f, 0xF0050507);
        float base = y + h * 0.5f + 3f;
        TextDraw.draw(ctx, clock, FontStyle.CAPTION, x + 7f, base - 0.5f, Theme.SUBTEXT);
        int dot = popped ? (islandModule.isSwitchedOn() ? Theme.SUCCESS : Theme.DANGER) : accent();
        float cx = x + w * 0.5f;
        float tw = TextDraw.width(text, FontStyle.SMALL_MEDIUM);
        float tx = Math.max(x + 7f + TextDraw.width(clock, FontStyle.CAPTION) + 8f, cx - tw * 0.5f);
        Shapes.circle(ctx, tx - 4.5f, y + h * 0.5f, 1.8f, dot);
        TextDraw.draw(ctx, TextDraw.ellipsize(text, FontStyle.SMALL_MEDIUM, x + w - 16f - tx), FontStyle.SMALL_MEDIUM, tx, base, Theme.TEXT);
        // Signal bars from your ping.
        int bars = signalBars(mc);
        for (int i = 0; i < 4; i++) {
            float bh = 2f + i * 1.5f;
            Shapes.rect(ctx, x + w - 13f + i * 2.2f, y + h * 0.5f + 3.5f - bh, 1.4f, bh, 0.5f, i < bars ? 0xFFFFFFFF : 0x40FFFFFF);
        }
        return y + h;
    }

    private static int ping(MinecraftClient mc) {
        if (mc.getNetworkHandler() == null) {
            return 0;
        }
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e == null ? 0 : e.getLatency();
    }

    private static int signalBars(MinecraftClient mc) {
        int p = ping(mc);
        return p <= 0 || p < 80 ? 4 : p < 150 ? 3 : p < 300 ? 2 : 1;
    }

    private void renderWatermark(DrawContext ctx, MinecraftClient mc, float sw, float y) {
        List<String> parts = new ArrayList<>();
        if (showUser.get()) {
            parts.add(mc.player.getName().getString());
        }
        if (showFps.get()) {
            parts.add(mc.getCurrentFps() + " FPS");
        }
        if (showPing.get()) {
            parts.add(ping(mc) + " MS");
        }
        if (showTime.get()) {
            LocalTime t = LocalTime.now();
            parts.add(String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond()));
        }
        String sep = switch (separator.get()) {
            case "Slash" -> "/";
            case "Dash" -> "-";
            case "Arrow" -> ">";
            case "None" -> "";
            default -> "•";
        };
        String name = VoidVisuals.NAME;
        float gap = sep.isEmpty() ? 8f : 5f + TextDraw.width(sep, FontStyle.SMALL) + 5f;
        float w = 10f + TextDraw.width(name, FontStyle.SMALL_MEDIUM);
        for (String p : parts) {
            w += gap + TextDraw.width(p, FontStyle.SMALL);
        }
        w += 10f;
        float h = 15f;
        float x = (sw - w) * 0.5f;
        card(ctx, x, y, w, h, 5f);
        float base = y + h * 0.5f + 3f;
        float cx = x + 10f;
        TextDraw.draw(ctx, name, FontStyle.SMALL_MEDIUM, cx, base, accent());
        cx += TextDraw.width(name, FontStyle.SMALL_MEDIUM);
        for (String p : parts) {
            if (!sep.isEmpty()) {
                TextDraw.draw(ctx, sep, FontStyle.SMALL, cx + 5f, base, ColorUtil.fade(accent(), 0.7f));
            }
            cx += gap;
            TextDraw.draw(ctx, p, FontStyle.SMALL, cx, base, Theme.TEXT);
            cx += TextDraw.width(p, FontStyle.SMALL);
        }
    }

    private record Bind(String label, String key, boolean on) {
    }

    private static List<Bind> binds() {
        List<Bind> out = new ArrayList<>();
        out.add(new Bind("Menu", KeybindButton.keyName(VoidVisuals.config().ui().menuKey.get()), false));
        for (Module m : Modules.all()) {
            for (Setting<?> st : m.settings()) {
                if (st instanceof KeybindSetting k && k.isBound()) {
                    String n = st.name();
                    boolean main = n.equals("Toggle Key") || n.equals("Keybind");
                    String label = main ? m.name() : m.name() + " " + n.replace(" Key", "");
                    out.add(new Bind(label, KeybindButton.keyName(k.get()), m.isEnabled()));
                }
            }
        }
        return out;
    }

    private float renderKeybinds(DrawContext ctx, float x, float y) {
        List<Bind> list = binds();
        float w = 70f;
        for (Bind b : list) {
            w = Math.max(w, TextDraw.width(b.label(), FontStyle.SMALL) + TextDraw.width(b.key(), FontStyle.CAPTION) + 24f);
        }
        float h = 16f + list.size() * ROW + 3f;
        leftEdge = Math.max(leftEdge, x + w);
        card(ctx, x, y, w, h, 5f);
        TextDraw.draw(ctx, "Keybinds", FontStyle.SMALL_MEDIUM, x + 6f, y + 11f, Theme.TEXT);
        Shapes.rect(ctx, x + 6f, y + 15f, w - 12f, 0.6f, 0f, 0x18FFFFFF);
        float ry = y + 16f;
        for (Bind b : list) {
            float base = ry + 8.5f;
            TextDraw.draw(ctx, b.label(), FontStyle.SMALL, x + 6f, base, b.on() ? Theme.TEXT : Theme.SUBTEXT);
            float kw = TextDraw.width(b.key(), FontStyle.CAPTION) + 6f;
            float kx = x + w - 6f - kw;
            int col = b.on() ? accent() : 0xFF2A2A31;
            Shapes.rect(ctx, kx, ry + 1.5f, kw, 9f, 2.5f, col);
            TextDraw.draw(ctx, b.key(), FontStyle.CAPTION, kx + 3f, base - 0.5f,
                    b.on() && ColorUtil.luminance(col) > 0.6f ? Theme.TEXT_DARK : Theme.TEXT);
            ry += ROW;
        }
        return y + h;
    }

    private static String roman(int level) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return level >= 1 && level < r.length ? r[level] : String.valueOf(level);
    }

    private static String duration(StatusEffectInstance e) {
        if (e.isInfinite()) {
            return "inf";
        }
        int secs = e.getDuration() / 20;
        return (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
    }

    /** Draws the potions card at (x, y) and returns where the next left-column widget goes. */
    private float renderPotions(DrawContext ctx, ClientPlayerEntity player, float x, float y) {
        List<StatusEffectInstance> effects = new ArrayList<>();
        for (StatusEffectInstance e : player.getStatusEffects()) {
            if (e.shouldShowIcon()) {
                effects.add(e);
            }
        }
        if (effects.isEmpty()) {
            return y;
        }
        List<String> names = new ArrayList<>();
        float w = 70f;
        for (StatusEffectInstance e : effects) {
            String n = e.getEffectType().value().getName().getString() + (e.getAmplifier() > 0 ? " " + roman(e.getAmplifier() + 1) : "");
            names.add(n);
            w = Math.max(w, TextDraw.width(n, FontStyle.SMALL) + TextDraw.width(duration(e), FontStyle.CAPTION) + 34f);
        }
        float h = 16f + effects.size() * ROW + 3f;
        leftEdge = Math.max(leftEdge, x + w);
        card(ctx, x, y, w, h, 5f);
        TextDraw.draw(ctx, "Potions", FontStyle.SMALL_MEDIUM, x + 6f, y + 11f, Theme.TEXT);
        Shapes.rect(ctx, x + 6f, y + 15f, w - 12f, 0.6f, 0f, 0x18FFFFFF);
        float ry = y + 16f;
        for (int i = 0; i < effects.size(); i++) {
            StatusEffectInstance e = effects.get(i);
            ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(e.getEffectType()),
                    Math.round(x + 6f), Math.round(ry + 1.5f), 9, 9);
            float base = ry + 8.5f;
            TextDraw.draw(ctx, names.get(i), FontStyle.SMALL, x + 19f, base, Theme.TEXT);
            int color = e.getEffectType().value().getColor() | 0xFF000000;
            TextDraw.drawRight(ctx, duration(e), FontStyle.CAPTION, x + w - 6f, base - 0.5f,
                    themed.get() ? ColorUtil.fade(color, 0.95f) : Theme.SUBTEXT);
            ry += ROW;
        }
        return y + h + 6f;
    }

    // ------------------------------------------------------------------ armor

    private List<ItemStack> armorStacks(ClientPlayerEntity player) {
        List<ItemStack> out = new ArrayList<>(5);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack st = player.getEquippedStack(slot);
            if (!st.isEmpty()) {
                out.add(st);
            }
        }
        if (armorHand.get() && !player.getMainHandStack().isEmpty()) {
            out.add(player.getMainHandStack());
        }
        return out;
    }

    /** Fraction of durability left, or -1 for items that don't wear out. */
    private static float durability(ItemStack st) {
        if (!st.isDamageable() || st.getMaxDamage() <= 0) {
            return -1f;
        }
        return MathHelper.clamp(1f - st.getDamage() / (float) st.getMaxDamage(), 0f, 1f);
    }

    /** Text under or next to the item: durability left, or the stack size for stackable items. */
    private String armorLabel(ItemStack st) {
        float f = durability(st);
        if (f < 0f) {
            return st.getCount() > 1 ? String.valueOf(st.getCount()) : "";
        }
        return switch (armorText.get()) {
            case "Uses" -> String.valueOf(st.getMaxDamage() - st.getDamage());
            case "Bar" -> "";
            default -> Math.round(f * 100f) + "%";
        };
    }

    /** White when healthy, then yellow, then red; under 10% the red pulses. */
    private static int durabilityColor(float f, long now) {
        if (f < 0f || f > 0.5f) {
            return Theme.TEXT;
        }
        if (f > 0.25f) {
            return 0xFFFFD84F;
        }
        if (f > 0.1f) {
            return Theme.DANGER;
        }
        float pulse = 0.55f + 0.45f * (float) Math.sin(now / 160.0);
        return ColorUtil.fade(Theme.DANGER, pulse);
    }

    private static int barColor(float f) {
        return MathHelper.hsvToRgb(f / 3f, 0.6f, 1f) | 0xFF000000;
    }

    private void durabilityBar(DrawContext ctx, float x, float y, float w, float f) {
        Shapes.rect(ctx, x, y, w, 2f, 1f, 0x33FFFFFF);
        Shapes.rect(ctx, x, y, Math.max(2f, w * f), 2f, 1f, barColor(f));
    }

    private void renderArmor(DrawContext ctx, MinecraftClient mc, float s, float sw, float sh, float leftY) {
        List<ItemStack> stacks = armorStacks(mc.player);
        if (stacks.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean bar = armorText.get().equals("Bar");
        List<String> labels = new ArrayList<>(stacks.size());
        float textW = 0f;
        for (ItemStack st : stacks) {
            String l = armorLabel(st);
            labels.add(l);
            textW = Math.max(textW, TextDraw.width(l, FontStyle.CAPTION));
        }
        if (armorPosition.get().equals("Hotbar")) {
            // A row beside the hotbar, on the side away from the off-hand slot and the attack indicator.
            float cell = Math.max(20f, textW + 4f);
            float w = 4f + stacks.size() * cell;
            boolean anyText = labels.stream().anyMatch(l -> !l.isEmpty());
            float h = bar && !anyText ? 25f : 29f;
            float realW = ctx.getScaledWindowWidth();
            float realH = ctx.getScaledWindowHeight();
            boolean rightHanded = mc.player.getMainArm() == Arm.RIGHT;
            float gap = 6f + (mc.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR ? 22f : 0f);
            float x = rightHanded ? (realW * 0.5f + 91f + gap) / s : (realW * 0.5f - 91f - gap) / s - w;
            float y = (realH - 1f) / s - h;
            x = MathHelper.clamp(x, 2f, Math.max(2f, sw - w - 2f));
            card(ctx, x, y, w, h, 5f);
            for (int i = 0; i < stacks.size(); i++) {
                ItemStack st = stacks.get(i);
                float cx = x + 2f + i * cell;
                ctx.drawItem(st, Math.round(cx + (cell - 16f) * 0.5f), Math.round(y + 3f));
                float f = durability(st);
                if (bar && f >= 0f) {
                    durabilityBar(ctx, cx + 3f, y + 21f, cell - 6f, f);
                } else if (!labels.get(i).isEmpty()) {
                    TextDraw.drawCentered(ctx, labels.get(i), FontStyle.CAPTION, cx + cell * 0.5f, y + 26f, durabilityColor(f, now));
                }
            }
            return;
        }
        // A column card with a header, like Keybinds and Potions.
        float row = 18f;
        float w = Math.max(70f, 26f + (bar ? 30f : textW) + 6f);
        float h = 16f + stacks.size() * row + 2f;
        float x;
        float y;
        if (armorPosition.get().equals("Right")) {
            x = sw - w - 6f;
            y = (sh - h) * 0.5f;
        } else if (leftY + h <= sh - 6f) {
            x = 6f;
            y = leftY;
        } else {
            // No room under Keybinds and Potions: sit beside them instead of running off the screen.
            x = leftEdge > 0f ? leftEdge + 6f : 6f;
            y = sh * 0.3f;
        }
        y = MathHelper.clamp(y, 4f, Math.max(4f, sh - h - 4f));
        card(ctx, x, y, w, h, 5f);
        TextDraw.draw(ctx, "Armor", FontStyle.SMALL_MEDIUM, x + 6f, y + 11f, Theme.TEXT);
        Shapes.rect(ctx, x + 6f, y + 15f, w - 12f, 0.6f, 0f, 0x18FFFFFF);
        float ry = y + 16f;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack st = stacks.get(i);
            ctx.drawItem(st, Math.round(x + 5f), Math.round(ry + 1f));
            float f = durability(st);
            if (bar && f >= 0f) {
                durabilityBar(ctx, x + w - 6f - 30f, ry + 8f, 30f, f);
            } else if (!labels.get(i).isEmpty()) {
                TextDraw.drawRight(ctx, labels.get(i), FontStyle.CAPTION, x + w - 6f, ry + 12f, durabilityColor(f, now));
            }
            ry += row;
        }
    }

    private void renderTarget(DrawContext ctx, MinecraftClient mc, float sw, float sh, long now) {
        LivingEntity t = lastTarget;
        if (t == null) {
            return;
        }
        long age = now - lastHitAt;
        if (age > TARGET_MS || t.isRemoved() || t.getEntityWorld() != mc.world) {
            if (age > TARGET_MS + 300L) {
                lastTarget = null;
            }
            return;
        }
        float fade = Math.min(1f, Math.min(age / 150f, (TARGET_MS - age) / 300f));
        float w = 120f;
        float h = 30f;
        float x = (sw - w) * 0.5f + 70f;
        float y = sh - 92f;
        Shapes.pushAlpha(fade);
        card(ctx, x, y, w, h, 6f);
        int head = 20;
        int hx = Math.round(x + 5f);
        int hy = Math.round(y + 5f);
        if (t instanceof AbstractClientPlayerEntity p) {
            PlayerSkinDrawer.draw(ctx, p.getSkin(), hx, hy, head);
        } else {
            Shapes.rect(ctx, hx, hy, head, head, 4f, ColorUtil.fade(accent(), 0.35f));
            TextDraw.drawCentered(ctx, t.getName().getString().substring(0, 1), FontStyle.HEADING, hx + head * 0.5f, hy + 14f, Theme.TEXT);
        }
        float tx = x + 5f + head + 6f;
        float tw = w - (tx - x) - 6f;
        float hp = t.getHealth() + t.getAbsorptionAmount();
        float max = Math.max(1f, t.getMaxHealth());
        String hpText = String.format("%.1f", hp);
        TextDraw.draw(ctx, TextDraw.ellipsize(t.getName().getString(), FontStyle.SMALL_MEDIUM, tw - TextDraw.width(hpText, FontStyle.CAPTION) - 4f),
                FontStyle.SMALL_MEDIUM, tx, y + 12f, Theme.TEXT);
        TextDraw.drawRight(ctx, hpText, FontStyle.CAPTION, x + w - 6f, y + 12f, accent());
        float frac = Math.max(0f, Math.min(1f, t.getHealth() / max));
        Shapes.rect(ctx, tx, y + 18f, tw, 4f, 2f, 0x33FFFFFF);
        int a = accent();
        Shapes.gradientH(ctx, tx, y + 18f, Math.max(4f, tw * frac), 4f, 2f, ColorUtil.fade(a, 0.75f), a);
        if (t.getAbsorptionAmount() > 0f) {
            Shapes.rect(ctx, tx, y + 23.5f, Math.min(tw, tw * t.getAbsorptionAmount() / max), 1.5f, 0.75f, 0xFFFFD84F);
        }
        Shapes.popAlpha();
    }
}
