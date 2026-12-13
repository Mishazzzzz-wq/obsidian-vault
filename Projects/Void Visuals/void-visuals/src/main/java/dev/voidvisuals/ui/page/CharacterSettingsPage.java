package dev.voidvisuals.ui.page;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterPrefs;
import dev.voidvisuals.character.CharacterRenderer;
import dev.voidvisuals.character.Characters;
import dev.voidvisuals.character.ImportedCharacter;
import dev.voidvisuals.character.Part;
import dev.voidvisuals.cosmetic.Colorways;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Style;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * Settings for one character: wearing, colors (built-in) or tint (imported), glow, scale, armor,
 * the first-person arm and, for imported models, which vanilla part each bone follows.
 */
public final class CharacterSettingsPage extends Page {
    private final CharacterModel character;
    private final CharacterPrefs prefs;
    private final Style style;
    private final PlayerPreview preview = new PlayerPreview();
    private final SettingsList list;
    private final PillButton reset;
    private final List<Runnable> syncs = new ArrayList<>();
    private boolean syncing;

    public CharacterSettingsPage(VVScreen screen, CharacterModel character) {
        super(screen);
        this.character = character;
        this.prefs = Characters.get().prefs(character);
        this.style = prefs.style;
        preview.focus(character);
        Characters chars = Characters.get();
        List<SettingRow> rows = new ArrayList<>();
        rows.add(SettingRow.toggle("Wearing", "Play as " + character.name(),
                () -> chars.active() == character, on -> chars.setActive(on ? character : null)));
        if (!character.imported()) {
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
            rows.add(SettingRow.of(screen, bind(new ModeSetting("Material", "How the surfaces are painted",
                    style.material.label(), materials), s -> style.material = Material.values()[s.index()],
                    s -> s.set(style.material.label()))));
            rows.add(SettingRow.of(screen, bind(new ColorSetting("Primary", "Main color (armor, skin, suit)", style.primary),
                    s -> style.primary = s.get(), s -> s.set(style.primary))));
            rows.add(SettingRow.of(screen, bind(new ColorSetting("Secondary", "Second color (cloak, trim, shorts)", style.secondary),
                    s -> style.secondary = s.get(), s -> s.set(style.secondary))));
            rows.add(SettingRow.of(screen, bind(new ColorSetting("Accent", "Eyes, lights and glowing details", style.accent),
                    s -> style.accent = s.get(), s -> s.set(style.accent))));
            rows.add(SettingRow.of(screen, number("Opacity", "How solid it looks", style.opacity, 0.05, 1, 0.05, "",
                    v -> style.opacity = v, () -> style.opacity)));
            rows.add(SettingRow.of(screen, number("Animation Speed", "Idle motion (cloaks, eyes, lights)", style.speed, 0, 3, 0.05, "x",
                    v -> style.speed = v, () -> style.speed)));
        } else {
            rows.add(SettingRow.of(screen, bind(new ColorSetting("Tint", "Color mixed into the model's texture", style.primary),
                    s -> style.primary = s.get(), s -> s.set(style.primary))));
            rows.add(SettingRow.of(screen, number("Tint Strength", "0 keeps the texture's own colors", prefs.tintStrength, 0, 1, 0.05, "",
                    v -> prefs.tintStrength = v, () -> prefs.tintStrength)));
        }
        rows.add(SettingRow.of(screen, number("Glow", "Glow strength; also keeps it bright in the dark", style.glow, 0, 1, 0.05, "",
                v -> style.glow = v, () -> style.glow)));
        rows.add(SettingRow.of(screen, number("Scale", "Size of the character (your hitbox does not change)", style.scale, 0.5, 1.5, 0.05, "x",
                v -> style.scale = v, () -> style.scale)));
        rows.add(SettingRow.toggle("Keep Armor", "Still draw your vanilla armor over the character",
                () -> prefs.keepArmor, on -> {
                    prefs.keepArmor = on;
                    changed();
                }));
        rows.add(SettingRow.of(screen, bind(new ModeSetting("First-Person Arm", "What your hand looks like in first person",
                CharacterRenderer.FIRST_PERSON_MODES[prefs.firstPerson], Arrays.asList(CharacterRenderer.FIRST_PERSON_MODES)),
                s -> prefs.firstPerson = s.index(), s -> s.set(CharacterRenderer.FIRST_PERSON_MODES[prefs.firstPerson]))));
        if (character instanceof ImportedCharacter ic) {
            // Bone mapping editor: one row per bone.
            List<String> options = new ArrayList<>();
            options.add("Auto");
            for (Part p : Part.values()) {
                options.add(p.label());
            }
            for (ImportedCharacter.Bone bone : ic.bones()) {
                String guess = bone.guessed.label();
                Part current = prefs.boneOverrides.get(bone.name);
                String desc = "Which part this bone follows · Auto picks “" + guess + "” from its name";
                rows.add(SettingRow.of(screen, bind(new ModeSetting("Bone: " + bone.name, desc,
                        current == null ? "Auto" : current.label(), options), s -> {
                    if (s.index() == 0) {
                        prefs.boneOverrides.remove(bone.name);
                    } else {
                        prefs.boneOverrides.put(bone.name, Part.values()[s.index() - 1]);
                    }
                }, s -> {
                    Part p = prefs.boneOverrides.get(bone.name);
                    s.set(p == null ? "Auto" : p.label());
                })));
            }
            rows.add(SettingRow.of(screen, new ActionSetting("Model File", ic.source().getFileName() + " · "
                    + ic.quadCount() + " faces", "Open folder", () -> Characters.get().openFolder())));
        }
        this.list = new SettingsList(rows);
        this.reset = new PillButton("Reset to default", PillButton.Kind.NEUTRAL, () -> {
            Characters.get().resetPrefs(character);
            screen.navigate(new CharacterSettingsPage(screen, character));
            screen.toast(character.name() + " reset", false);
        }).icon((ctx, cx, cy, color) -> Icons.reset(ctx, cx, cy, 9f, color));
    }

    private interface Writer<S> {
        void write(S setting);
    }

    private <S extends Setting<?>> S bind(S setting, Writer<S> toPrefs, Writer<S> fromPrefs) {
        setting.setOwnerListener(() -> {
            if (!syncing) {
                toPrefs.write(setting);
                changed();
            }
        });
        syncs.add(() -> fromPrefs.write(setting));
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
        Characters.get().markDirty();
    }

    @Override
    public String title() {
        return character.name();
    }

    @Override
    public String subtitle() {
        return (character.imported() ? "Imported character" : "Built-in character") + " · only you can see this";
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
        float pw = Math.max(110f, Math.min(190f, contentWidth * 0.34f));
        preview.setBounds(contentX, contentY, pw, contentHeight);
        contentX += pw + 12f;
        contentWidth -= pw + 12f;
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
