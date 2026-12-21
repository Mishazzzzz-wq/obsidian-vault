package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.setting.TextSetting;
import dev.voidvisuals.spotify.SpotifyClient;
import dev.voidvisuals.spotify.SpotifyClient.Track;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.util.ColorUtil;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Shows the song playing on your Spotify account in a small HUD card (cover, title, artist,
 * progress), with optional play/pause/skip keys. Read-only use of your own account through the
 * Spotify Web API; nothing is sent to the Minecraft server.
 */
public final class Spotify extends Module {
    private static final List<String> POSITIONS = List.of("Top Left", "Top Right", "Bottom Left", "Bottom Right");
    private static final boolean MOCK = System.getProperty("voidvisuals.devSpotifyMock") != null;
    private static final long MIN_BACKOFF = 5_000L;
    private static final long MAX_BACKOFF = 5 * 60_000L;

    private final TextSetting clientId = addSetting(new TextSetting("Client ID",
            "From your app at developer.spotify.com (see README)", "", 64));
    private final ActionSetting account = addSetting(new ActionSetting("Account", "Link opens Spotify's login in your browser",
            List.of("Link account", "Unlink"), "Run", this::accountAction));
    private final ModeSetting position = addSetting(new ModeSetting("Position", "HUD corner", "Top Left", POSITIONS));
    private final NumberSetting scale = addSetting(new NumberSetting("Scale", "Card size", 1, 0.6, 1.6, 0.05).suffix("x"));
    private final NumberSetting offsetX = addSetting(new NumberSetting("Offset X", "Distance from the side", 6, 0, 200, 1));
    private final NumberSetting offsetY = addSetting(new NumberSetting("Offset Y", "Distance from the top or bottom", 6, 0, 200, 1));
    private final BooleanSetting showCover = addSetting(new BooleanSetting("Show Cover", "Album cover on the left", true));
    private final BooleanSetting showProgress = addSetting(new BooleanSetting("Show Progress", "Progress bar and times", true));
    private final BooleanSetting hidePaused = addSetting(new BooleanSetting("Hide When Paused", "Only show while music plays", false));
    private final NumberSetting background = addSetting(new NumberSetting("Background", "Card opacity", 0.85, 0, 1, 0.05));
    private final KeybindSetting playKey = addSetting(new KeybindSetting("Play/Pause Key", "Needs Spotify Premium", KeybindSetting.UNBOUND));
    private final KeybindSetting nextKey = addSetting(new KeybindSetting("Next Key", "Needs Spotify Premium", KeybindSetting.UNBOUND));
    private final KeybindSetting prevKey = addSetting(new KeybindSetting("Previous Key", "Needs Spotify Premium", KeybindSetting.UNBOUND));

    private SpotifyClient client;
    private volatile Track track;
    private boolean polling;
    private long nextPollAt;
    private long backoff = MIN_BACKOFF;
    private boolean warnedNotLinked;
    private long shownSince = -1L;

    private String artUrl;
    private Identifier artTexture;
    private boolean artLoading;
    private int artGeneration;

    public Spotify() {
        super("Spotify", "Shows the song playing on your Spotify", Category.UTILITY);
        VoidVisuals.events().subscribe(Events.HudRender.class, e -> render(e.context));
    }

    private SpotifyClient client() {
        if (client == null) {
            client = new SpotifyClient();
            if (clientId.get().isBlank() && !client.clientId().isEmpty()) {
                clientId.set(client.clientId());
            }
        }
        return client;
    }

    @Override
    protected void onSettingChanged(Setting<?> setting) {
        if (setting == clientId && client != null) {
            client.setClientId(clientId.get());
        }
    }

    @Override
    protected void onEnable() {
        nextPollAt = 0L;
        backoff = MIN_BACKOFF;
        warnedNotLinked = false;
        if (!MOCK && !client().linked()) {
            Notifications.push("Spotify: paste your Client ID and press Link (see README)");
            warnedNotLinked = true;
        }
    }

    @Override
    protected void onDisable() {
        track = null;
        shownSince = -1L;
        dropArt();
    }

    private void accountAction(int option) {
        if (option == 1) {
            client().unlink();
            track = null;
            dropArt();
            Notifications.push("Spotify unlinked");
            return;
        }
        client().setClientId(clientId.get());
        Notifications.push("Spotify: finish linking in your browser");
        client().link(err -> MinecraftClient.getInstance().execute(() -> {
            if (err == null) {
                Notifications.push("Spotify linked");
                nextPollAt = 0L;
                backoff = MIN_BACKOFF;
            } else {
                Notifications.push("Spotify: " + err);
            }
        }));
    }

    @Override
    public void onTick() {
        long now = System.currentTimeMillis();
        if (MOCK) {
            if (track == null) {
                track = new Track("mock", "Midnight Circuit", "Void Visuals Demo", "Neon Nights", "mock:art",
                        83_000L, 214_000L, true, now);
            }
            ensureArt(track.artUrl());
            return;
        }
        if (polling || now < nextPollAt) {
            return;
        }
        SpotifyClient c = client();
        if (!c.linked()) {
            track = null;
            nextPollAt = now + 2_000L;
            return;
        }
        polling = true;
        c.poll().whenComplete((poll, err) -> MinecraftClient.getInstance().execute(() -> onPoll(poll)));
    }

