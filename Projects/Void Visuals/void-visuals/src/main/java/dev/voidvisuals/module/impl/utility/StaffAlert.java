package dev.voidvisuals.module.impl.utility;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.JsonFiles;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.setting.TextSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.util.ColorUtil;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.scoreboard.Team;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.GameMode;

/**
 * Staff Alert: warns when a likely staff member comes near. The client can't see permission
 * levels, so "likely staff" comes from what it already receives: tab-list gamemode, tab-list name
 * or team prefix keywords, and your own staff list. Keywords and the staff list are kept per
 * server (config/voidvisuals/staff_alert.json). Purely local: nothing is sent.
 */
public final class StaffAlert extends Module {
    private static final String DEFAULT_KEYWORDS = "owner, admin, mod, helper, staff, op, dev, [A], [M]";
    private static final List<String> SOUNDS = List.of("None", "Bell", "Note Bell", "Note Pling", "Chime", "Experience", "Anvil");
    private static final List<String> POSITIONS = List.of("Top", "Center", "Bottom");

    private final BooleanSetting byGamemode = addSetting(new BooleanSetting("Gamemode Signal",
            "Players in Creative or Spectator (from the tab list)", true));
    private final BooleanSetting byKeyword = addSetting(new BooleanSetting("Keyword Signal",
            "Tab name or team prefix contains a keyword", true));
    private final TextSetting keywords = addSetting(new TextSetting("Keywords", "Comma-separated, kept per server",
            DEFAULT_KEYWORDS, 400).visibleWhen(byKeyword::get));
    private final BooleanSetting byChat = addSetting(new BooleanSetting("Chat Rank Signal",
            "Their chat prefix (e.g. a LuckPerms rank) contains a keyword", true).visibleWhen(byKeyword::get));
    private final BooleanSetting byHidden = addSetting(new BooleanSetting("Hidden From Tab Signal",
            "Players you can see who aren't in the tab list, a common vanish sign (NPCs skipped)", true));
    private final BooleanSetting byList = addSetting(new BooleanSetting("Staff List Signal", "Names on your staff list", true));
    private final TextSetting staff = addSetting(new TextSetting("Staff List", "Comma-separated names, kept per server",
            "", 2000).visibleWhen(byList::get));
    private final ActionSetting listActions = addSetting(new ActionSetting("Staff List Tools", "Edit the list for this server",
            List.of("Import from clipboard", "Add players near me in Creative/Spectator", "Clear list"), "Run", this::listAction)
            .visibleWhen(byList::get));
    private final NumberSetting radius = addSetting(new NumberSetting("Radius", "Alert when they come this close", 32, 8, 128, 1)
            .suffix(" blocks"));
    private final BooleanSetting onSight = addSetting(new BooleanSetting("Alert On Sight",
            "Also alert as soon as they appear in render distance", false));
    private final NumberSetting cooldown = addSetting(new NumberSetting("Cooldown", "Per player, between alerts", 30, 0, 300, 5)
            .suffix(" s"));
    private final ColorSetting color = addSetting(new ColorSetting("Flash Color", "Screen-edge flash color", 0xFFFF3B4E));
    private final NumberSetting intensity = addSetting(new NumberSetting("Intensity", "Flash strength", 0.8, 0.1, 1, 0.05));
    private final NumberSetting duration = addSetting(new NumberSetting("Duration", "How long the alert shows", 2, 0.5, 5, 0.25)
            .suffix(" s"));
    private final ModeSetting sound = addSetting(new ModeSetting("Sound", "Played once per alert", "Note Pling", SOUNDS));
    private final NumberSetting volume = addSetting(new NumberSetting("Volume", "Alert sound volume", 0.8, 0, 1, 0.05)
            .visibleWhen(() -> !sound.get().equals("None")));
    private final ModeSetting position = addSetting(new ModeSetting("Banner Position", "Where the banner shows", "Top", POSITIONS));
    private final BooleanSetting chat = addSetting(new BooleanSetting("Chat Line", "Also add a chat line only you see", false));
    private final BooleanSetting outline = addSetting(new BooleanSetting("Outline Staff",
            "Red outline on staff you can see (never through walls)", true));
    private final ColorSetting outlineColor = addSetting(new ColorSetting("Outline Color", "Staff outline color", 0xFFFF2A3A)
            .visibleWhen(outline::get));
    private final NumberSetting outlineWidth = addSetting(new NumberSetting("Outline Width", "Staff outline thickness",
            0.05, 0.005, 0.08, 0.005).visibleWhen(outline::get));
    private final ActionSetting test = addSetting(new ActionSetting("Test", "Show an alert for yourself", "Test",
            this::testAlert));

