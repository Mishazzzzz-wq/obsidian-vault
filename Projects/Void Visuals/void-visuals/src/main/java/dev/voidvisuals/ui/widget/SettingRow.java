package dev.voidvisuals.ui.widget;

import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.setting.TextSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.page.BlockListPage;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * One row of a settings page: label and description on the left, the matching control on the
 * right (or underneath, for sliders and the color picker). Rows whose setting is hidden by a
 * {@code visibleWhen} condition collapse with an animation instead of popping out.
 */
public final class SettingRow extends Widget {
    private static final FontStyle LABEL = FontStyle.LABEL;
    private static final FontStyle DESC = FontStyle.SMALL;
    private static final float PAD_X = 2f;
    private static final float TOP = 9f;
    private static final float BASE_WITH_DESC = 40f;
    private static final float BASE_NO_DESC = 31f;
    private static final float SLIDER_EXTRA = 16f;

    private enum Kind { TOGGLE, SLIDER, SEGMENTED, CYCLER, COLOR, KEYBIND, TEXT, ACTION, PART }

    private final String label;
    private final String description;
    private final BooleanSupplier visible;
    private final Kind kind;
    private final Widget control;
    private final Widget secondary;
    private final NumberSetting number;
    private final ColorSetting color;
    private final ColorPicker picker;
    private final Animation visibility;
    private final Animation expand = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
    private final Animation swatchHover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
    private boolean expanded;
    private boolean last;

    private SettingRow(String label, String description, BooleanSupplier visible, Kind kind, Widget control,
                       Widget secondary, NumberSetting number, ColorSetting color, ColorPicker picker) {
        this.label = label;
        this.description = description == null ? "" : description;
        this.visible = visible;
        this.kind = kind;
        this.control = control;
        this.secondary = secondary;
        this.number = number;
        this.color = color;
        this.picker = picker;
        this.visibility = new Animation(visible.getAsBoolean() ? 1f : 0f, 200f, Easing.EASE_OUT_CUBIC);
    }

    /** A plain on/off row not backed by a {@link Setting} (e.g. the module's own Enabled switch). */
    public static SettingRow toggle(String label, String description, BooleanSupplier getter, Consumer<Boolean> setter) {
        return new SettingRow(label, description, () -> true, Kind.TOGGLE, new ToggleSwitch(getter, setter),
                null, null, null, null);
    }

    /** The switch of one part of a module, with a button that opens the part's own settings. */
    public static SettingRow part(Module part, Runnable openSettings) {
        PillButton edit = part.settings().isEmpty() ? null : new PillButton("Edit", PillButton.Kind.NEUTRAL, openSettings);
        return new SettingRow(part.name(), part.description(), () -> true, Kind.PART,
                new ToggleSwitch(part::isSwitchedOn, part::setEnabled), edit, null, null, null);
    }

    /** A row that only holds a button. */
    public static SettingRow button(String label, String description, PillButton button) {
        return new SettingRow(label, description, () -> true, Kind.ACTION, button, null, null, null, null);
    }

    /** Builds the right control for any setting type. */
    public static SettingRow of(UiHost host, Setting<?> setting) {
        String name = setting.name();
        String desc = setting.description();
        BooleanSupplier vis = setting::isVisible;
        if (setting instanceof BooleanSetting b) {
            return new SettingRow(name, desc, vis, Kind.TOGGLE, new ToggleSwitch(b::get, b::set), null, null, null, null);
        }
        if (setting instanceof NumberSetting n) {
            return new SettingRow(name, desc, vis, Kind.SLIDER, new SliderControl(n), null, n, null, null);
        }
        if (setting instanceof ModeSetting m) {
            boolean segmented = m.modes().size() <= 3 && SegmentedControl.preferredWidth(m) <= 210f;
            Widget w = segmented
                    ? new SegmentedControl(m)
                    : new CyclerControl(m.modes(), m::index, i -> m.set(m.modes().get(i)));
            return new SettingRow(name, desc, vis, segmented ? Kind.SEGMENTED : Kind.CYCLER, w, null, null, null, null);
        }
        if (setting instanceof ColorSetting c) {
            return new SettingRow(name, desc, vis, Kind.COLOR, null, null, null, c, new ColorPicker(host, c));
        }
        if (setting instanceof KeybindSetting k) {
            return new SettingRow(name, desc, vis, Kind.KEYBIND, new KeybindButton(host, k::get, k::set), null, null, null, null);
        }
        if (setting instanceof TextSetting t) {
            TextField field = new TextField(host, "Type here…", 64).onChange(t::set);
            field.setText(t.get());
            return new SettingRow(name, desc, vis, Kind.TEXT, field, null, null, null, null);
        }
        if (setting instanceof ActionSetting a) {
            PillButton button = new PillButton(a.buttonLabel(), PillButton.Kind.NEUTRAL, a::run);
            Widget cycler = a.options().isEmpty() ? null : new CyclerControl(a.options(), a::get, a::set);
            return new SettingRow(name, desc, vis, Kind.ACTION, button, cycler, null, null, null);
        }
        if (setting instanceof BlockListSetting b && host instanceof VVScreen screen) {
            PillButton button = new PillButton(() -> "Edit (" + b.get().size() + ")", PillButton.Kind.NEUTRAL,
                    () -> screen.navigate(new BlockListPage(screen, b)));
            return new SettingRow(name, desc, vis, Kind.ACTION, button, null, null, null, null);
        }
        throw new IllegalArgumentException("No row for setting type " + setting.getClass().getSimpleName());
    }