    private void onPoll(SpotifyClient.Poll poll) {
        polling = false;
        long now = System.currentTimeMillis();
        if (poll == null) {
            nextPollAt = now + backoff;
            backoff = Math.min(backoff * 2, MAX_BACKOFF);
            return;
        }
        switch (poll.status()) {
            case OK -> {
                track = poll.track();
                backoff = MIN_BACKOFF;
                Track t = track;
                long left = t.durationMs() - t.progressMs();
                // Poll every 3 s while playing (sooner right after a song ends), 6 s while paused.
                nextPollAt = now + (t.playing() ? Math.max(1_000L, Math.min(3_000L, left + 500L)) : 6_000L);
                ensureArt(t.artUrl());
            }
            case NOTHING -> {
                track = null;
                backoff = MIN_BACKOFF;
                nextPollAt = now + 8_000L;
            }
            case UNAUTHORIZED -> nextPollAt = now + 1_000L;
            case NOT_LINKED -> {
                track = null;
                nextPollAt = now + 2_000L;
                if (!warnedNotLinked) {
                    Notifications.push("Spotify link expired, press Link again");
                    warnedNotLinked = true;
                }
            }
            case RATE_LIMITED -> nextPollAt = now + Math.max(poll.retryAfterMs(), backoff);
            case OFFLINE, ERROR -> {
                nextPollAt = now + backoff;
                backoff = Math.min(backoff * 2, MAX_BACKOFF);
            }
        }
    }

    @Override
    public void onKeyPressed(int key) {
        if (key == KeybindSetting.UNBOUND || MOCK) {
            return;
        }
        SpotifyClient.Command cmd = null;
        if (key == playKey.get()) {
            Track t = track;
            cmd = t != null && t.playing() ? SpotifyClient.Command.PAUSE : SpotifyClient.Command.PLAY;
        } else if (key == nextKey.get()) {
            cmd = SpotifyClient.Command.NEXT;
        } else if (key == prevKey.get()) {
            cmd = SpotifyClient.Command.PREVIOUS;
        }
        if (cmd == null) {
            return;
        }
        client().command(cmd, err -> MinecraftClient.getInstance().execute(() -> {
            if (err != null) {
                Notifications.push("Spotify: " + err);
            }
            nextPollAt = System.currentTimeMillis() + 400L; // refresh the card soon
        }));
    }

    // ---- Album art: disk cache, decoded off-thread, uploaded on the game thread ---------------