    /** Per-player state: inside the radius now, and when they were last alerted. */
    /** Dev only: run the staff check on yourself too, to check signals and the look without other players. */
    private static final boolean DEV_STAFF_SELF = System.getProperty("voidvisuals.devStaffSelf") != null;
    private final Map<UUID, Long> lastAlert = new HashMap<>();
    private final Set<UUID> inside = new java.util.HashSet<>();
    private final Set<UUID> seen = new java.util.HashSet<>();
    /** Staff currently loaded in the world, for the outline (refreshed every scan). */
    private final Set<UUID> outlined = new java.util.HashSet<>();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("staff_alert.json");
    private JsonObject profiles;
    private String server = "default";
    private boolean syncing;
    private int scanTimer;
    private List<String> keywordList = List.of();
    private Set<String> staffSet = Set.of();
    /** Names whose chat prefix matched a keyword on this server (lowercase), until you switch server. */
    private final Set<String> chatStaff = new java.util.HashSet<>();

    // Current alert.
    private long alertStart = -1L;
    private String alertName = "";
    private UUID alertId;

    public StaffAlert() {
        super("Staff Alert", "Warns when likely staff come near", Category.UTILITY);
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                readChatRank(message.getString(), null);
            }
        });
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) ->
                readChatRank(message.getString(), sender == null ? null : sender.name()));
        VoidVisuals.events().subscribe(Events.HudRender.class, e -> {
            if (alertStart >= 0) {
                render(e.context);
            }
        });
    }

    // ------------------------------------------------------------------ profiles

    private JsonObject profiles() {
        if (profiles == null) {
            JsonElement json = JsonFiles.read(file);
            profiles = json != null && json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
        }
        return profiles;
    }

    private static String serverKey(MinecraftClient mc) {
        ServerInfo info = mc.getCurrentServerEntry();
        if (info != null && info.address != null && !info.address.isBlank()) {
            return info.address.trim().toLowerCase(Locale.ROOT);
        }
        return mc.isInSingleplayer() ? "singleplayer" : "default";
    }

    /** Loads the keywords and staff list for this server (new servers start from the default profile). */
    private void switchServer(String key) {
        server = key;
        chatStaff.clear();
        JsonObject all = profiles();
        JsonObject p = all.has(key) && all.get(key).isJsonObject() ? all.getAsJsonObject(key)
                : all.has("default") && all.get("default").isJsonObject() ? all.getAsJsonObject("default") : null;
        syncing = true;
        keywords.set(p != null && p.has("keywords") ? p.get("keywords").getAsString() : DEFAULT_KEYWORDS);
        staff.set(p != null && p.has("staff") ? p.get("staff").getAsString() : "");
        syncing = false;
        rebuildLists();
        lastAlert.clear();
        inside.clear();
        seen.clear();
    }

    private void saveProfile() {
        JsonObject p = new JsonObject();
        p.addProperty("keywords", keywords.get());
        p.addProperty("staff", staff.get());
        profiles().add(server, p);
        JsonFiles.write(file, profiles());
    }

    @Override
    protected void onSettingChanged(Setting<?> setting) {
        if ((setting == keywords || setting == staff) && !syncing) {
            rebuildLists();
            saveProfile();
        }
    }

    private void rebuildLists() {
        List<String> k = new ArrayList<>();
        for (String s : keywords.get().split(",")) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty()) {
                k.add(t);
            }
        }
        keywordList = k;
        Set<String> names = new LinkedHashSet<>();
        for (String s : staff.get().split("[,\\s]+")) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty()) {
                names.add(t);
            }
        }
        staffSet = names;
    }

    private void listAction(int i) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Set<String> names = new LinkedHashSet<>();
        for (String s : staff.get().split("[,\\s]+")) {
            if (!s.isBlank()) {
                names.add(s.trim());
            }
        }
        int before = names.size();
        if (i == 0) {
            for (String s : mc.keyboard.getClipboard().split("[,;\\s]+")) {
                if (s.matches("[A-Za-z0-9_]{1,16}")) {
                    names.add(s);
                }
            }
        } else if (i == 1 && mc.getNetworkHandler() != null) {
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                GameMode g = e.getGameMode();
                if ((g == GameMode.CREATIVE || g == GameMode.SPECTATOR) && mc.player != null
                        && !e.getProfile().id().equals(mc.player.getUuid())) {
                    names.add(e.getProfile().name());
                }
            }
        } else if (i == 2) {
            names.clear();
        }
        staff.set(String.join(", ", names));
        Notifications.push(i == 2 ? "Staff list cleared" : "Staff list: " + (names.size() - before) + " added");
    }

    // ------------------------------------------------------------------ detection

    @Override
    protected void onEnable() {
        server = "";
        rebuildLists();
    }

    @Override
    protected void onDisable() {
        alertStart = -1L;
        outlined.clear();
    }

    /** Whether this player gets the staff outline. Read on the render thread while building render states. */
    public boolean outlines(UUID id) {
        return isEnabled() && outline.get() && !outlined.isEmpty() && outlined.contains(id);
    }

    public int outlineColor() {
        return outlineColor.get();
    }

    /** Outline width in thousandths of a block, packed where the chams outline shader reads it. */
    public int outlineOverlay() {
        return Math.round(outlineWidth.get().floatValue() * 1000f) & 0xFFFF;
    }

    @Override
    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity me = mc.player;
        if (me == null || mc.world == null || mc.getNetworkHandler() == null) {
            return;
        }
        String key = serverKey(mc);
        if (!key.equals(server)) {
            switchServer(key);
        }
        if (alertStart >= 0 && System.currentTimeMillis() - alertStart > duration.get() * 1000.0) {
            alertStart = -1L;
        }
        if (++scanTimer < 5) {
            return;
        }
        scanTimer = 0;
        double r = radius.get();
        double rOut = r + 4.0;
        long now = System.currentTimeMillis();
        outlined.clear();
        if (DEV_STAFF_SELF && isStaff(me, mc.getNetworkHandler().getPlayerListEntry(me.getUuid()))) {
            outlined.add(me.getUuid());
        }
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (p == me) {
                continue;
            }
            UUID id = p.getUuid();
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(id);
            if (!isStaff(p, entry)) {
                continue;
            }
            outlined.add(id);
            double d = Math.sqrt(p.squaredDistanceTo(me));
            boolean firstSight = seen.add(id);
            boolean trigger = false;
            if (d <= r) {
                if (inside.add(id)) {
                    trigger = true;
                }
            } else if (d > rOut) {
                inside.remove(id);
            }
            if (firstSight && onSight.get()) {
                trigger = true;
            }
            if (trigger) {
                Long last = lastAlert.get(id);
                if (last == null || now - last >= cooldown.get() * 1000.0) {
                    lastAlert.put(id, now);
                    fire(p.getGameProfile().name(), id, d);
                }
            }
        }
        // Forget players that left render distance, so they can trigger "on sight" again.
        seen.removeIf(id -> mc.world.getPlayerByUuid(id) == null);
        inside.removeIf(id -> mc.world.getPlayerByUuid(id) == null);
    }

    private boolean isStaff(AbstractClientPlayerEntity p, PlayerListEntry entry) {
        String lower = p.getGameProfile().name().toLowerCase(Locale.ROOT);
        if (byList.get() && staffSet.contains(lower)) {
            return true;
        }
        if (byKeyword.get() && byChat.get() && chatStaff.contains(lower)) {
            return true;
        }
        if (entry != null && byGamemode.get()) {
            GameMode g = entry.getGameMode();
            if (g == GameMode.CREATIVE || g == GameMode.SPECTATOR) {
                return true;
            }
        }
        if (byKeyword.get() && !keywordList.isEmpty()) {
            // Everything the server shows about their rank: tab name, team prefix/suffix and team name
            // (plugins like LuckPerms + TAB put the rank there), and the name tag text.
            StringBuilder text = new StringBuilder();
            if (entry != null && entry.getDisplayName() != null) {
                text.append(entry.getDisplayName().getString()).append(' ');
            }
            Team team = entry != null && entry.getScoreboardTeam() != null ? entry.getScoreboardTeam() : p.getScoreboardTeam();
            if (team != null) {
                text.append(team.getPrefix().getString()).append(' ').append(team.getSuffix().getString()).append(' ')
                        .append(team.getName()).append(' ');
            }
            text.append(p.getDisplayName().getString());
            String hay = text.toString().toLowerCase(Locale.ROOT).replaceAll("§.", "");
            for (String k : keywordList) {
                if (matches(hay, k)) {
                    return true;
                }
            }
        }
        // Vanish plugins usually drop the tab entry first. Citizens-style NPCs use version-2 UUIDs and
        // are never in the tab list, so they are skipped.
        return entry == null && byHidden.get() && p.getUuid().version() != 2;
    }

    /**
     * Chat lines like "[Admin] Steve: hi" (LuckPerms prefixes via a chat plugin): the text before the
     * first online player's name is their prefix. Only the received message is read.
     */
    private void readChatRank(String message, String senderName) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!isEnabled() || !byKeyword.get() || !byChat.get() || keywordList.isEmpty() || mc.getNetworkHandler() == null) {
            return;
        }
        String msg = message.replaceAll("§.", "");
        String lowerMsg = msg.toLowerCase(Locale.ROOT);
        String name = null;
        int at = Integer.MAX_VALUE;
        if (senderName != null) {
            int i = indexOfWord(lowerMsg, senderName.toLowerCase(Locale.ROOT));
            if (i >= 0) {
                name = senderName;
                at = i;
            }
        } else {
            for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
                String n = e.getProfile().name();
                int i = indexOfWord(lowerMsg, n.toLowerCase(Locale.ROOT));
                if (i >= 0 && i < at) {
                    at = i;
                    name = n;
                }
            }
        }
        if (name == null || at == 0 || at > 48) {
            return;
        }
        String prefix = lowerMsg.substring(0, at);
        if (prefix.indexOf(':') >= 0) {
            return; // the name is inside the message body, not the sender part
        }
        for (String k : keywordList) {
            if (matches(prefix, k)) {
                chatStaff.add(name.toLowerCase(Locale.ROOT));
                return;
            }
        }
    }

    private static int indexOfWord(String hay, String word) {
        int from = 0;
        while (true) {
            int i = hay.indexOf(word, from);
            if (i < 0) {
                return -1;
            }
            int end = i + word.length();
            boolean startOk = i == 0 || !isNameChar(hay.charAt(i - 1));
            boolean endOk = end >= hay.length() || !isNameChar(hay.charAt(end));
            if (startOk && endOk) {
                return i;
            }
            from = i + 1;
        }
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    /**
     * Word keywords match at the start of a word: 3+ letters may continue ("mod" matches "Moderator"),
     * shorter ones must be the whole word ("op" doesn't match "Toppy" or "Opal"). Bracketed ones match anywhere.
     */
    static boolean matches(String hay, String keyword) {
        if (!Character.isLetterOrDigit(keyword.charAt(0))) {
            return hay.contains(keyword);
        }
        int from = 0;
        while (true) {
            int i = hay.indexOf(keyword, from);
            if (i < 0) {
                return false;
            }
            int end = i + keyword.length();
            boolean startOk = i == 0 || !Character.isLetterOrDigit(hay.charAt(i - 1));
            boolean endOk = keyword.length() >= 3 || end >= hay.length() || !Character.isLetterOrDigit(hay.charAt(end));
            if (startOk && endOk) {
                return true;
            }
            from = i + 1;
        }
    }

    private void fire(String name, UUID id, double distance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        alertStart = System.currentTimeMillis();
        alertName = name;
        alertId = id;
        SoundEvent s = switch (sound.get()) {
            case "Bell" -> SoundEvents.BLOCK_BELL_USE;
            case "Note Bell" -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case "Note Pling" -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case "Chime" -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case "Experience" -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case "Anvil" -> SoundEvents.BLOCK_ANVIL_LAND;
            default -> null;
        };
        if (s != null && volume.get() > 0) {
            mc.getSoundManager().play(PositionedSoundInstance.ui(s, 1.0f, volume.get().floatValue()));
        }
        if (chat.get()) {
            mc.inGameHud.getChatHud().addMessage(Text.literal("[Staff Alert] ").formatted(Formatting.RED)
                    .append(Text.literal(name + " nearby · " + Math.round(distance) + "m").formatted(Formatting.WHITE)));
        }
    }

    /** Shows a test alert for yourself (settings row and dev screenshots). */
    public void testAlert() {
        ClientPlayerEntity me = MinecraftClient.getInstance().player;
        if (me == null) {
            Notifications.push("Join a world to test the alert");
            return;
        }
        fire(me.getGameProfile().name(), me.getUuid(), 0);
    }

    // ------------------------------------------------------------------ drawing

    private void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float dur = (float) (duration.get() * 1000.0);
        float t = (System.currentTimeMillis() - alertStart) / dur;
        if (t >= 1f) {
            alertStart = -1L;
            return;
        }
        // Quick fade in, hold, fade out.
        float a = t < 0.1f ? t / 0.1f : t > 0.7f ? (1f - t) / 0.3f : 1f;
        float w = ctx.getScaledWindowWidth();
        float h = ctx.getScaledWindowHeight();
        float edge = Math.max(24f, Math.min(w, h) * 0.12f);
        int c = color.get();
        int strong = ColorUtil.fade(c | 0xFF000000, a * intensity.get().floatValue() * 0.85f);
        int clear = strong & 0x00FFFFFF;
        Shapes.gradientV(ctx, 0, 0, w, edge, 0f, strong, clear);
        Shapes.gradientV(ctx, 0, h - edge, w, edge, 0f, clear, strong);
        Shapes.gradientH(ctx, 0, 0, edge, h, 0f, strong, clear);
        Shapes.gradientH(ctx, w - edge, 0, edge, h, 0f, clear, strong);

        // Banner: warning sign, head, name and live distance.
        double dist = 0;
        AbstractClientPlayerEntity target = null;
        if (mc.world != null && alertId != null) {
            net.minecraft.entity.player.PlayerEntity p = mc.world.getPlayerByUuid(alertId);
            if (p instanceof AbstractClientPlayerEntity cp) {
                target = cp;
                if (mc.player != null) {
                    dist = Math.sqrt(cp.squaredDistanceTo(mc.player));
                }
            }
        }
        String text = alertName + " nearby · " + Math.round(dist) + "m";
        FontStyle font = FontStyle.SMALL_MEDIUM;
        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor());
        float bh = 22f;
        float bw = TextDraw.width(text, font) + 18f + 16f + 6f + 14f + 6f;
        float bx = (w - bw) * 0.5f;
        float by = switch (position.get()) {
            case "Center" -> h * 0.5f - 40f;
            case "Bottom" -> h - 70f;
            default -> 14f;
        };
        Shapes.pushAlpha(a);
        Shapes.rect(ctx, bx, by, bw, bh, bh * 0.5f, 0xEE1A160E);
        Shapes.outline(ctx, bx, by, bw, bh, bh * 0.5f, 1f, ColorUtil.fade(c | 0xFF000000, 0.8f));
        float x = bx + 10f;
        float cy = by + bh * 0.5f;
        // Warning triangle.
        int tc = c | 0xFF000000;
        Shapes.line(ctx, x, cy + 5f, x + 6f, cy - 6f, 1.6f, tc);
        Shapes.line(ctx, x + 6f, cy - 6f, x + 12f, cy + 5f, 1.6f, tc);
        Shapes.line(ctx, x, cy + 5f, x + 12f, cy + 5f, 1.6f, tc);
        Shapes.line(ctx, x + 6f, cy - 2f, x + 6f, cy + 1.5f, 1.4f, tc);
        x += 18f;
        if (target != null) {
            PlayerSkinDrawer.draw(ctx, target.getSkin(), (int) x, (int) (cy - 8f), 16);
        } else {
            Shapes.rect(ctx, x, cy - 8f, 16f, 16f, 3f, 0x40FFFFFF);
        }
        x += 22f;
        TextDraw.draw(ctx, text, font, x, TextDraw.centerBaseline(font, cy), Theme.TEXT);
        Shapes.popAlpha();
    }
}
