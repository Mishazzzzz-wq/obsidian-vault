package dev.voidvisuals.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Config share codes: the config JSON, gzip-compressed, then Base64-encoded. */
public final class ShareCodes {
    /** Decompressed codes larger than this are rejected, so a hostile code cannot exhaust memory. */
    private static final int MAX_DECOMPRESSED_BYTES = 1 << 20;

    private ShareCodes() {
    }

    public static String encode(JsonObject json) {
        byte[] raw = JsonFiles.GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(raw.length / 2 + 64);
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(raw);
        } catch (IOException e) {
            throw new IllegalStateException("gzip into memory cannot fail", e);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    /** Decodes a share code. Throws {@link IllegalArgumentException} with a readable message on bad input. */
    public static JsonObject decode(String code) {
        String trimmed = code == null ? "" : code.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Clipboard is empty");
        }
        byte[] compressed;
        try {
            compressed = Base64.getDecoder().decode(trimmed);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Not a Void Visuals code");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                if (out.size() > MAX_DECOMPRESSED_BYTES) {
                    throw new IllegalArgumentException("Code is too large");
                }
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Code is damaged");
        }
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(out.toString(StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Code is damaged");
        }
        if (!parsed.isJsonObject() || !parsed.getAsJsonObject().has("modules")) {
            throw new IllegalArgumentException("Not a Void Visuals code");
        }
        return parsed.getAsJsonObject();
    }
}
