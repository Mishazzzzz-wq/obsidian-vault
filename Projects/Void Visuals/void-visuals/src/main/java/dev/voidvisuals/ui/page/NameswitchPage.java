package dev.voidvisuals.ui.page;

import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.ui.widget.TextAction;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.PlayerPreview;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.ui.widget.ToggleSwitch;
import dev.voidvisuals.ui.widget.Widget;
import dev.voidvisuals.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.player.SkinTextures;

/**
 * Nameswitch: type a username to wear that player's skin and cape on your own client. Keeps a
 * history with head icons and favorites; can also show the name on your nametag and tab list,
 * again only on your screen. {@link OtherPlayersPage} does the same for other players.
 */
public final class NameswitchPage extends Page {
    private static final float ROW_H = 26f;

    private final PlayerPreview preview = new PlayerPreview();
    private final TextField nameField;
    private final PillButton apply;
    private final PillButton reset;
    private final PillButton others;
    private final ToggleSwitch showName;
    private final ScrollView scroll = new ScrollView();
    private final List<Row> rows = new ArrayList<>();
    private float listTop;
    private float listBottom;

    private record Row(float x, float y, float w, Nameswitch.Entry entry, float starX) {
    }

    public NameswitchPage(VVScreen screen) {
        super(screen);
        this.nameField = new TextField(screen, "Type a username", 16);
        nameField.leftInset(4f);
        nameField.filter(c -> Character.isLetterOrDigit(c) && c < 128 || c == '_');
        nameField.onSubmit(this::applyName);
        this.apply = new PillButton(() -> Nameswitch.get().busy() ? "Looking up…" : "Apply", PillButton.Kind.ACCENT,
                () -> applyName(nameField.text()));
        this.reset = new PillButton("Reset to my skin", PillButton.Kind.NEUTRAL, () -> {
            Nameswitch.get().reset();
            screen.toast("Back to your own skin", false);
        });
        this.others = new PillButton("Other players", PillButton.Kind.NEUTRAL, () -> screen.navigate(new OtherPlayersPage(screen)));
        this.showName = new ToggleSwitch(() -> Nameswitch.get().showName, on -> {
            Nameswitch.get().showName = on;
            Nameswitch.get().save();
        });
    }

    private void applyName(String name) {
        if (!name.isBlank()) {
            Nameswitch.get().apply(name);
        }
    }

    @Override
    public String title() {
        return "Nameswitch";
    }

    @Override
    public String subtitle() {
        Nameswitch.Entry e = Nameswitch.get().active();
        return (e == null ? "Wearing your own skin" : "Wearing " + e.name() + "'s skin") + " · only you can see this";
    }

    @Override
    protected Widget headerWidget() {
        return nameField;
    }

