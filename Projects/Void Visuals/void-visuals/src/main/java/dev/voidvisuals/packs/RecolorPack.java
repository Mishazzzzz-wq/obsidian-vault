package dev.voidvisuals.packs;

import dev.voidvisuals.VoidVisuals;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.registry.VersionedIdentifier;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.metadata.ResourceMetadataSerializer;
import net.minecraft.util.Identifier;
import java.util.Optional;

/**
 * A resource pack that serves another pack's textures through a {@link Recipe}. Built-in packs
 * wrap the packs enabled below them (see LowerStack) and only expose the paths their recipe changes; tinted zip
 * packs wrap the zip and expose everything, recoloring its textures. Results are cached by
 * recipe key so a reload with the same settings costs nothing.
 */
public final class RecolorPack implements ResourcePack {
    private static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>();

    private final ResourcePackInfo info;
    private final ResourcePack base;
    private final boolean ownsBase;
    private final boolean onlyHandled;
    private final Recipe recipe;
    private final Supplier<byte[]> icon;
    private final String sourceKey;

    public RecolorPack(ResourcePackInfo info, ResourcePack base, boolean ownsBase, boolean onlyHandled, Recipe recipe,
                       Supplier<byte[]> icon, String sourceKey) {
        this.info = info;
        this.base = base;
        this.ownsBase = ownsBase;
        this.onlyHandled = onlyHandled;
        this.recipe = recipe;
        this.icon = icon;
        this.sourceKey = sourceKey;
    }

    /** Time spent producing textures (generation or disk-cache reads), and how many came from disk. */
    public static final java.util.concurrent.atomic.AtomicLong WORK_NANOS = new java.util.concurrent.atomic.AtomicLong();
    public static final java.util.concurrent.atomic.AtomicInteger DISK_HITS = new java.util.concurrent.atomic.AtomicInteger();
    public static final java.util.concurrent.atomic.AtomicInteger GENERATED = new java.util.concurrent.atomic.AtomicInteger();

    public static void clearCache() {
        CACHE.clear();
    }

    private boolean changes(Identifier id) {
        return recipe != null && id.getPath().endsWith(".png") && recipe.handles(id.getNamespace(), id.getPath());
    }

    /** Whether a ".png.mcmeta" belongs to a texture we serve. */
    private boolean metaOfChanged(Identifier id) {
        String p = id.getPath();
        return p.endsWith(".png.mcmeta") && changes(Identifier.of(id.getNamespace(), p.substring(0, p.length() - 7)));
    }

    @Override
    public InputSupplier<InputStream> openRoot(String... segments) {
        if (segments.length == 1 && "pack.png".equals(segments[0]) && icon != null) {
            byte[] b = icon.get();
            if (b != null) {
                return () -> new ByteArrayInputStream(b);
            }
        }
        return onlyHandled ? null : base.openRoot(segments);
    }

    @Override
    public InputSupplier<InputStream> open(ResourceType type, Identifier id) {
        if (type != ResourceType.CLIENT_RESOURCES) {
            return onlyHandled ? null : base.open(type, id);
        }
        if (changes(id)) {
            InputSupplier<InputStream> src = base.open(type, id);
            if (src == null) {
                return null;
            }
            return () -> new ByteArrayInputStream(transform(id, src));
        }
        if (onlyHandled && !metaOfChanged(id)) {
            return null;
        }
        return base.open(type, id);
    }

    private byte[] transform(Identifier id, InputSupplier<InputStream> src) throws IOException {
        String key = info.id() + "|" + sourceKey + "|" + recipe.key() + "|" + id;
        byte[] cached = CACHE.get(key);
        if (cached == null) {
            byte[] source;
            try (InputStream in = src.get()) {
                source = in.readAllBytes();
            }
            long t0 = System.nanoTime();
            cached = DiskCache.get(key, source);
            if (cached != null) {
                DISK_HITS.incrementAndGet();
            } else {
                GENERATED.incrementAndGet();
                try {
                    Img img = Img.read(new ByteArrayInputStream(source));
                    cached = recipe.apply(id.getPath(), img).png();
                    DiskCache.put(key, source, cached);
                } catch (Exception e) {
                    VoidVisuals.LOGGER.warn("Could not recolor {}: {}", id, e.toString());
                    cached = source;
                }
            }
            WORK_NANOS.addAndGet(System.nanoTime() - t0);
            CACHE.put(key, cached);
        }
        return cached;
    }

    @Override
    public void findResources(ResourceType type, String namespace, String prefix, ResultConsumer consumer) {
        if (type != ResourceType.CLIENT_RESOURCES) {
            if (!onlyHandled) {
                base.findResources(type, namespace, prefix, consumer);
            }
            return;
        }
        base.findResources(type, namespace, prefix, (id, supplier) -> {
            if (changes(id)) {
                consumer.accept(id, () -> new ByteArrayInputStream(transform(id, supplier)));
            } else if (!onlyHandled || metaOfChanged(id)) {
                consumer.accept(id, supplier);
            }
        });
    }

    @Override
    public Set<String> getNamespaces(ResourceType type) {
        if (onlyHandled) {
            return type == ResourceType.CLIENT_RESOURCES ? Set.of("minecraft") : Set.of();
        }
        return base.getNamespaces(type);
    }

    @Override
    public <T> T parseMetadata(ResourceMetadataSerializer<T> serializer) throws IOException {
        return onlyHandled ? null : base.parseMetadata(serializer);
    }

    @Override
    public ResourcePackInfo getInfo() {
        return info;
    }

    @Override
    public Optional<VersionedIdentifier> getKnownPackInfo() {
        return Optional.empty();
    }

    @Override
    public void close() {
        if (ownsBase) {
            base.close();
        }
    }
}
