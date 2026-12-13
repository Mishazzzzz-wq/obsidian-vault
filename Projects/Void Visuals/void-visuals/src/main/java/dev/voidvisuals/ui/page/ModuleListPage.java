package dev.voidvisuals.ui.page;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.ModuleCard;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.ui.widget.Widget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Responsive 2–3 column grid of module cards with live search and smooth scrolling. */
public final class ModuleListPage extends Page {
    private static final float GAP = 8f;

    private final Category category;
    private final List<ModuleCard> cards = new ArrayList<>();
    private final ScrollView scroll = new ScrollView();
    private final TextField search;
    private String query = "";

    public ModuleListPage(VVScreen screen, Category category) {
        super(screen);
        this.category = category;
        for (Module module : VoidVisuals.modules().inCategory(category)) {
            cards.add(new ModuleCard(module, m -> screen.navigate(new ModuleSettingsPage(screen, m))));
        }
        this.search = new SearchField(screen);
        search.onChange(text -> {
            query = text.trim().toLowerCase(Locale.ROOT);
            scroll.reveal(0f, 0f);
        });
    }

    /** Search pill with a magnifier icon. */
    private static final class SearchField extends TextField {
        SearchField(VVScreen host) {
            super(host, "Search…", 40);
            leftInset(12f);
        }

        @Override
        public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
            super.render(ctx, mouseX, mouseY, delta);
            Icons.search(ctx, x + 14f, y + height * 0.5f, 9f, isFocused() ? Theme.TEXT : Theme.SUBTEXT);
        }
    }

    @Override
    public String title() {
        return category.displayName();
    }

    @Override
    public String subtitle() {
        long on = cards.stream().filter(c -> c.module().isEnabled()).count();
        return cards.size() + " modules · " + on + " enabled";
    }

    @Override
    protected Widget headerWidget() {
        return search;
    }

    @Override
    protected float headerWidgetWidth() {
        return Math.min(160f, panelWidth * 0.32f);
    }

    private boolean matches(Module module) {
        if (query.isEmpty()) {
            return true;
        }
        return module.name().toLowerCase(Locale.ROOT).contains(query)
                || module.description().toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        int cols = contentWidth >= 500f ? 3 : 2;
        float cardW = (contentWidth - GAP * (cols - 1)) / cols;
        int slot = 0;
        for (ModuleCard card : cards) {
            boolean visible = matches(card.module());
            int index = visible ? slot++ : Math.max(0, slot - 1);
            float tx = contentX + (index % cols) * (cardW + GAP);
            float ty = (index / cols) * (ModuleCard.HEIGHT + GAP);
            card.place(tx, ty, cardW, visible);
        }
        int rows = (slot + cols - 1) / cols;
        float total = rows == 0 ? 0f : rows * (ModuleCard.HEIGHT + GAP) - GAP + 4f;
        scroll.setSizes(total, contentHeight);
        scroll.update();
        float offset = scroll.offset();

        enableContentScissor(ctx);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(0f, contentY + 2f - offset);
        boolean over = inContent(mouseX, mouseY);
        float localY = over ? mouseY - contentY - 2f + offset : -10000f;
        float localX = over ? mouseX : -10000f;
        for (ModuleCard card : cards) {
            card.render(ctx, localX, localY, delta);
            if (card.isTargetVisible() && card.isMouseOver(localX, localY)) {
                screen.tooltip(localX >= card.x() + card.width() - 30f ? "Settings" : card.module().description());
            }
        }
        m.popMatrix();
        if (slot == 0) {
            String msg = query.isEmpty() ? "No modules here yet" : "No modules match “" + search.text().trim() + "”";
            TextDraw.drawCentered(ctx, TextDraw.ellipsize(msg, FontStyle.SMALL, contentWidth), FontStyle.SMALL,
                    contentX + contentWidth * 0.5f, contentY + 40f, Theme.SUBTEXT);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, contentY, over);
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (!inContent(mouseX, mouseY)) {
            return false;
        }
        float localY = mouseY - contentY - 2f + scroll.offset();
        for (ModuleCard card : cards) {
            if (card.mouseClicked(mouseX, localY, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (!inContent(mouseX, mouseY)) {
            return false;
        }
        scroll.scrollBy(amount);
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        // Type-to-search: the first printable key focuses the search pill.
        if (input.isValidChar() && !Character.isWhitespace(input.codepoint())) {
            screen.requestFocus(search);
            return search.charTyped(input);
        }
        return false;
    }
}
