package dev.voidvisuals.nameswitch;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.regex.Pattern;

/**
 * Looks up a username with the official Mojang API and downloads its skin and cape. Everything
 * runs on Java's async HTTP client, never on the render thread.
 *
 * <ol>
 *   <li>{@code api.mojang.com/users/profiles/minecraft/<name>} gives the UUID and exact name.</li>
 *   <li>{@code sessionserver.mojang.com/session/minecraft/profile/<uuid>} gives the textures
 *   property (base64 JSON with the skin URL, slim/classic model and cape URL).</li>
 *   <li>The PNGs come from {@code textures.minecraft.net}.</li>
 * </ol>
 */
public final class SkinFetcher {
    public static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");

    /** Why a fetch failed, so the page can say something useful. */
    public enum Failure {
        INVALID_NAME, NOT_FOUND, RATE_LIMITED, OFFLINE, BAD_RESPONSE
    }

    public static final class FetchException extends RuntimeException {
        public final Failure failure;

        FetchException(Failure failure, String message) {
            super(message);
            this.failure = failure;
        }
    }

    /** Result of a successful fetch: the profile plus the downloaded PNG bytes (cape may be null). */
    public record Fetched(String name, String uuid, boolean slim, String skinUrl, String capeUrl, byte[] skin, byte[] cape) {
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private SkinFetcher() {
    }

    public static CompletableFuture<Fetched> fetch(String name) {
        if (!VALID_NAME.matcher(name).matches()) {
            return CompletableFuture.failedFuture(new FetchException(Failure.INVALID_NAME,
                    "Usernames are 1–16 letters, digits or _"));
        }
        return getJson("https://api.mojang.com/users/profiles/minecraft/" + name)
                .thenCompose(profile -> {
                    String id = profile.get("id").getAsString();
                    String exact = profile.has("name") ? profile.get("name").getAsString() : name;
                    return getJson("https://sessionserver.mojang.com/session/minecraft/profile/" + id)
                            .thenCompose(session -> readTextures(exact, id, session));
                });
    }

    private static CompletableFuture<Fetched> readTextures(String name, String id, JsonObject session) {
        String skinUrl = null;
        String capeUrl = null;
        boolean slim = false;
        if (session.has("properties")) {
            for (var e : session.getAsJsonArray("properties")) {
                JsonObject prop = e.getAsJsonObject();
                if (!"textures".equals(prop.get("name").getAsString())) {
                    continue;
                }
                String json = new String(Base64.getDecoder().decode(prop.get("value").getAsString()), StandardCharsets.UTF_8);
                JsonObject textures = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures");
                if (textures != null && textures.has("SKIN")) {
                    JsonObject skin = textures.getAsJsonObject("SKIN");
                    skinUrl = secure(skin.get("url").getAsString());
                    slim = skin.has("metadata") && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                }
                if (textures != null && textures.has("CAPE")) {
                    capeUrl = secure(textures.getAsJsonObject("CAPE").get("url").getAsString());
                }
            }
        }
        if (skinUrl == null) {
            // No custom skin: the default skin for that UUID is used instead.
            return CompletableFuture.completedFuture(new Fetched(name, id, false, null, null, null, null));
        }
        final String s = skinUrl;
        final String c = capeUrl;
        final boolean sl = slim;
        CompletableFuture<byte[]> skinBytes = getBytes(s);
        CompletableFuture<byte[]> capeBytes = c == null ? CompletableFuture.completedFuture(null)
                : getBytes(c).exceptionally(err -> null);
        return skinBytes.thenCombine(capeBytes, (sk, ca) -> new Fetched(name, id, sl, s, c, sk, ca));
    }

    private static String secure(String url) {
        return url.startsWith("http://") ? "https://" + url.substring(7) : url;
    }

    private static HttpRequest request(String url) {
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                .header("User-Agent", "VoidVisuals").GET().build();
    }

    private static CompletableFuture<JsonObject> getJson(String url) {
        return HTTP.sendAsync(request(url), HttpResponse.BodyHandlers.ofString())
                .handle((resp, err) -> {
                    check(resp, err);
                    try {
                        return JsonParser.parseString(resp.body()).getAsJsonObject();
                    } catch (RuntimeException e) {
                        throw new FetchException(Failure.BAD_RESPONSE, "Mojang sent something unexpected");
                    }
                });
    }

    private static CompletableFuture<byte[]> getBytes(String url) {
        return HTTP.sendAsync(request(url), HttpResponse.BodyHandlers.ofByteArray())
                .handle((resp, err) -> {
                    check(resp, err);
                    return resp.body();
                });
    }

    private static void check(HttpResponse<?> resp, Throwable err) {
        if (err != null) {
            Throwable cause = err instanceof CompletionException && err.getCause() != null ? err.getCause() : err;
            if (cause instanceof FetchException fe) {
                throw fe;
            }
            if (cause instanceof IOException) {
                throw new FetchException(Failure.OFFLINE, "Can't reach Mojang (offline?)");
            }
            throw new FetchException(Failure.BAD_RESPONSE, cause.toString());
        }
        int code = resp.statusCode();
        if (code == 204 || code == 404) {
            throw new FetchException(Failure.NOT_FOUND, "No player with that name");
        }
        if (code == 429) {
            throw new FetchException(Failure.RATE_LIMITED, "Mojang rate limit hit");
        }
        if (code != 200) {
            throw new FetchException(Failure.BAD_RESPONSE, "Mojang returned " + code);
        }
    }
}
