package dev.voidvisuals.ui.page;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.UiSettings;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.SettingRow;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Menu preferences: accent, blur, animation speed, GUI scale, menu key, reset everything. */
public final class SettingsPage extends Page {
    private final SettingsList list;
    private long confirmUntil;

    public SettingsPage(VVScreen screen) {
        super(screen);
        UiSettings ui = VoidVisuals.config().ui();
        List<SettingRow> rows = new ArrayList<>();
        for (Setting<?> setting : ui.all()) {
            rows.add(SettingRow.of(screen, setting));
        }
        PillButton reset = new PillButton(() -> UiClock.nowMs() < confirmUntil ? "Click to confirm" : "Reset everything",
                PillButton.Kind.DANGER, this::resetEverything);
        rows.add(SettingRow.button("Reset everything", "Every module and menu setting back to default. Saved configs are kept.", reset));
        this.list = new SettingsList(rows);
    }

    private void resetEverything() {
        if (UiClock.nowMs() >= confirmUntil) {
            confirmUntil = UiClock.nowMs() + 3000L;
            return;
        }
        confirmUntil = 0L;
        for (Module module : VoidVisuals.modules().all()) {
            module.resetSettings();
            module.setEnabled(module.defaultEnabled());
        }
        VoidVisuals.config().ui().resetToDefaults();
        VoidVisuals.config().markDirty();
        screen.toast("Everything reset to defaults", false);
    }

    @Override
    public String title() {
        return "Settings";
    }

    @Override
    public String subtitle() {
        return "Menu look and behaviour";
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
        list.mouseDragged(this, mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        list.scroll().scrollBy(amount);
        return true;
    }

    /** Scrolls to and highlights one setting row (global search). */
    public SettingsPage focus(String label) {
        list.focus(label);
        return this;
    }
}
