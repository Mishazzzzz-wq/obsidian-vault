package dev.voidvisuals.schematic;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The schematic you put down and where. Kept in its own file, not in the settings, so your coordinates don't end up in a
 * config you share.
 */
public final class PlacedSchematic {
    private static final Gson GSON = new Gson();

    private record Saved(String world, String file, int turns, int x, int y, int z) {
    }

    private Saved saved;
    private Blueprint blueprint;
    /** The world the file was last checked for. */
    private String checked;

    /** The schematic in this world, or null. */
    public Blueprint get() {
        String world = world();
        if (world != null && !world.equals(checked)) {
            checked = world;
            restore(world);
        }
        return blueprint;
    }

    /** Loads a file and puts it in front of the player, who then stands two blocks away from its front. */
    public void put(String file) throws IOException {
        Schematic schematic = SchematicFiles.load(file);
        BlockPos at = inFront(schematic);
        checked = world();
        set(new Saved(checked, file, 0, at.getX(), at.getY(), at.getZ()), schematic);
    }

    public void putInFront() {
        BlockPos at = inFront(blueprint.schematic);
        set(new Saved(saved.world, saved.file, saved.turns, at.getX(), at.getY(), at.getZ()), blueprint.schematic);
    }

    public void move(Direction way) {
        set(new Saved(saved.world, saved.file, saved.turns, saved.x + way.getOffsetX(), saved.y + way.getOffsetY(), saved.z + way.getOffsetZ()),
                blueprint.schematic);
    }

    public void turn() {
        set(new Saved(saved.world, saved.file, (saved.turns + 1) % 4, saved.x, saved.y, saved.z), blueprint.schematic.turned());
    }

    public void remove() {
        set(null, null);
    }

    private void set(Saved next, Schematic schematic) {
        saved = next;
        blueprint = next == null ? null : new Blueprint(schematic, new BlockPos(next.x, next.y, next.z));
        try {
            if (next == null) {
                Files.deleteIfExists(file());
            } else {
                Files.createDirectories(file().getParent());
                Files.writeString(file(), GSON.toJson(next));
            }
        } catch (IOException ignored) {
            // It's still there until the game closes.
        }
    }

    private void restore(String world) {
        saved = null;
        blueprint = null;
        try {
            Saved s = Files.exists(file()) ? GSON.fromJson(Files.readString(file()), Saved.class) : null;
            if (s != null && world.equals(s.world)) {
                Schematic schematic = SchematicFiles.load(s.file);
                for (int i = 0; i < s.turns; i++) {
                    schematic = schematic.turned();
                }
                saved = s;
                blueprint = new Blueprint(schematic, new BlockPos(s.x, s.y, s.z));
            }
        } catch (IOException | JsonParseException ignored) {
            // The file is gone or broken: nothing is placed.
        }
    }

    private static BlockPos inFront(Schematic s) {
        var self = MinecraftClient.getInstance().player;
        BlockPos feet = self.getBlockPos();
        return switch (self.getHorizontalFacing()) {
            case NORTH -> feet.add(-s.sizeX() / 2, 0, -s.sizeZ() - 1);
            case SOUTH -> feet.add(-s.sizeX() / 2, 0, 2);
            case WEST -> feet.add(-s.sizeX() - 1, 0, -s.sizeZ() / 2);
            default -> feet.add(2, 0, -s.sizeZ() / 2);
        };
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("schematic.json");
    }

    /** Server or world and dimension, or null outside of one. */
    private static String world() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return null;
        }
        String place = client.getCurrentServerEntry() != null ? client.getCurrentServerEntry().address
                : client.getServer() != null ? client.getServer().getSaveProperties().getLevelName() : "";
        return place + "/" + client.world.getRegistryKey().getValue();
    }
}
