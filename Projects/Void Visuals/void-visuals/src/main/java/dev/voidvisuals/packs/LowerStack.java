package dev.voidvisuals.packs;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.VersionedIdentifier;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.metadata.ResourceMetadataSerializer;
import net.minecraft.util.Identifier;

/**
 * Every enabled pack below one of ours, read as one pack (top wins). Built-in packs recolor what
 * this gives them, so a theme or outline stacks on top of an imported pack or another built-in
 * instead of starting again from vanilla.
 */
final class LowerStack implements ResourcePack {
    private final ResourcePackInfo info;
    /** Highest priority first. */
    private final List<ResourcePack> packs;
    private final String key;

    private LowerStack(ResourcePackInfo info, List<ResourcePack> packs, String key) {
        this.info = info;
        this.packs = packs;
        this.key = key;
    }

    static LowerStack below(ResourcePackInfo info, String id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<ResourcePack> packs = new ArrayList<>();
        StringBuilder key = new StringBuilder();
        for (ResourcePackProfile p : mc.getResourcePackManager().getEnabledProfiles()) {
            if (p.getId().equals(id)) {
                break;
            }
            try {
                packs.add(0, p.createResourcePack());
                key.append(p.getId()).append(';');
            } catch (RuntimeException e) {
                // A pack that will not open is skipped here as it is by the game.
            }
        }
        if (packs.isEmpty()) {
            packs.add(mc.getDefaultResourcePack());
        }
        return new LowerStack(info, packs, key.toString());
    }

    /** Which packs are below, for cache keys. */
    String key() {
        return key;
    }

    @Override
    public InputSupplier<InputStream> openRoot(String... segments) {
        return null;
    }

    @Override
    public InputSupplier<InputStream> open(ResourceType type, Identifier id) {
        for (ResourcePack p : packs) {
            InputSupplier<InputStream> s = p.open(type, id);
            if (s != null) {
                return s;
            }
        }
        return null;
    }

    @Override
    public void findResources(ResourceType type, String namespace, String prefix, ResultConsumer consumer) {
        Map<Identifier, InputSupplier<InputStream>> found = new LinkedHashMap<>();
        for (int i = packs.size() - 1; i >= 0; i--) {
            packs.get(i).findResources(type, namespace, prefix, found::put);
        }
        found.forEach(consumer);
    }

    @Override
    public Set<String> getNamespaces(ResourceType type) {
        Set<String> out = new LinkedHashSet<>();
        for (ResourcePack p : packs) {
            out.addAll(p.getNamespaces(type));
        }
        return out;
    }

    @Override
    public <T> T parseMetadata(ResourceMetadataSerializer<T> serializer) {
        return null;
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
        ResourcePack vanilla = MinecraftClient.getInstance().getDefaultResourcePack();
        for (ResourcePack p : packs) {
            if (p != vanilla) {
                p.close();
            }
        }
    }
}
