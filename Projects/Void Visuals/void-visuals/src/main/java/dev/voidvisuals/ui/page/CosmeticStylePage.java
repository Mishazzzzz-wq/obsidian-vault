package dev.voidvisuals.ui.page;

import dev.voidvisuals.cosmetic.CapeImages;
import dev.voidvisuals.cosmetic.Colorways;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.cosmetic.Wardrobe;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.PlayerPreview;
import dev.voidvisuals.ui.widget.SettingRow;
import dev.voidvisuals.ui.widget.Widget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * Restyles one cosmetic: colorway presets, material, three colors, opacity, glow, scale, offset and
 * animation speed, with the live preview on the left. Changes apply instantly and autosave.
 */
public final class CosmeticStylePage extends Page {
    private final Cosmetic cosmetic;
    private final Style style;
    private final PlayerPreview preview = new PlayerPreview();
    private final SettingsList list;
    private final PillButton reset;
    private final List<Runnable> syncs = new ArrayList<>();
    private boolean syncing;
    private float previewWidth;

    public CosmeticStylePage(VVScreen screen, Cosmetic cosmetic) {
        super(screen);
        this.cosmetic = cosmetic;
        this.style = Wardrobe.get().style(cosmetic);
        List<SettingRow> rows = new ArrayList<>();
        rows.add(SettingRow.toggle("Wearing", "Equip or take off " + cosmetic.name(),
                () -> Wardrobe.get().isEquipped(cosmetic), on -> {
                    if (on != Wardrobe.get().isEquipped(cosmetic)) {
                        Wardrobe.get().toggle(cosmetic);
                    }
                }));
        List<String> presetNames = new ArrayList<>();
        Colorways.ALL.forEach(c -> presetNames.add(c.name()));
        rows.add(SettingRow.of(screen, new ActionSetting("Colorway", "Apply a preset palette and material",
                presetNames, "Apply", i -> {
            Colorways.ALL.get(i).applyTo(style);
            changed();
            syncAll();
            screen.toast(Colorways.ALL.get(i).name() + " applied", false);
        })));
        List<String> materials = new ArrayList<>();
        for (Material m : Material.values()) {
            materials.add(m.label());
        }
        ModeSetting material = bind(new ModeSetting("Material", "Solid, metallic, glass, glow, gradient, rainbow, galaxy, holo or outline",
                style.material.label(), materials), s -> style.material = Material.values()[s.index()],
                s -> s.set(style.material.label()));
        rows.add(SettingRow.of(screen, material));
        rows.add(SettingRow.of(screen, bind(new ColorSetting("Primary", "Main color", style.primary),
                s -> style.primary = s.get(), s -> s.set(style.primary))));
        rows.add(SettingRow.of(screen, bind(new ColorSetting("Secondary", "Gradient middle / shadow color", style.secondary),
                s -> style.secondary = s.get(), s -> s.set(style.secondary))));
        rows.add(SettingRow.of(screen, bind(new ColorSetting("Accent", "Highlights, stars and gradient end", style.accent),
                s -> style.accent = s.get(), s -> s.set(style.accent))));
        rows.add(SettingRow.of(screen, number("Opacity", "How solid it looks", style.opacity, 0.05, 1, 0.05, "",
                v -> style.opacity = v, () -> style.opacity)));
        rows.add(SettingRow.of(screen, number("Glow", "Strength of glow sprites and sparkles", style.glow, 0, 1, 0.05, "",
                v -> style.glow = v, () -> style.glow)));
        rows.add(SettingRow.of(screen, number("Scale", "Size", style.scale, 0.5, 2, 0.05, "x",
                v -> style.scale = v, () -> style.scale)));
        rows.add(SettingRow.of(screen, number("Offset X", "Move left / right", style.offsetX, -0.5, 0.5, 0.01, "",
                v -> style.offsetX = v, () -> style.offsetX)));
        rows.add(SettingRow.of(screen, number("Offset Y", "Move up / down", style.offsetY, -0.5, 0.5, 0.01, "",
                v -> style.offsetY = v, () -> style.offsetY)));
        rows.add(SettingRow.of(screen, number("Offset Z", "Move forward / back", style.offsetZ, -0.5, 0.5, 0.01, "",
                v -> style.offsetZ = v, () -> style.offsetZ)));
        rows.add(SettingRow.of(screen, number("Animation Speed", "How fast it moves", style.speed, 0, 3, 0.05, "x",
                v -> style.speed = v, () -> style.speed)));
        if (cosmetic.id().equals("cape_custom")) {
            List<String> files = new ArrayList<>();
            CapeImages.files().forEach(p -> files.add(p.getFileName().toString()));
            if (files.isEmpty()) {
                files.add("No images yet");
            }
            rows.add(SettingRow.of(screen, new ActionSetting("Image", "PNG files in config/voidvisuals/capes/",
                    files, "Use", i -> {
                style.variant = i;
                changed();
            })));
            rows.add(SettingRow.of(screen, new ActionSetting("Capes Folder", "Drop PNG capes here (64x32 cape layout or any image)",
                    "Open", () -> Util.getOperatingSystem().open(CapeImages.directory().toFile()))));
        }
        this.list = new SettingsList(rows);
        this.reset = new PillButton("Reset to default", PillButton.Kind.NEUTRAL, () -> {
            Wardrobe.get().resetStyle(cosmetic);
            style.set(cosmetic.defaults());
            syncAll();
            screen.toast(cosmetic.name() + " reset", false);
        }).icon((ctx, cx, cy, color) -> Icons.reset(ctx, cx, cy, 9f, color));
    }

