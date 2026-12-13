package dev.voidvisuals.ui.page;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.ConfigManager;
import dev.voidvisuals.config.SavedConfigs;
import dev.voidvisuals.config.ShareCodes;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.KeybindButton;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * "Configs, Save and share setups": save the current module state under a name, import a share
 * code from the clipboard, and load / copy / delete / bind saved setups.
 */
public final class ConfigsPage extends Page {
    private static final float BAR_HEIGHT = 24f;
    private static final float ENTRY_HEIGHT = 42f;
    private static final float ENTRY_GAP = 6f;

    private final TextField nameField;
    private final PillButton save;
    private final PillButton importCode;
    private final ScrollView scroll = new ScrollView();
    private final List<EntryRow> rows = new ArrayList<>();
    private List<SavedConfigs.Entry> shownEntries = List.of();

    public ConfigsPage(VVScreen screen) {
        super(screen);
        this.nameField = new TextField(screen, "Config name", 32).onSubmit(s -> saveCurrent());
        this.save = new PillButton("Save", PillButton.Kind.ACCENT, this::saveCurrent)
                .icon((ctx, cx, cy, color) -> Icons.plus(ctx, cx, cy, 7f, 1.5f, color));
        this.importCode = new PillButton("Import code", PillButton.Kind.NEUTRAL, this::importFromClipboard);
    }

    @Override
    public String title() {
        return "Configs";
    }

    @Override
    public String subtitle() {
        return "Save and share setups";
    }

    private static ConfigManager config() {
        return VoidVisuals.config();
    }

    private void saveCurrent() {
        String name = nameField.text().trim();
        if (name.isEmpty()) {
            screen.toast("Type a name first", true);
            screen.requestFocus(nameField);
            return;
        }
        boolean existed = config().saved().contains(name);
        config().saved().put(name, ConfigManager.snapshotModules(VoidVisuals.modules()));
        config().markDirty();
        nameField.setText("");
        screen.releaseFocus(nameField);
        screen.toast((existed ? "Updated “" : "Saved “") + name + "”", false);
    }

    private void importFromClipboard() {
        String clipboard = MinecraftClient.getInstance().keyboard.getClipboard();
        try {
            JsonObject payload = ShareCodes.decode(clipboard);
            JsonElement nameEl = payload.get("name");
            String base = nameEl != null && nameEl.isJsonPrimitive() ? nameEl.getAsString().trim() : "";
            if (base.isEmpty() || base.length() > 32) {
                base = "Imported";
            }
            String name = config().saved().uniqueName(base);
            config().saved().put(name, payload.getAsJsonObject("modules"));
            config().markDirty();
            screen.toast("Imported “" + name + "”", false);
        } catch (IllegalArgumentException e) {
            screen.toast(e.getMessage(), true);
        }
    }

