package dev.voidvisuals.ui.page;

import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.nameswitch.OtherPlayers;
import dev.voidvisuals.nameswitch.OtherPlayers.Look;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.TextAction;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.ui.widget.ToggleSwitch;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.player.SkinTextures;

import java.util.List;

/** Nameswitch for the other players: a skin and a name for everyone, or for one player. */
public final class OtherPlayersPage extends Page {
    private static final float CARD_H = 36f;
    private static final float FIELD_H = 24f;
    private static final float LABEL_H = 13f;
    private static final float ROW_H = 26f;
    private static final float GAP = 6f;
    private static final String REMOVE = "Remove";

    private final ToggleSwitch enabled = new ToggleSwitch(() -> OtherPlayers.get().enabled(), on -> OtherPlayers.get().setEnabled(on));
    private final TextField player;
    private final TextField skin;
    private final TextField name;
    private final PillButton apply = new PillButton(() -> Nameswitch.get().busy() ? "Looking up…" : "Apply", PillButton.Kind.ACCENT, this::apply);
    private final ScrollView scroll = new ScrollView();
    private String status = "";
    private boolean statusError;
    private float listTop;

    public OtherPlayersPage(VVScreen screen) {
        super(screen);
        // Players from Bedrock servers can have a dot or a star in front of their name.
        this.player = new TextField(screen, "Everyone", 24).filter(c -> c > 32 && c < 127).onSubmit(s -> apply());
        this.skin = new TextField(screen, "Keep theirs", 16)
                .filter(c -> Character.isLetterOrDigit(c) && c < 128 || c == '_').onSubmit(s -> apply());
        this.name = new TextField(screen, "Keep theirs", 32).onSubmit(s -> apply());
    }

    @Override
    public String title() {
        return "Other players";
    }

    @Override
    public String subtitle() {
        return "Choose their skin and name · only you can see this";
    }

    private void apply() {
        String who = player.text().trim();
        String skinName = skin.text().trim();
        String shown = name.text().trim();
        if (skinName.isEmpty() && shown.isEmpty()) {
            setStatus("Type a skin, a name or both", true);
        } else if (skinName.isEmpty()) {
            finish(new Look(who, "", shown), "");
        } else {
            setStatus("Looking up " + skinName + "…", false);
            Nameswitch.get().lookup(skinName, (entry, note) -> finish(new Look(who, entry.name(), shown), note),
                    error -> setStatus(error, true));
        }
    }

    private void finish(Look look, String note) {
        OtherPlayers.get().put(look);
        player.setText("");
        skin.setText("");
        name.setText("");
        setStatus("Changed " + (look.everyone() ? "everyone" : look.player()) + (note.isEmpty() ? "" : " · " + note), false);
    }