    public void setLast(boolean last) {
        this.last = last;
    }

    private float baseHeight() {
        return description.isEmpty() ? BASE_NO_DESC : BASE_WITH_DESC;
    }

    /** Full height when visible, before the visibility collapse is applied. */
    private float naturalHeight() {
        float h = baseHeight();
        if (kind == Kind.SLIDER) {
            h += SLIDER_EXTRA;
        } else if (kind == Kind.COLOR) {
            h += expand.get() * (ColorPicker.HEIGHT + 4f);
        }
        return h;
    }

    /** Current animated height; the page stacks rows with this every frame. */
    public float animatedHeight() {
        visibility.animateTo(visible.getAsBoolean() ? 1f : 0f);
        return naturalHeight() * visibility.get();
    }

    public boolean isShown() {
        return visibility.get() > 0.001f;
    }

    /** Positions the row and its controls; call after setting bounds each frame. */
    private void layoutControls() {
        float base = baseHeight();
        float right = x + width - PAD_X;
        float midY = y + base * 0.5f;
        switch (kind) {
            case TOGGLE -> control.setBounds(right - ToggleSwitch.WIDTH, midY - ToggleSwitch.HEIGHT * 0.5f,
                    ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
            case SLIDER -> control.setBounds(x + PAD_X + 4f, y + base - 4f, width - PAD_X * 2f - 8f, 12f);
            case SEGMENTED -> {
                float w = Math.min(SegmentedControl.preferredWidth(((SegmentedControl) control).setting()), width * 0.6f);
                control.setBounds(right - w, midY - SegmentedControl.HEIGHT * 0.5f, w, SegmentedControl.HEIGHT);
            }
            case CYCLER -> {
                CyclerControl c = (CyclerControl) control;
                float w = Math.min(Math.max(110f, cyclerWidth), width * 0.55f);
                c.setBounds(right - w, midY - CyclerControl.HEIGHT * 0.5f, w, CyclerControl.HEIGHT);
            }
            case KEYBIND -> {
                float w = ((KeybindButton) control).preferredWidth();
                control.setBounds(right - w, midY - KeybindButton.HEIGHT * 0.5f, w, KeybindButton.HEIGHT);
            }
            case TEXT -> control.setBounds(right - 150f, midY - 10f, 150f, 20f);
            case ACTION -> {
                PillButton b = (PillButton) control;
                float bw = Math.max(64f, b.preferredWidth());
                b.setBounds(right - bw, midY - PillButton.HEIGHT * 0.5f, bw, PillButton.HEIGHT);
                if (secondary != null) {
                    float cw = Math.min(140f, width * 0.4f);
                    secondary.setBounds(right - bw - 6f - cw, midY - CyclerControl.HEIGHT * 0.5f, cw, CyclerControl.HEIGHT);
                }
            }
            case PART -> {
                control.setBounds(right - ToggleSwitch.WIDTH, midY - ToggleSwitch.HEIGHT * 0.5f, ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
                if (secondary != null) {
                    float bw = ((PillButton) secondary).preferredWidth();
                    secondary.setBounds(right - ToggleSwitch.WIDTH - 8f - bw, midY - PillButton.HEIGHT * 0.5f, bw, PillButton.HEIGHT);
                }
            }
            case COLOR -> picker.setBounds(x + PAD_X + 4f, y + base, width - PAD_X * 2f - 8f, ColorPicker.HEIGHT);
            default -> {
            }
        }
    }

    private float cyclerWidth = -1f;

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        if (!isShown()) {
            return;
        }
        if (kind == Kind.CYCLER && cyclerWidth < 0f && control instanceof CyclerControl) {
            cyclerWidth = CyclerControl.preferredWidth(((CyclerControl) control).options());
        }
        layoutControls();
        float vis = visibility.get();
        boolean clip = vis < 1f || expand.isRunning();
        if (clip) {
            ctx.enableScissor((int) Math.floor(x - 8f), (int) Math.floor(y), (int) Math.ceil(x + width + 8f), (int) Math.ceil(y + height));
        }
        Shapes.pushAlpha(vis);

        float textRight = x + width - PAD_X - controlReserve() - 10f;
        float labelBaseline = y + TOP + LABEL.capHeight();
        TextDraw.draw(ctx, TextDraw.ellipsize(label, LABEL, textRight - x - PAD_X), LABEL, x + PAD_X, labelBaseline, Theme.TEXT);
        if (!description.isEmpty()) {
            float descRight = kind == Kind.SLIDER ? x + width - PAD_X - 40f : textRight;
            TextDraw.draw(ctx, TextDraw.ellipsize(description, DESC, descRight - x - PAD_X), DESC, x + PAD_X,
                    labelBaseline + 11.5f, Theme.SUBTEXT);
        }

        switch (kind) {
            case SLIDER -> {
                TextDraw.drawRight(ctx, SliderControl.format(number), FontStyle.SMALL_MEDIUM, x + width - PAD_X, labelBaseline, 0xFFDDD2B8);
                control.render(ctx, mouseX, mouseY, delta);
            }
            case COLOR -> renderColor(ctx, mouseX, mouseY, delta);
            default -> {
                if (secondary != null) {
                    secondary.render(ctx, mouseX, mouseY, delta);
                }
                control.render(ctx, mouseX, mouseY, delta);
            }
        }

        if (!last) {
            Shapes.rect(ctx, x, y + height - 1f, width, 1f, 0f, Theme.HAIRLINE);
        }
        Shapes.popAlpha();
        if (clip) {
            ctx.disableScissor();
        }
    }

    private float controlReserve() {
        return switch (kind) {
            case TOGGLE -> ToggleSwitch.WIDTH;
            case SLIDER -> 0f;
            case SEGMENTED, CYCLER, KEYBIND, TEXT -> control.width();
            case PART -> ToggleSwitch.WIDTH + (secondary != null ? secondary.width() + 8f : 0f);
            case ACTION -> control.width() + (secondary != null ? secondary.width() + 6f : 0f);
            case COLOR -> 92f;
        };
    }

    private float swatchX() {
        return x + width - PAD_X - 26f;
    }

    private float swatchY() {
        return y + baseHeight() * 0.5f - 8f;
    }

    private void renderColor(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float sx = swatchX();
        float sy = swatchY();
        boolean over = mouseX >= sx - 64f && mouseX < sx + 26f && mouseY >= sy && mouseY < sy + 16f;
        swatchHover.animateTo(over ? 1f : 0f);
        int c = color.resolved();
        ColorPicker.swatch(ctx, sx, sy, 26f, 16f, 5f, c);
        String hexText = color.chroma() ? "Chroma" : ColorSetting.toHex(color.get());
        int textColor = ColorUtil.lerp(Theme.SUBTEXT, Theme.TEXT, Math.max(swatchHover.get(), expand.get()));
        TextDraw.drawRight(ctx, hexText, FontStyle.SMALL_MEDIUM, sx - 7f, TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, sy + 8f), textColor);
        float e = expand.get();
        if (e > 0.001f) {
            Shapes.pushAlpha(e);
            picker.render(ctx, mouseX, mouseY, delta);
            Shapes.popAlpha();
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!isShown() || visibility.target() < 1f) {
            return false;
        }
        if (kind == Kind.COLOR) {
            float sx = swatchX();
            float sy = swatchY();
            if (mouseX >= sx - 64f && mouseX < sx + 26f && mouseY >= sy && mouseY < sy + 16f) {
                expanded = !expanded;
                expand.animateTo(expanded ? 1f : 0f);
                return true;
            }
            return expanded && picker.mouseClicked(mouseX, mouseY, button);
        }
        if (secondary != null && secondary.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return control.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        if (kind == Kind.COLOR) {
            picker.mouseReleased(mouseX, mouseY, button);
        } else {
            control.mouseReleased(mouseX, mouseY, button);
            if (secondary != null) {
                secondary.mouseReleased(mouseX, mouseY, button);
            }
        }
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        if (kind == Kind.COLOR) {
            if (expanded) {
                picker.mouseDragged(mouseX, mouseY, button);
            }
        } else {
            control.mouseDragged(mouseX, mouseY, button);
        }
    }

    /** Text shown in search and used to match the row against queries. */
    public String label() {
        return label;
    }
}