    /** Rebuilds the row widgets when the saved list changed (save, import, delete). */
    private void syncRows() {
        List<SavedConfigs.Entry> entries = config().saved().entries();
        if (entries.equals(shownEntries)) {
            return;
        }
        Map<SavedConfigs.Entry, EntryRow> existing = new java.util.IdentityHashMap<>();
        for (EntryRow row : rows) {
            existing.put(row.entry, row);
        }
        rows.clear();
        for (SavedConfigs.Entry entry : entries) {
            EntryRow row = existing.get(entry);
            rows.add(row != null ? row : new EntryRow(entry));
        }
        shownEntries = List.copyOf(entries);
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        syncRows();
        // Top bar: name field, Save, Import code.
        float importW = importCode.preferredWidth();
        float saveW = Math.max(62f, save.preferredWidth());
        float fieldW = contentWidth - importW - saveW - 12f;
        nameField.setBounds(contentX, contentY, fieldW, BAR_HEIGHT);
        save.setBounds(contentX + fieldW + 6f, contentY, saveW, BAR_HEIGHT);
        importCode.setBounds(contentX + fieldW + saveW + 12f, contentY, importW, BAR_HEIGHT);
        nameField.render(ctx, mouseX, mouseY, delta);
        save.render(ctx, mouseX, mouseY, delta);
        importCode.render(ctx, mouseX, mouseY, delta);

        float captionY = contentY + BAR_HEIGHT + 20f;
        TextDraw.draw(ctx, "SAVED CONFIGS", FontStyle.CAPTION, contentX + 2f, captionY, Theme.SUBTEXT);
        float listTop = captionY + 8f;
        float listHeight = contentY + contentHeight - listTop;

        float total = rows.isEmpty() ? 0f : rows.size() * (ENTRY_HEIGHT + ENTRY_GAP) - ENTRY_GAP;
        scroll.setSizes(total + 4f, listHeight);
        scroll.update();
        float offset = scroll.offset();
        boolean over = overList(mouseX, mouseY, listTop, listHeight);
        float lx = over ? mouseX : -10000f;
        float ly = over ? mouseY - listTop + offset : -10000f;

        ctx.enableScissor((int) (contentX - 8f), (int) listTop, (int) Math.ceil(contentX + contentWidth + 8f),
                (int) Math.ceil(listTop + listHeight));
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(0f, listTop - offset);
        float y = 2f;
        for (EntryRow row : rows) {
            row.render(ctx, contentX, y, contentWidth, lx, ly, delta);
            y += ENTRY_HEIGHT + ENTRY_GAP;
        }
        m.popMatrix();
        if (rows.isEmpty()) {
            TextDraw.drawCentered(ctx, "No saved configs yet. Name your setup and press Save.", FontStyle.SMALL,
                    contentX + contentWidth * 0.5f, listTop + 34f, Theme.SUBTEXT);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, listTop, over);
    }

    private boolean overList(float mouseX, float mouseY, float listTop, float listHeight) {
        return mouseX >= contentX - 6f && mouseX < contentX + contentWidth + 6f && mouseY >= listTop && mouseY < listTop + listHeight;
    }