    private void setStatus(String text, boolean error) {
        status = text;
        statusError = error;
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float y = contentY;
        Shapes.rect(ctx, contentX, y, contentWidth, CARD_H, Theme.CARD_RADIUS, Theme.CARD);
        float textW = contentWidth - ToggleSwitch.WIDTH - 30f;
        TextDraw.draw(ctx, TextDraw.ellipsize("Change other players", FontStyle.SMALL_MEDIUM, textW), FontStyle.SMALL_MEDIUM,
                contentX + 10f, y + 8f + FontStyle.SMALL_MEDIUM.capHeight(), Theme.TEXT);
        TextDraw.draw(ctx, TextDraw.ellipsize("Above heads and in the tab list, not in chat", FontStyle.SMALL, textW),
                FontStyle.SMALL, contentX + 10f, y + 21f + FontStyle.SMALL.capHeight(), Theme.SUBTEXT);
        enabled.setBounds(contentX + contentWidth - ToggleSwitch.WIDTH - 10f, y + (CARD_H - ToggleSwitch.HEIGHT) * 0.5f,
                ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
        enabled.render(ctx, mouseX, mouseY, delta);
        y += CARD_H + 8f;

        float buttonW = 74f;
        float fieldW = (contentWidth - buttonW - GAP * 3f) / 3f;
        field(ctx, "Player", player, contentX, y, fieldW, mouseX, mouseY, delta);
        field(ctx, "Skin of", skin, contentX + fieldW + GAP, y, fieldW, mouseX, mouseY, delta);
        field(ctx, "New name", name, contentX + (fieldW + GAP) * 2f, y, fieldW, mouseX, mouseY, delta);
        apply.setBounds(contentX + contentWidth - buttonW, y + LABEL_H + (FIELD_H - PillButton.HEIGHT) * 0.5f, buttonW, PillButton.HEIGHT);
        apply.render(ctx, mouseX, mouseY, delta);
        y += LABEL_H + FIELD_H + 7f;

        List<Look> looks = List.copyOf(OtherPlayers.get().looks());
        String line = !status.isEmpty() ? status : looks.isEmpty() ? "Leave Player empty to change everyone"
                : "Click a line to edit it · one player's line goes before everyone's";
        TextDraw.draw(ctx, TextDraw.ellipsize(line, FontStyle.SMALL, contentWidth), FontStyle.SMALL, contentX,
                TextDraw.centerBaseline(FontStyle.SMALL, y + 5f), !status.isEmpty() && statusError ? Theme.DANGER : Theme.SUBTEXT);
        listTop = y + 14f;

        float bottom = contentY + contentHeight;
        scroll.setSizes(looks.size() * (ROW_H + 4f), bottom - listTop);
        scroll.update();
        boolean over = inList(mouseX, mouseY);
        ctx.enableScissor((int) contentX, (int) listTop, (int) Math.ceil(contentX + contentWidth), (int) Math.ceil(bottom));
        for (int i = 0; i < looks.size(); i++) {
            float ry = rowY(i);
            if (ry + ROW_H >= listTop && ry <= bottom) {
                row(ctx, looks.get(i), ry, mouseX, over ? mouseY : -10000f);
            }
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, listTop, over);
    }

    private void field(DrawContext ctx, String label, TextField field, float x, float y, float w, float mouseX, float mouseY, float delta) {
        TextDraw.draw(ctx, label, FontStyle.SMALL, x + 2f, TextDraw.centerBaseline(FontStyle.SMALL, y + 5f), Theme.SUBTEXT);
        field.setBounds(x, y + LABEL_H, w, FIELD_H);
        field.render(ctx, mouseX, mouseY, delta);
    }

    private void row(DrawContext ctx, Look look, float y, float mouseX, float mouseY) {
        boolean hover = over(contentX, y, contentWidth, ROW_H, mouseX, mouseY);
        float mid = y + ROW_H * 0.5f;
        Shapes.rect(ctx, contentX, y, contentWidth, ROW_H, 7f, hover ? Theme.CARD_HOVER : Theme.CARD);
        SkinTextures textures = look.skin().isEmpty() ? null : Nameswitch.get().savedSkin(look.skin());
        if (textures != null) {
            PlayerSkinDrawer.draw(ctx, textures, (int) (contentX + 5f), (int) (y + 5f), 16);
        }
        float right = contentX + contentWidth - TextAction.zone(REMOVE);
        String who = TextDraw.ellipsize(look.everyone() ? "Everyone" : look.player(), FontStyle.SMALL_MEDIUM, contentWidth * 0.4f);
        TextDraw.draw(ctx, who, FontStyle.SMALL_MEDIUM, contentX + 28f, TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, mid), Theme.TEXT);
        String what = look.skin().isEmpty() ? "" : textures != null ? look.skin() + "'s skin" : look.skin() + "'s skin is missing, apply it again";
        if (!look.name().isEmpty()) {
            what += (what.isEmpty() ? "" : " · ") + "named " + look.name();
        }
        float x = contentX + 36f + TextDraw.width(who, FontStyle.SMALL_MEDIUM);
        TextDraw.draw(ctx, TextDraw.ellipsize(what, FontStyle.SMALL, right - 6f - x), FontStyle.SMALL, x,
                TextDraw.centerBaseline(FontStyle.SMALL, mid), Theme.SUBTEXT);
        TextAction.draw(ctx, REMOVE, contentX + contentWidth - 2f, mid, hover && mouseX >= right ? 1f : 0f, 0x18FFFFFF, Theme.DANGER);
    }

    private float rowY(int index) {
        return listTop + index * (ROW_H + 4f) - scroll.offset();
    }

    private boolean inList(float mouseX, float mouseY) {
        return mouseX >= contentX && mouseX < contentX + contentWidth && mouseY >= listTop && mouseY < contentY + contentHeight;
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (player.mouseClicked(mouseX, mouseY, button) || skin.mouseClicked(mouseX, mouseY, button)
                || name.mouseClicked(mouseX, mouseY, button) || enabled.mouseClicked(mouseX, mouseY, button)
                || apply.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || !inList(mouseX, mouseY)) {
            return false;
        }
        List<Look> looks = List.copyOf(OtherPlayers.get().looks());
        for (int i = 0; i < looks.size(); i++) {
            if (!over(contentX, rowY(i), contentWidth, ROW_H, mouseX, mouseY)) {
                continue;
            }
            Look look = looks.get(i);
            if (mouseX >= contentX + contentWidth - TextAction.zone(REMOVE)) {
                OtherPlayers.get().remove(look);
                setStatus((look.everyone() ? "Everyone" : look.player()) + " removed", false);
            } else {
                player.setText(look.player());
                skin.setText(look.skin());
                name.setText(look.name());
                setStatus("", false);
            }
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        player.mouseDragged(mouseX, mouseY, button);
        skin.mouseDragged(mouseX, mouseY, button);
        name.mouseDragged(mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        apply.mouseReleased(mouseX, mouseY, button);
        player.mouseReleased(mouseX, mouseY, button);
        skin.mouseReleased(mouseX, mouseY, button);
        name.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (inList(mouseX, mouseY)) {
            scroll.scrollBy(amount);
            return true;
        }
        return false;
    }
}