    private void ensureArt(String url) {
        if (!showCover.get() || url == null || url.isEmpty() || url.equals(artUrl) || artLoading) {
            return;
        }
        artUrl = url;
        artLoading = true;
        int gen = ++artGeneration;
        CompletableFuture<NativeImage> future;
        if (url.startsWith("mock:")) {
            future = CompletableFuture.supplyAsync(Spotify::mockCover);
        } else {
            Path cached = artCache(url);
            if (Files.isRegularFile(cached)) {
                future = CompletableFuture.supplyAsync(() -> {
                    try {
                        touch(cached);
                        return NativeImage.read(Files.readAllBytes(cached));
                    } catch (Exception ex) {
                        return null;
                    }
                });
            } else {
                future = client().download(url).thenApply(bytes -> bytes == null ? null : decodeAndCache(bytes, cached));
            }
        }
        future.whenComplete((img, err) -> MinecraftClient.getInstance().execute(() -> {
            artLoading = false;
            if (gen != artGeneration || img == null || !isEnabled()) {
                if (img != null) {
                    img.close();
                }
                return;
            }
            dropArtTexture();
            Identifier id = Identifier.of(VoidVisuals.MOD_ID, "spotify/cover_" + gen);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id,
                    new NativeImageBackedTexture(() -> "voidvisuals spotify cover", img));
            artTexture = id;
        }));
    }

    /** Spotify covers are JPEG; Minecraft only reads PNG, so decode with ImageIO and store a PNG copy. */
    private static NativeImage decodeAndCache(byte[] bytes, Path cached) {
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(bytes));
            if (src == null) {
                return null;
            }
            int size = Math.min(128, Math.min(src.getWidth(), src.getHeight()));
            NativeImage img = new NativeImage(size, size, false);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int sx = x * src.getWidth() / size;
                    int sy = y * src.getHeight() / size;
                    img.setColorArgb(x, y, 0xFF000000 | src.getRGB(sx, sy));
                }
            }
            try {
                Files.createDirectories(cached.getParent());
                Path tmp = cached.resolveSibling(cached.getFileName() + ".tmp");
                img.writeTo(tmp);
                Files.move(tmp, cached, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
                // The cover still shows; it just isn't cached.
            }
            return img;
        } catch (Exception ex) {
            return null;
        }
    }

    private static Path artCache(String url) {
        String name;
        try {
            name = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            name = Integer.toHexString(url.hashCode());
        }
        return FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("cache").resolve("spotify").resolve(name + ".png");
    }

    private static void touch(Path p) {
        try {
            Files.setLastModifiedTime(p, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis()));
        } catch (Exception ignored) {
            // Only used for pruning.
        }
    }

    /** Dev screenshots: a generated gradient cover, no network. */
    private static NativeImage mockCover() {
        NativeImage img = new NativeImage(64, 64, false);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                float t = (x + y) / 126f;
                int r = (int) (40 + 180 * t);
                int g = (int) (20 + 40 * (1 - t));
                int b = (int) (120 + 120 * (1 - t));
                float dx = x - 40;
                float dy = y - 24;
                if (dx * dx + dy * dy < 140) {
                    r = 255;
                    g = 200;
                    b = 120;
                }
                img.setColorArgb(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
        }
        return img;
    }

    private void dropArt() {
        artUrl = null;
        artGeneration++;
        dropArtTexture();
    }

    private void dropArtTexture() {
        if (artTexture != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(artTexture);
            artTexture = null;
        }
    }

    // ---- HUD card --------------------------------------------------------------------------------

    private void render(DrawContext ctx) {
        Track t = track;
        if (!isEnabled() || t == null || (hidePaused.get() && !t.playing())) {
            shownSince = -1L;
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) {
            return;
        }
        long now = System.currentTimeMillis();
        if (shownSince < 0) {
            shownSince = now;
        }
        float fade = Math.min(1f, (now - shownSince) / 250f);
        float s = scale.get().floatValue();
        boolean cover = showCover.get();
        boolean progress = showProgress.get() && t.durationMs() > 0;
        float w = 150f;
        float h = progress ? 46f : 36f;
        float pad = 6f;
        float art = h - pad * 2f;

        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        String pos = position.get();
        float ox = offsetX.get().floatValue();
        float oy = offsetY.get().floatValue();
        float x = pos.endsWith("Right") ? sw - ox - w * s : ox;
        float y = pos.startsWith("Bottom") ? sh - oy - h * s : oy;

        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor() * s);
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(s, s);
        Shapes.pushAlpha(fade);
        int bgAlpha = Math.round(background.get().floatValue() * 255f);
        Shapes.shadow(ctx, 0f, 0f, w, h, 8f, 8f, (Math.round(bgAlpha * 0.5f) << 24));
        Shapes.rect(ctx, 0f, 0f, w, h, 8f, (bgAlpha << 24) | 0x141418);

        float tx = pad;
        if (cover) {
            if (artTexture != null) {
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, artTexture, Math.round(pad), Math.round(pad), 0f, 0f,
                        Math.round(art), Math.round(art), Math.round(art), Math.round(art), Math.round(art), Math.round(art),
                        ColorUtil.fade(0xFFFFFFFF, fade));
            } else {
                Shapes.rect(ctx, pad, pad, art, art, 4f, 0x30FFFFFF);
            }
            tx = pad + art + 7f;
        }
        float textW = w - tx - pad;
        // Small Spotify-green dot that pulses while playing.
        int green = 0xFF1ED760;
        float dotR = t.playing() ? 2f + 0.4f * (float) Math.sin(now / 300.0) : 2f;
        Shapes.circle(ctx, w - pad - 2f, pad + 3f, dotR, t.playing() ? green : 0xFF6A6A72);
        float titleBase = pad + FontStyle.LABEL.capHeight() + 1f;
        TextDraw.draw(ctx, TextDraw.ellipsize(t.title(), FontStyle.LABEL, textW - 8f), FontStyle.LABEL, tx, titleBase, Theme.TEXT);
        TextDraw.draw(ctx, TextDraw.ellipsize(t.artist(), FontStyle.SMALL, textW), FontStyle.SMALL, tx, titleBase + 11f, Theme.SUBTEXT);

        if (progress) {
            long p = t.playing() ? Math.min(t.durationMs(), t.progressMs() + (now - t.fetchedAt())) : t.progressMs();
            float frac = Math.max(0f, Math.min(1f, p / (float) t.durationMs()));
            float barY = h - pad - 3f;
            String left = time(p);
            String right = time(t.durationMs());
            float lw = TextDraw.width(left, FontStyle.CAPTION);
            float rw = TextDraw.width(right, FontStyle.CAPTION);
            float bx = tx + lw + 4f;
            float bw = textW - lw - rw - 8f;
            TextDraw.draw(ctx, left, FontStyle.CAPTION, tx, barY + 2.5f, Theme.SUBTEXT);
            TextDraw.draw(ctx, right, FontStyle.CAPTION, tx + textW - rw, barY + 2.5f, Theme.SUBTEXT);
            Shapes.rect(ctx, bx, barY, bw, 3f, 1.5f, 0x33FFFFFF);
            Shapes.rect(ctx, bx, barY, Math.max(3f, bw * frac), 3f, 1.5f, t.playing() ? green : 0xFFB0B0B8);
        }
        Shapes.popAlpha();
        m.popMatrix();
        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor());
    }

    private static String time(long ms) {
        long secs = ms / 1000L;
        return (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
    }
}