    private float listTop() {
        return contentY + BAR_HEIGHT + 28f;
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (nameField.mouseClicked(mouseX, mouseY, button) || save.mouseClicked(mouseX, mouseY, button)
                || importCode.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        float top = listTop();
        if (!overList(mouseX, mouseY, top, contentY + contentHeight - top)) {
            return false;
        }
        float ly = mouseY - top + scroll.offset();
        for (EntryRow row : rows) {
            if (row.mouseClicked(mouseX, ly, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        save.mouseReleased(mouseX, mouseY, button);
        importCode.mouseReleased(mouseX, mouseY, button);
        float ly = mouseY - listTop() + scroll.offset();
        for (EntryRow row : List.copyOf(rows)) {
            row.mouseReleased(mouseX, ly, button);
        }
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        nameField.mouseDragged(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        scroll.scrollBy(amount);
        return true;
    }

    /** One saved config: name, module count, load keybind and actions. */
    private final class EntryRow {
        final SavedConfigs.Entry entry;
        final KeybindButton key;
        final PillButton load;
        final PillButton copy;
        final PillButton delete;
        final Animation hover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
        final Animation appear = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
        long confirmUntil;
        float x;
        float y;
        float w;

        EntryRow(SavedConfigs.Entry entry) {
            this.entry = entry;
            this.key = new KeybindButton(screen, entry::key, k -> {
                entry.setKey(k);
                config().markDirty();
            });
            this.load = new PillButton("Load", PillButton.Kind.ACCENT, () -> {
                ConfigManager.applyModules(VoidVisuals.modules(), entry.modules());
                config().markDirty();
                screen.toast("Loaded “" + entry.name() + "”", false);
            });
            this.copy = new PillButton("Copy code", PillButton.Kind.NEUTRAL, () -> {
                String code = ShareCodes.encode(SavedConfigs.sharePayload(entry));
                MinecraftClient.getInstance().keyboard.setClipboard(code);
                screen.toast("Share code copied", false);
            });
            this.delete = new PillButton(() -> UiClock.nowMs() < confirmUntil ? "Confirm" : "Delete",
                    PillButton.Kind.DANGER, () -> {
                if (UiClock.nowMs() < confirmUntil) {
                    config().saved().remove(entry);
                    config().markDirty();
                    screen.toast("Deleted “" + entry.name() + "”", false);
                } else {
                    confirmUntil = UiClock.nowMs() + 3000L;
                }
            });
            appear.animateTo(1f);
        }

        int enabledCount() {
            int n = 0;
            for (Map.Entry<String, JsonElement> e : entry.modules().entrySet()) {
                if (e.getValue().isJsonObject()) {
                    JsonElement enabled = e.getValue().getAsJsonObject().get("enabled");
                    if (enabled != null && enabled.isJsonPrimitive() && enabled.getAsBoolean()) {
                        n++;
                    }
                }
            }
            return n;
        }

        void render(DrawContext ctx, float rx, float ry, float rw, float mouseX, float mouseY, float delta) {
            x = rx;
            y = ry;
            w = rw;
            boolean over = mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + ENTRY_HEIGHT;
            hover.animateTo(over ? 1f : 0f);
            float a = appear.get();
            Shapes.pushAlpha(a);
            float slide = (1f - a) * 6f;
            Shapes.rect(ctx, rx, ry + slide, rw, ENTRY_HEIGHT, Theme.CARD_RADIUS, ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, hover.get()));
            Shapes.outline(ctx, rx, ry + slide, rw, ENTRY_HEIGHT, Theme.CARD_RADIUS, 1f, 0x0DFFFFFF);

            float bh = 20f;
            float by = ry + slide + (ENTRY_HEIGHT - bh) * 0.5f;
            float right = rx + rw - 10f;
            float dw = Math.max(54f, delete.preferredWidth());
            float cw = copy.preferredWidth();
            float lw = Math.max(46f, load.preferredWidth());
            float kw = Math.max(60f, key.preferredWidth());
            delete.setBounds(right - dw, by, dw, bh);
            copy.setBounds(right - dw - 6f - cw, by, cw, bh);
            load.setBounds(right - dw - cw - lw - 12f, by, lw, bh);
            key.setBounds(right - dw - cw - lw - kw - 18f, by, kw, bh);
            float textRight = key.x() - 10f;

            float nameBaseline = ry + slide + 10f + FontStyle.LABEL.capHeight();
            TextDraw.draw(ctx, TextDraw.ellipsize(entry.name(), FontStyle.LABEL, textRight - rx - 12f), FontStyle.LABEL,
                    rx + 12f, nameBaseline, Theme.TEXT);
            int on = enabledCount();
            TextDraw.draw(ctx, on + (on == 1 ? " module on" : " modules on"), FontStyle.SMALL, rx + 12f, nameBaseline + 12f, Theme.SUBTEXT);

            key.render(ctx, mouseX, mouseY, delta);
            load.render(ctx, mouseX, mouseY, delta);
            copy.render(ctx, mouseX, mouseY, delta);
            delete.render(ctx, mouseX, mouseY, delta);
            Shapes.popAlpha();
        }

        boolean mouseClicked(float mouseX, float mouseY, int button) {
            return key.mouseClicked(mouseX, mouseY, button) || load.mouseClicked(mouseX, mouseY, button)
                    || copy.mouseClicked(mouseX, mouseY, button) || delete.mouseClicked(mouseX, mouseY, button);
        }

        void mouseReleased(float mouseX, float mouseY, int button) {
            load.mouseReleased(mouseX, mouseY, button);
            copy.mouseReleased(mouseX, mouseY, button);
            delete.mouseReleased(mouseX, mouseY, button);
        }
    }
}
