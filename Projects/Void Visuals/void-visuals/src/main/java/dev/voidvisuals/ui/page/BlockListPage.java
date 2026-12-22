package dev.voidvisuals.ui.page;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.ColorPicker;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.ui.widget.ToggleSwitch;
import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Picks the blocks of a {@link BlockListSetting}: search, then switch blocks on or off. A block that is on
 * shows its color; clicking that opens a color picker under the row. Blocks that are on come first.
 */
public final class BlockListPage extends Page {
    private static final float ROW = 28f;
    private static final float GAP = 3f;
    private static final float SEARCH = 34f;
    private static final float PICKER = ColorPicker.HEIGHT + 12f;
    private static final float SWATCH = 14f;

    private final BlockListSetting setting;
    private final TextField field;
    private final ScrollView scroll = new ScrollView();
    private final List<Entry> all = new ArrayList<>();
    private List<Entry> shown = List.of();
    /** The block whose color is being edited, or null. */
    private Entry editing;
    private ColorPicker picker;
    /** Scroll the color picker into view on the next frame. */
    private boolean reveal;

    private record Entry(Block block, String name, String id, ItemStack icon, ToggleSwitch toggle) {
    }

    public BlockListPage(VVScreen screen, BlockListSetting setting) {
        super(screen);
        this.setting = setting;
        for (Block block : Registries.BLOCK) {
            if (!block.getDefaultState().isAir()) {
                all.add(new Entry(block, block.getName().getString(), Registries.BLOCK.getId(block).toString(),
                        new ItemStack(block), new ToggleSwitch(() -> setting.has(block), on -> toggle(block, on))));
            }
        }
        this.field = new TextField(screen, "Search blocks…", 48);
        field.onChange(text -> filter());
        filter();
    }

    @Override
    public String title() {
        return setting.name();
    }

    @Override
    public String subtitle() {
        return setting.get().size() + " on · click a color to change it";
    }

    /** Sorted when the search changes, not on every switch, so rows don't jump away under the mouse. */
    private void filter() {
        String q = field.text().trim().toLowerCase(Locale.ROOT);
        shown = all.stream()
                .filter(e -> e.name.toLowerCase(Locale.ROOT).contains(q) || e.id.contains(q.replace(' ', '_')))
                .sorted(Comparator.comparing((Entry e) -> !setting.has(e.block)).thenComparing(Entry::name))
                .toList();
        closePicker();
        scroll.reset();
    }

    private void toggle(Block block, boolean on) {
        if (on) {
            setting.put(block, BlockListSetting.startingColor(block));
        } else {
            setting.remove(block);
            if (editing != null && editing.block == block) {
                closePicker();
            }
        }
    }

    private void closePicker() {
        if (picker != null) {
            // The picker's text field may have the keyboard.
            screen.requestFocus(field);
        }
        editing = null;
        picker = null;
    }

    private void openPicker(Entry e) {
        closePicker();
        editing = e;
        ColorSetting color = new ColorSetting(e.name, "", setting.get().get(e.block));
        color.setOwnerListener(() -> {
            if (setting.has(e.block)) {
                setting.put(e.block, color.get());
            }
        });
        picker = new ColorPicker(screen, color, false);
        reveal = true;
    }

    private float listTop() {
        return contentY + SEARCH;
    }

    private boolean inList(float mouseX, float mouseY) {
        return mouseX >= contentX && mouseX < contentX + contentWidth && mouseY >= listTop() && mouseY < contentY + contentHeight;
    }

