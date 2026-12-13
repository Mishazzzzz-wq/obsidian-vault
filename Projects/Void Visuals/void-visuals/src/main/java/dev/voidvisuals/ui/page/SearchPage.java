package dev.voidvisuals.ui.page;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.Section;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Global search (Ctrl+F): one field that matches sidebar sections, modules and every setting of
 * every module, plus the menu's own settings. Enter or a click jumps straight to the result.
 */
public final class SearchPage extends Page {
    private static final float ROW = 30f;
    private static final int MAX_RESULTS = 60;

    private final TextField field;
    private final ScrollView scroll = new ScrollView();
    private final List<Result> results = new ArrayList<>();
    private int selected;
    private boolean focusedOnce;

    private record Result(String title, String where, Icons.Painter icon, Runnable action, Animation hover) {
    }

    public SearchPage(VVScreen screen) {
        super(screen);
        this.field = new TextField(screen, "Search modules and settings…", 48);
        field.leftInset(12f);
        field.onChange(text -> rebuild());
        field.onSubmit(text -> openSelected());
        rebuild();
    }

    @Override
    public String title() {
        return "Search";
    }

    @Override
    public String subtitle() {
        return results.size() + (results.size() == 1 ? " result" : " results") + " · ↑↓ to pick, Enter to open";
    }

    private void rebuild() {
        results.clear();
        selected = 0;
        scroll.reset();
        String q = field.text().trim().toLowerCase(Locale.ROOT);
        for (Section section : Section.values()) {
            if (q.isEmpty() || section.label().toLowerCase(Locale.ROOT).contains(q)) {
                add(section.label(), "Section", section.icon(), () -> screen.openSection(section));
            }
        }
        if (q.isEmpty()) {
            return;
        }
        for (Module module : VoidVisuals.modules().all()) {
            boolean moduleHit = module.name().toLowerCase(Locale.ROOT).contains(q)
                    || module.description().toLowerCase(Locale.ROOT).contains(q);
            if (moduleHit) {
                add(module.name(), module.category().displayName() + " module", Icons.forModule(module),
                        () -> screen.navigate(new ModuleSettingsPage(screen, module)));
            }
            for (Setting<?> setting : module.settings()) {
                if (setting.name().toLowerCase(Locale.ROOT).contains(q)
                        || setting.description().toLowerCase(Locale.ROOT).contains(q)) {
                    add(setting.name(), module.name() + " › setting", Icons::sliders,
                            () -> screen.navigate(new ModuleSettingsPage(screen, module, setting.name())));
                }
            }
        }
        for (Setting<?> setting : VoidVisuals.config().ui().all()) {
            if (setting.name().toLowerCase(Locale.ROOT).contains(q)) {
                add(setting.name(), "Menu settings", Icons::gear, () -> {
                    screen.openSection(Section.SETTINGS);
                    if (screen.currentPage() instanceof SettingsPage settings) {
                        settings.focus(setting.name());
                    }
                });
            }
        }
    }

    private void add(String title, String where, Icons.Painter icon, Runnable action) {
        if (results.size() < MAX_RESULTS) {
            results.add(new Result(title, where, icon, action, new Animation(0f, 110f, Easing.EASE_OUT_QUAD)));
        }
    }

    private void openSelected() {
        if (selected >= 0 && selected < results.size()) {
            results.get(selected).action().run();
        }
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        if (!focusedOnce) {
            focusedOnce = true;
            screen.requestFocus(field);
        }
        field.setBounds(contentX, contentY, contentWidth, 26f);
        field.render(ctx, mouseX, mouseY, delta);
        Icons.search(ctx, contentX + 14f, contentY + 13f, 9f, Theme.SUBTEXT);

        float top = contentY + 34f;
        float viewH = contentY + contentHeight - top;
        scroll.setSizes(results.size() * (ROW + 3f), viewH);
        scroll.update();
        float off = scroll.offset();
        ctx.enableScissor((int) (contentX - 4f), (int) top, (int) Math.ceil(contentX + contentWidth + 4f),
                (int) Math.ceil(top + viewH));
        boolean over = mouseX >= contentX && mouseX < contentX + contentWidth && mouseY >= top && mouseY < top + viewH;
        for (int i = 0; i < results.size(); i++) {
            Result r = results.get(i);
            float y = top + i * (ROW + 3f) - off;
            if (y + ROW < top || y > top + viewH) {
                continue;
            }
            boolean hit = over && mouseY >= y && mouseY < y + ROW;
            if (hit) {
                selected = i;
            }
            r.hover().animateTo(i == selected ? 1f : 0f);
            float h = r.hover().get();
            Shapes.rect(ctx, contentX, y, contentWidth, ROW, 8f, ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, h));
            if (h > 0.01f) {
                Shapes.outline(ctx, contentX, y, contentWidth, ROW, 8f, 1f, ColorUtil.withAlpha(Theme.accent(), (int) (0x70 * h)));
            }
            r.icon().paint(ctx, contentX + 16f, y + ROW * 0.5f, 11f, ColorUtil.lerp(Theme.SUBTEXT, Theme.TEXT, h));
            float base = TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, y + ROW * 0.5f);
            TextDraw.draw(ctx, TextDraw.ellipsize(r.title(), FontStyle.SMALL_MEDIUM, contentWidth * 0.55f),
                    FontStyle.SMALL_MEDIUM, contentX + 32f, base, Theme.TEXT);
            TextDraw.drawRight(ctx, TextDraw.ellipsize(r.where(), FontStyle.SMALL, contentWidth * 0.38f), FontStyle.SMALL,
                    contentX + contentWidth - 12f, base, Theme.SUBTEXT);
        }
        if (results.isEmpty()) {
            TextDraw.drawCentered(ctx, "Nothing matches “" + field.text().trim() + "”", FontStyle.SMALL,
                    contentX + contentWidth * 0.5f, top + 30f, Theme.SUBTEXT);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, top, over);
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (field.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        float top = contentY + 34f;
        if (button == 0 && mouseX >= contentX && mouseX < contentX + contentWidth && mouseY >= top) {
            int i = (int) ((mouseY - top + scroll.offset()) / (ROW + 3f));
            if (i >= 0 && i < results.size()) {
                selected = i;
                openSelected();
                return true;
            }
        }
        screen.requestFocus(field);
        return false;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        scroll.scrollBy(amount);
        return true;
    }

    /** Arrow keys move the selection even while the field has focus (the screen asks the page first). */
    public boolean navigationKey(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_DOWN && !results.isEmpty()) {
            selected = Math.min(results.size() - 1, selected + 1);
            float top = selected * (ROW + 3f);
            scroll.reveal(top, top + ROW);
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_UP && !results.isEmpty()) {
            selected = Math.max(0, selected - 1);
            float top = selected * (ROW + 3f);
            scroll.reveal(top, top + ROW);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (navigationKey(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_KP_ENTER) {
            openSelected();
            return true;
        }
        return false;
    }
}
