package dev.voidvisuals.ui.page;

import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.SettingRow;
import dev.voidvisuals.ui.widget.Widget;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Every setting of one module as rows, plus its Enabled switch and "Reset to default". */
public final class ModuleSettingsPage extends Page {
    private final Module module;
    private final SettingsList list;
    private final PillButton reset;

    public ModuleSettingsPage(VVScreen screen, Module module) {
        super(screen);
        this.module = module;
        List<SettingRow> rows = new ArrayList<>();
        rows.add(SettingRow.toggle("Enabled", "Turn " + module.name() + " on or off", module::isSwitchedOn, module::setEnabled));
        for (Module part : module.parts()) {
            rows.add(SettingRow.part(part, () -> screen.navigate(new ModuleSettingsPage(screen, part))));
        }
        for (Setting<?> setting : module.settings()) {
            rows.add(SettingRow.of(screen, setting));
        }
        this.list = new SettingsList(rows);
        this.reset = new PillButton("Reset to default", PillButton.Kind.NEUTRAL, () -> {
            module.resetSettings();
            screen.toast(module.name() + " reset to defaults", false);
        });
    }

    /** Opens the page scrolled to one setting, which flashes briefly (used by global search). */
    public ModuleSettingsPage(VVScreen screen, Module module, String focusLabel) {
        this(screen, module);
        if (focusLabel != null) {
            list.focus(focusLabel);
        }
    }

    @Override
    public String title() {
        return module.name();
    }

    @Override
    public String subtitle() {
        Module parent = module.parent();
        return parent != null && !parent.isEnabled() ? parent.name() + " is off, so this is too" : module.description();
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