    @Override
    protected float headerWidgetWidth() {
        return Math.min(200f, panelWidth * 0.32f);
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        rows.clear();
        Nameswitch ns = Nameswitch.get();
        float pw = Math.max(120f, Math.min(200f, contentWidth * 0.34f));
        preview.setBounds(contentX, contentY, pw, contentHeight);
        preview.render(ctx, mouseX, mouseY, delta);

        float rx = contentX + pw + 12f;
        float rw = contentX + contentWidth - rx;
        float y = contentY;

        // Buttons.
        float aw = apply.preferredWidth() + 6f;
        float bw = reset.preferredWidth() + 8f;
        apply.setBounds(rx, y, aw, PillButton.HEIGHT);
        reset.setBounds(rx + aw + 6f, y, bw, PillButton.HEIGHT);
        apply.render(ctx, mouseX, mouseY, delta);
        reset.render(ctx, mouseX, mouseY, delta);
        float ow = others.preferredWidth() + 8f;
        boolean fits = aw + bw + ow + 12f <= rw;
        if (!fits) {
            y += PillButton.HEIGHT + 6f;
        }
        others.setBounds(fits ? rx + aw + bw + 12f : rx, y, fits ? ow : rw, PillButton.HEIGHT);
        others.render(ctx, mouseX, mouseY, delta);
        y += PillButton.HEIGHT + 8f;

        // Status line.
        String status = ns.status();
        if (ns.busy()) {
            int dots = (int) (UiClock.nowSeconds() * 3f) % 4;
            status = status.replace("…", "") + ".".repeat(dots);
        }
        if (!status.isEmpty()) {
            int color = ns.statusError() ? 0xFFFF6B6B : Theme.SUBTEXT;
            TextDraw.draw(ctx, TextDraw.ellipsize(status, FontStyle.SMALL, rw), FontStyle.SMALL, rx,
                    TextDraw.centerBaseline(FontStyle.SMALL, y + 6f), color);
            y += 16f;
        }

        // Local name toggle.
        Shapes.rect(ctx, rx, y, rw, 36f, Theme.CARD_RADIUS, Theme.CARD);
        TextDraw.draw(ctx, TextDraw.ellipsize("Show the name on my nametag and tab list", FontStyle.SMALL_MEDIUM,
                        rw - ToggleSwitch.WIDTH - 30f), FontStyle.SMALL_MEDIUM, rx + 10f,
                y + 8f + FontStyle.SMALL_MEDIUM.capHeight(), Theme.TEXT);
        TextDraw.draw(ctx, "Only you can see this", FontStyle.SMALL, rx + 10f, y + 21f + FontStyle.SMALL.capHeight(),
                Theme.accent());
        showName.setBounds(rx + rw - ToggleSwitch.WIDTH - 10f, y + 18f - ToggleSwitch.HEIGHT * 0.5f,
                ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
        showName.render(ctx, mouseX, mouseY, delta);
        y += 44f;

        // History: favorites first.
        List<Nameswitch.Entry> list = new ArrayList<>();
        for (Nameswitch.Entry e : ns.history()) {
            if (ns.isFavorite(e)) {
                list.add(e);
            }
        }
        for (Nameswitch.Entry e : ns.history()) {
            if (!ns.isFavorite(e)) {
                list.add(e);
            }
        }
        TextDraw.draw(ctx, TextDraw.ellipsize(list.isEmpty() ? "Recent names will show up here"
                        : "Recent · click to wear · right-click removes", FontStyle.SMALL, rw),
                FontStyle.SMALL, rx, TextDraw.centerBaseline(FontStyle.SMALL, y + 5f), Theme.SUBTEXT);
        y += 14f;
        listTop = y;
        listBottom = contentY + contentHeight;
        scroll.setSizes(list.size() * (ROW_H + 4f), listBottom - listTop);
        scroll.update();
        float off = scroll.offset();
        ctx.enableScissor((int) rx, (int) listTop, (int) Math.ceil(rx + rw), (int) Math.ceil(listBottom));
        Nameswitch.Entry active = ns.active();
        for (int i = 0; i < list.size(); i++) {
            Nameswitch.Entry e = list.get(i);
            float ry = listTop + i * (ROW_H + 4f) - off;
            if (ry + ROW_H < listTop || ry > listBottom) {
                continue;
            }
            boolean on = active != null && active.key().equals(e.key());
            boolean ho = mouseY >= listTop && mouseY < listBottom && over(rx, ry, rw, ROW_H, mouseX, mouseY);
            int bg = on ? Theme.CARD_ON : ho ? Theme.CARD_HOVER : Theme.CARD;
            Shapes.rect(ctx, rx, ry, rw, ROW_H, 7f, bg);
            SkinTextures skin = ns.skinFor(e);
            if (skin != null) {
                PlayerSkinDrawer.draw(ctx, skin, (int) (rx + 5f), (int) (ry + 5f), 16);
            }
            int title = on ? Theme.TEXT_DARK : Theme.TEXT;
            int sub = on ? Theme.SUBTEXT_DARK : Theme.SUBTEXT;
            TextDraw.draw(ctx, e.name(), FontStyle.SMALL_MEDIUM, rx + 28f,
                    TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, ry + ROW_H * 0.5f), title);
            String meta = (e.slim() ? "Slim" : "Classic") + (e.hasCape() ? " · cape" : "") + (e.hasSkin() ? "" : " · default skin");
            float nameW = TextDraw.width(e.name(), FontStyle.SMALL_MEDIUM);
            boolean fav = ns.isFavorite(e);
            String favLabel = fav ? "Saved" : "Save";
            float favZone = TextAction.zone("Saved");
            float sx = rx + rw - favZone;
            boolean overStar = ho && mouseX >= sx;
            float metaX = rx + 36f + nameW;
            TextDraw.draw(ctx, TextDraw.ellipsize(meta, FontStyle.SMALL, sx - 6f - metaX), FontStyle.SMALL, metaX,
                    TextDraw.centerBaseline(FontStyle.SMALL, ry + ROW_H * 0.5f), sub);
            TextAction.draw(ctx, favLabel, rx + rw - 2f, ry + ROW_H * 0.5f, overStar ? 1f : 0f,
                    on ? 0x14000000 : 0x18FFFFFF, fav ? 0xFFFF5C8A : overStar ? title : ColorUtil.fade(sub, 0.6f));
            if (overStar) {
                screen.tooltip(fav ? "Remove from favorites" : "Add to favorites");
            }
            rows.add(new Row(rx, ry, rw, e, sx));
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, listTop, over(rx, listTop, rw, listBottom - listTop, mouseX, mouseY));
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (preview.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && (apply.mouseClicked(mouseX, mouseY, button) || reset.mouseClicked(mouseX, mouseY, button)
                || others.mouseClicked(mouseX, mouseY, button)
                || showName.mouseClicked(mouseX, mouseY, button))) {
            return true;
        }
        if (mouseY < listTop || mouseY >= listBottom) {
            return false;
        }
        Nameswitch ns = Nameswitch.get();
        for (Row r : rows) {
            if (!over(r.x(), r.y(), r.w(), ROW_H, mouseX, mouseY)) {
                continue;
            }
            if (button == 1) {
                ns.forget(r.entry());
                screen.toast(r.entry().name() + " removed", false);
            } else if (button == 0 && mouseX >= r.starX()) {
                ns.toggleFavorite(r.entry());
            } else if (button == 0) {
                nameField.setText(r.entry().name());
                ns.apply(r.entry().name());
            }
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        preview.mouseDragged(mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        preview.mouseReleased(mouseX, mouseY, button);
        apply.mouseReleased(mouseX, mouseY, button);
        reset.mouseReleased(mouseX, mouseY, button);
        others.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (preview.mouseScrolled(mouseX, mouseY, amount)) {
            return true;
        }
        if (mouseY >= listTop && mouseY < listBottom) {
            scroll.scrollBy(amount);
            return true;
        }
        return false;
    }
}
