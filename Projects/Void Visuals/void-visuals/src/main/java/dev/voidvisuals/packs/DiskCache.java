package dev.voidvisuals.packs;

import dev.voidvisuals.VoidVisuals;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Generated pack textures saved under config/voidvisuals/cache/packs/, named by a hash of the
 * recipe key and the source image bytes. A later launch (or reload) with the same settings and
 * sources reads them back instead of regenerating. Files unused for 14 days are removed.
 */
final class DiskCache {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("cache").resolve("packs");
    private static final long MAX_AGE_MS = 14L * 24 * 3600 * 1000;
    private static volatile boolean purged;

    private DiskCache() {
    }

    private static Path file(String key, byte[] source) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            md.update(key.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0);
            md.update(source);
            return DIR.resolve(HexFormat.of().formatHex(md.digest()) + ".png");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] get(String key, byte[] source) {
        purgeOnce();
        Path f = file(key, source);
        try {
            if (Files.isRegularFile(f)) {
                byte[] b = Files.readAllBytes(f);
                Files.setLastModifiedTime(f, FileTime.fromMillis(System.currentTimeMillis()));
                return b;
            }
        } catch (IOException ignored) {
            // Regenerate instead.
        }
        return null;
    }

    static void put(String key, byte[] source, byte[] png) {
        Path f = file(key, source);
        try {
            Files.createDirectories(DIR);
            Path tmp = f.resolveSibling(f.getFileName() + "." + Thread.currentThread().threadId() + ".tmp");
            Files.write(tmp, png);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            VoidVisuals.LOGGER.debug("Pack cache write failed: {}", e.toString());
        }
    }

    private static void purgeOnce() {
        if (purged) {
            return;
        }
        purged = true;
        if (!Files.isDirectory(DIR)) {
            return;
        }
        long cutoff = System.currentTimeMillis() - MAX_AGE_MS;
        try (Stream<Path> s = Files.list(DIR)) {
            s.forEach(p -> {
                try {
                    if (Files.getLastModifiedTime(p).toMillis() < cutoff || p.toString().endsWith(".tmp")) {
                        Files.deleteIfExists(p);
                    }
                } catch (IOException ignored) {
                    // Try again next launch.
                }
            });
        } catch (IOException ignored) {
            // Nothing to purge.
        }
    }
}
