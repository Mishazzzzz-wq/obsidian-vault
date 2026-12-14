package dev.voidvisuals.ui.page;

import dev.voidvisuals.packs.Grade;
import dev.voidvisuals.packs.PackDef;
import dev.voidvisuals.packs.PackSettings;
import dev.voidvisuals.packs.Packs;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.SettingRow;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;

/**
 * Options for one pack: on/off, the tinter (Vibrant up to 5x saturation, Pale, hue shift) and, for
 * built-in packs, PvP tweaks, block recoloring or per-weapon colors. Changes regenerate the pack
 * shortly after you stop dragging.
 */
public final class PackSettingsPage extends Page {
    private static final String[] PRESETS = {"Vibrant 2x", "Vibrant 3.5x", "Vibrant 5x", "Pale", "Very Pale", "No tint"};

    private final Packs.Entry entry;
    private final PackSettings settings;
    private final SettingsList list;
    private final List<Runnable> syncs = new ArrayList<>();
    private boolean syncing;

    public PackSettingsPage(VVScreen screen, Packs.Entry entry) {
        super(screen);
        this.entry = entry;
        Packs packs = Packs.get();
        this.settings = packs.settings(entry);
        List<SettingRow> rows = new ArrayList<>();
        rows.add(SettingRow.toggle("Enabled", "Use this pack (packs stack; the top of the list wins)",
                () -> packs.enabled(entry), on -> packs.setEnabled(entry, on)));
        PackDef def = entry.def;
        if (def != null && def.kind() == PackDef.Kind.THEME) {
            rows.add(SettingRow.toggle("PvP Tweaks", "Shorter swords, small totem, clean hit particles, glass hotbar",
                    () -> settings.pvpTweaks, on -> {
                        settings.pvpTweaks = on;
                        changed();
                    }));
            rows.add(SettingRow.toggle("Recolor Blocks", "Also theme blocks (slower to load)",
                    () -> settings.blocks, on -> {
                        settings.blocks = on;
                        changed();
                    }));
        }
        if (def != null && def.kind() == PackDef.Kind.WEAPONS) {
            for (String w : PackSettings.WEAPONS) {
                String label = w.substring(0, 1).toUpperCase(Locale.ROOT) + w.substring(1);
                rows.add(SettingRow.of(screen, bind(new ColorSetting(label, label + " color", settings.weaponColors.get(w)),
                        s -> settings.weaponColors.put(w, s.get()), s -> s.set(settings.weaponColors.get(w)))));
            }
            rows.add(SettingRow.of(screen, number("Color Strength", "0 keeps the vanilla colors", settings.weaponStrength,
                    0, 1, 0.05, "", v -> settings.weaponStrength = v, () -> settings.weaponStrength)));
        }
        Grade tint = settings.tint;
        rows.add(SettingRow.of(screen, new ActionSetting("Tint Preset", "Vibrant boosts color up to 5x; Pale washes it out",
                List.of(PRESETS), "Apply", i -> {
            switch (i) {
                case 0 -> settings.vibrant(0.25f);
                case 1 -> settings.vibrant(0.625f);
                case 2 -> settings.vibrant(1f);
                case 3 -> settings.pale(0.5f);
                case 4 -> settings.pale(1f);
                default -> tint.set(new Grade());
            }
            changed();
            syncAll();
            screen.toast(PRESETS[i] + " applied to " + entry.name, false);
        })));
        rows.add(SettingRow.of(screen, number("Saturation", "1 is normal · up to 5x for Vibrant · 0 is gray", tint.saturation,
                0, 5, 0.05, "x", v -> tint.saturation = v, () -> tint.saturation)));
        rows.add(SettingRow.of(screen, number("Hue Shift", "Rotate every color around the wheel", tint.hue,
                -180, 180, 5, "°", v -> tint.hue = v, () -> tint.hue)));
        rows.add(SettingRow.of(screen, number("White Lift", "Pale: lift colors toward white", tint.pale,
                0, 1, 0.05, "", v -> tint.pale = v, () -> tint.pale)));
        if (!entry.builtin()) {
            rows.add(SettingRow.of(screen, new ActionSetting("Pack File", entry.zip.getFileName().toString(), "Open folder",
                    () -> Packs.get().openFolder())));
        }
        this.list = new SettingsList(rows);
    }

    private interface Writer<S> {
        void write(S setting);
    }

    private <S extends Setting<?>> S bind(S setting, Writer<S> toSettings, Writer<S> fromSettings) {
        setting.setOwnerListener(() -> {
            if (!syncing) {
                toSettings.write(setting);
                changed();
            }
        });
        syncs.add(() -> fromSettings.write(setting));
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
        Packs.get().settingsChanged(entry);
    }

    @Override
    public String title() {
        return entry.name;
    }

    @Override
    public String subtitle() {
        return entry.builtin() ? "Built-in pack · generated from the game's own textures" : "Imported pack · " + entry.zip.getFileName();
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        list.render(this, ctx, mouseX, mouseY, delta);
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        return list.mouseClicked(this, mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        list.mouseReleased(this, mouseX, mouseY, button);
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        list.mouseDragged(this, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (!inContent(mouseX, mouseY)) {
            return false;
        }
        list.scroll().scrollBy(amount);
        return true;
    }
}