    private interface Writer<S> {
        void write(S setting);
    }

    private <S extends Setting<?>> S bind(S setting, Writer<S> toStyle, Writer<S> fromStyle) {
        setting.setOwnerListener(() -> {
            if (!syncing) {
                toStyle.write(setting);
                changed();
            }
        });
        syncs.add(() -> fromStyle.write(setting));
        return setting;
    }

    private interface FloatSink {
        void set(float v);
    }

    private interface FloatSource {
        float get();
    }

    private NumberSetting number(String name, String desc, float value, double min, double max, double step, String suffix,
                                 FloatSink sink, FloatSource source) {
        NumberSetting s = new NumberSetting(name, desc, value, min, max, step);
        if (!suffix.isEmpty()) {
            s.suffix(suffix);
        }
        return bind(s, n -> sink.set(n.get().floatValue()), n -> n.set((double) source.get()));
    }

    private void syncAll() {
        syncing = true;
        syncs.forEach(Runnable::run);
        syncing = false;
    }

    private void changed() {
        Wardrobe.get().markDirty();
    }

    @Override
    public String title() {
        return cosmetic.name();
    }

    @Override
    public String subtitle() {
        return cosmetic.slot().label() + " · only you can see this";
    }

    @Override
    protected Widget headerWidget() {
        return reset;
    }

    @Override
    protected float headerWidgetWidth() {
        return reset.preferredWidth();
    }

    @Override
    public void layout(float leftEdge, float panelW, float panelH) {
        super.layout(leftEdge, panelW, panelH);
        previewWidth = Math.max(110f, Math.min(190f, contentWidth * 0.34f));
        preview.setBounds(contentX, contentY, previewWidth, contentHeight);
        contentX += previewWidth + 12f;
        contentWidth -= previewWidth + 12f;
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        preview.render(ctx, mouseX, mouseY, delta);
        list.render(this, ctx, mouseX, mouseY, delta);
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        return preview.mouseClicked(mouseX, mouseY, button) || list.mouseClicked(this, mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        preview.mouseReleased(mouseX, mouseY, button);
        list.mouseReleased(this, mouseX, mouseY, button);
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        preview.mouseDragged(mouseX, mouseY, button);
        list.mouseDragged(this, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (preview.mouseScrolled(mouseX, mouseY, amount)) {
            return true;
        }
        if (!inContent(mouseX, mouseY)) {
            return false;
        }
        list.scroll().scrollBy(amount);
        return true;
    }
}