    private float swatchX() {
        return contentX + contentWidth - 10f - ToggleSwitch.WIDTH - 10f - SWATCH;
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        field.setBounds(contentX, contentY, contentWidth, 26f);
        field.render(ctx, mouseX, mouseY, delta);

        float top = listTop();
        float bottom = contentY + contentHeight;
        scroll.setSizes(shown.size() * (ROW + GAP) + (editing != null ? PICKER : 0f), bottom - top);
        if (reveal) {
            reveal = false;
            float rowTop = shown.indexOf(editing) * (ROW + GAP);
            scroll.reveal(rowTop, rowTop + Math.min(ROW + PICKER, bottom - top));
        }
        scroll.update();
        boolean over = inList(mouseX, mouseY);
        // Off-list mouse positions must not light up rows that are scrolled out of view.
        float my = over ? mouseY : -10000f;
        ctx.enableScissor((int) (contentX - 4f), (int) top, (int) Math.ceil(contentX + contentWidth + 4f), (int) Math.ceil(bottom));
        float y = top - scroll.offset();
        for (Entry e : shown) {
            float h = e == editing ? ROW + PICKER : ROW;
            if (y + h >= top && y <= bottom) {
                renderRow(ctx, e, y, h, mouseX, my, delta);
            }
            y += h + GAP;
        }
        if (shown.isEmpty()) {
            TextDraw.drawCentered(ctx, "No block matches “" + field.text().trim() + "”", FontStyle.SMALL,
                    contentX + contentWidth * 0.5f, top + 30f, Theme.SUBTEXT);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, top, over);
    }

    private void renderRow(DrawContext ctx, Entry e, float y, float h, float mouseX, float mouseY, float delta) {
        boolean hover = mouseY >= y && mouseY < y + ROW;
        Shapes.rect(ctx, contentX, y, contentWidth, h, 8f, hover ? Theme.CARD_HOVER : Theme.CARD);
        float mid = y + ROW * 0.5f;
        if (!e.icon.isEmpty()) {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(contentX + 8f, mid - 8f);
            ctx.drawItem(e.icon, 0, 0);
            ctx.getMatrices().popMatrix();
        }
        float textX = contentX + 32f;
        float textW = swatchX() - 8f - textX;
        TextDraw.draw(ctx, TextDraw.ellipsize(e.name, FontStyle.SMALL_MEDIUM, textW), FontStyle.SMALL_MEDIUM, textX, mid - 1f, Theme.TEXT);
        TextDraw.draw(ctx, TextDraw.ellipsize(e.id, FontStyle.CAPTION, textW), FontStyle.CAPTION, textX, mid + 8.5f, Theme.SUBTEXT);
        Integer color = setting.get().get(e.block);
        if (color != null) {
            ColorPicker.swatch(ctx, swatchX(), mid - SWATCH * 0.5f, SWATCH, SWATCH, 4f, color);
        }
        e.toggle.setBounds(contentX + contentWidth - 10f - ToggleSwitch.WIDTH, mid - ToggleSwitch.HEIGHT * 0.5f,
                ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
        e.toggle.render(ctx, mouseX, mouseY, delta);
        if (e == editing) {
            picker.setBounds(contentX + 10f, y + ROW + 4f, contentWidth - 20f, ColorPicker.HEIGHT);
            picker.render(ctx, mouseX, mouseY, delta);
        }
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (field.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (!inList(mouseX, mouseY)) {
            return false;
        }
        float y = listTop() - scroll.offset();
        for (Entry e : shown) {
            if (mouseY >= y && mouseY < y + ROW) {
                if (button != 0) {
                    return false;
                }
                boolean onSwatch = mouseX >= swatchX() - 3f && mouseX <= swatchX() + SWATCH + 3f;
                if (onSwatch && setting.has(e.block)) {
                    if (e == editing) {
                        closePicker();
                    } else {
                        openPicker(e);
                    }
                } else {
                    // The whole row works as the switch.
                    toggle(e.block, !setting.has(e.block));
                }
                return true;
            }
            y += ROW;
            if (e == editing) {
                if (mouseY >= y && mouseY < y + PICKER) {
                    return picker.mouseClicked(mouseX, mouseY, button);
                }
                y += PICKER;
            }
            y += GAP;
        }
        return false;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        if (picker != null) {
            picker.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        if (picker != null) {
            picker.mouseDragged(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        scroll.scrollBy(amount);
        return true;
    }
}
