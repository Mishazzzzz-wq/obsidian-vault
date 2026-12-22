package dev.voidvisuals.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

/**
 * Asks Claude whether a picture shows a good base. Only works with your own API key in
 * {@code config/voidvisuals/claude-key.txt}, which is kept out of the settings so that configs and share codes never
 * contain it. Only the picture and the block counts are sent: no names, coordinates or server.
 *
 * <p>Plain HTTP instead of Anthropic's Java library, which would make the mod many times bigger.
 */
public final class BaseAi {
    private static final Path KEY_FILE = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("claude-key.txt");
    /** Dev-only: another address, for tests without the real service. */
    private static final String SERVER = System.getProperty("voidvisuals.devAi", "https://api.anthropic.com");
    private static final String API_VERSION = "2026-10-21";
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final String QUESTION = """
            This is a screenshot from Minecraft, taken with a free camera at a spot that may be a player's base. \
            Blocks counted in the 5x5 chunks around it: %s.
            Decide whether this is a good base: built by players and worth visiting, with storage, farms or workshops. \
            Villages, dungeons, mineshafts, trial chambers and other generated structures are not bases, and neither is \
            a small shelter or an abandoned, emptied place. The picture can be dark or partly blocked; then rely on the counts. \
            Give the reason in one short sentence.""";
    private static final String SCHEMA = """
            {"type":"object","properties":{"good_base":{"type":"boolean"},"reason":{"type":"string"}},\
            "required":["good_base","reason"],"additionalProperties":false}""";

    /** The newest Opus model the key can use. Looked up once, so the mod doesn't go stale with a fixed name. */
    private static volatile String model;

    public record Verdict(boolean good, String reason) {
    }

    private BaseAi() {
    }

    public static boolean hasKey() {
        return key() != null;
    }

    private static String key() {
        try {
            String key = Files.isRegularFile(KEY_FILE) ? Files.readString(KEY_FILE).strip() : "";
            return key.isEmpty() ? null : key;
        } catch (IOException e) {
            return null;
        }
    }

    public static CompletableFuture<Verdict> judge(byte[] png, String contents) {
        String key = key();
        if (key == null) {
            return CompletableFuture.failedFuture(new IOException("no API key"));
        }
        return model(key).thenCompose(id -> send(message(key, body(id, png, contents)), true)).thenApply(BaseAi::read);
    }

    private static CompletableFuture<String> model(String key) {
        if (model != null) {
            return CompletableFuture.completedFuture(model);
        }
        return send(request(key, "/v1/models?limit=100").GET().build(), true).thenApply(answer -> {
            String newest = null;
            String created = "";
            for (JsonElement e : answer.getAsJsonArray("data")) {
                JsonObject o = e.getAsJsonObject();
                String at = o.get("created_at").getAsString();
                if (o.get("id").getAsString().startsWith("claude-opus-") && at.compareTo(created) > 0) {
                    newest = o.get("id").getAsString();
                    created = at;
                }
            }
            if (newest == null) {
                throw new CompletionException(new IOException("the key has no Opus model"));
            }
            model = newest;
            return newest;
        });
    }

    private static String body(String model, byte[] png, String contents) {
        JsonObject source = new JsonObject();
        source.addProperty("type", "base64");
        source.addProperty("media_type", "image/png");
        source.addProperty("data", Base64.getEncoder().encodeToString(png));
        JsonObject image = new JsonObject();
        image.addProperty("type", "image");
        image.add("source", source);
        JsonObject text = new JsonObject();
        text.addProperty("type", "text");
        text.addProperty("text", QUESTION.formatted(contents));
        JsonArray content = new JsonArray();
        content.add(image);
        content.add(text);
        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.add("content", content);
        JsonArray messages = new JsonArray();
        messages.add(user);
        JsonObject format = new JsonObject();
        format.addProperty("type", "json_schema");
        format.add("schema", JsonParser.parseString(SCHEMA));
        JsonObject output = new JsonObject();
        output.addProperty("effort", "low");
        output.add("format", format);
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", 4000);
        body.add("output_config", output);
        body.add("messages", messages);
        return body.toString();
    }

    private static HttpRequest message(String key, String body) {
        return request(key, "/v1/messages").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private static HttpRequest.Builder request(String key, String path) {
        return HttpRequest.newBuilder(URI.create(SERVER + path)).timeout(TIMEOUT)
                .header("x-api-key", key).header("anthropic-version", API_VERSION);
    }

    /** Sends a request, and once more after a moment if the service is busy. */
    private static CompletableFuture<JsonObject> send(HttpRequest request, boolean retry) {
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenCompose(response -> {
            int status = response.statusCode();
            if (status == 200) {
                return CompletableFuture.completedFuture(JsonParser.parseString(response.body()).getAsJsonObject());
            }
            if (retry && (status == 429 || status >= 500)) {
                return CompletableFuture.supplyAsync(() -> null, CompletableFuture.delayedExecutor(4, TimeUnit.SECONDS))
                        .thenCompose(nothing -> send(request, false));
            }
            return CompletableFuture.failedFuture(new IOException("HTTP " + status + (status == 401 ? ": the key is wrong" : "")));
        });
    }

    private static Verdict read(JsonObject answer) {
        String stop = answer.get("stop_reason").getAsString();
        if (!stop.equals("end_turn")) {
            throw new CompletionException(new IOException("no verdict: " + stop));
        }
        String json = null;
        for (JsonElement block : answer.getAsJsonArray("content")) {
            if (block.getAsJsonObject().get("type").getAsString().equals("text")) {
                json = block.getAsJsonObject().get("text").getAsString();
            }
        }
        if (json == null) {
            throw new CompletionException(new IOException("empty answer"));
        }
        JsonObject verdict = JsonParser.parseString(json).getAsJsonObject();
        return new Verdict(verdict.get("good_base").getAsBoolean(), verdict.get("reason").getAsString());
    }
}
