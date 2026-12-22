package dev.voidvisuals.schematic;

import com.mojang.serialization.Dynamic;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockState;
import net.minecraft.datafixer.Schemas;
import net.minecraft.datafixer.TypeReferences;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Reads schematics: Litematica (.litematic), Sponge/WorldEdit (.schem) and structure block files (.nbt). */
public final class SchematicFiles {
    private static final long MAX_BYTES = 512L << 20;
    private static final long MAX_VOLUME = 64_000_000;

    private SchematicFiles() {
    }

    /** The folder Litematica uses too, so its files show up here. */
    public static Path directory() {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("schematics");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
            // Listing it comes up empty then.
        }
        return dir;
    }

    /** Paths inside the folder, subfolders included, in order. */
    public static List<String> list() {
        Path dir = directory();
        try (Stream<Path> files = Files.walk(dir, 5)) {
            return files.filter(Files::isRegularFile).filter(p -> isSchematic(p.getFileName().toString()))
                    .map(p -> dir.relativize(p).toString()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        } catch (IOException | java.io.UncheckedIOException e) {
            return List.of();
        }
    }

    private static boolean isSchematic(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".litematic") || n.endsWith(".schem") || n.endsWith(".nbt");
    }

    public static Schematic load(String file) throws IOException {
        return load(directory().resolve(file));
    }

    static Schematic load(Path path) throws IOException {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        try {
            NbtCompound root = NbtIo.readCompressed(path, NbtSizeTracker.of(MAX_BYTES));
            List<Schematic.Cell> cells = new ArrayList<>();
            if (root.contains("Regions")) {
                litematic(root, cells);
            } else if (root.contains("Schematic") || root.contains("BlockData")) {
                sponge(root.getCompound("Schematic").orElse(root), cells);
            } else if (root.contains("blocks")) {
                structure(root, cells);
            } else {
                throw new IOException("not a schematic this can read");
            }
            if (cells.isEmpty()) {
                throw new IOException("no blocks in it");
            }
            return Schematic.of(name.substring(0, dot), cells);
        } catch (RuntimeException e) {
            // Broken files fail in all sorts of places.
            throw new IOException("the file is damaged", e);
        }
    }

    private static void litematic(NbtCompound root, List<Schematic.Cell> out) throws IOException {
        int version = root.getInt("MinecraftDataVersion", 0);
        NbtCompound regions = root.getCompoundOrEmpty("Regions");
        for (String key : regions.getKeys()) {
            NbtCompound region = regions.getCompoundOrEmpty(key);
            NbtCompound position = region.getCompoundOrEmpty("Position");
            NbtCompound size = region.getCompoundOrEmpty("Size");
            int sx = size.getInt("x", 0);
            int sy = size.getInt("y", 0);
            int sz = size.getInt("z", 0);
            // Negative sizes reach back from the position.
            int x0 = position.getInt("x", 0) + Math.min(0, sx + 1);
            int y0 = position.getInt("y", 0) + Math.min(0, sy + 1);
            int z0 = position.getInt("z", 0) + Math.min(0, sz + 1);
            sx = Math.abs(sx);
            sy = Math.abs(sy);
            sz = Math.abs(sz);
            checkVolume(sx, sy, sz);
            BlockState[] palette = palette(region.getListOrEmpty("BlockStatePalette"), version);
            long[] data = region.getLongArray("BlockStates").orElseThrow();
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.length - 1));
            long mask = (1L << bits) - 1;
            long bit = 0;
            for (int y = 0; y < sy; y++) {
                for (int z = 0; z < sz; z++) {
                    for (int x = 0; x < sx; x++, bit += bits) {
                        int word = (int) (bit >> 6);
                        int offset = (int) (bit & 63);
                        long value = data[word] >>> offset;
                        if (offset + bits > 64) {
                            value |= data[word + 1] << (64 - offset);
                        }
                        add(out, x0 + x, y0 + y, z0 + z, palette[(int) (value & mask)]);
                    }
                }
            }
        }
    }

    private static void sponge(NbtCompound root, List<Schematic.Cell> out) throws IOException {
        int version = root.getInt("DataVersion", 0);
        // Version 3 keeps the blocks one level deeper.
        NbtCompound blocks = root.getCompound("Blocks").orElse(root);
        byte[] data = blocks.getByteArray("Data").or(() -> blocks.getByteArray("BlockData")).orElseThrow();
        int sx = root.getShort("Width", (short) 0) & 0xFFFF;
        int sy = root.getShort("Height", (short) 0) & 0xFFFF;
        int sz = root.getShort("Length", (short) 0) & 0xFFFF;
        checkVolume(sx, sy, sz);
        NbtCompound names = blocks.getCompoundOrEmpty("Palette");
        BlockState[] palette = new BlockState[names.getKeys().stream().mapToInt(k -> names.getInt(k, 0) + 1).max().orElse(0)];
        for (String key : names.getKeys()) {
            palette[names.getInt(key, 0)] = state(parse(key), version);
        }
        int at = 0;
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++) {
                    int value = 0;
                    int shift = 0;
                    byte b;
                    do {
                        b = data[at++];
                        value |= (b & 0x7F) << shift;
                        shift += 7;
                    } while (b < 0);
                    add(out, x, y, z, palette[value]);
                }
            }
        }
    }

    private static void structure(NbtCompound root, List<Schematic.Cell> out) {
        int version = root.getInt("DataVersion", 0);
        // Shipwrecks and the like come in several woods: the first will do.
        NbtList names = root.getList("palette").orElseGet(() -> (NbtList) root.getListOrEmpty("palettes").get(0));
        BlockState[] palette = palette(names, version);
        for (NbtElement e : root.getListOrEmpty("blocks")) {
            NbtCompound block = (NbtCompound) e;
            NbtList pos = block.getListOrEmpty("pos");
            add(out, pos.getInt(0, 0), pos.getInt(1, 0), pos.getInt(2, 0), palette[block.getInt("state", 0)]);
        }
    }

    private static void checkVolume(int sx, int sy, int sz) throws IOException {
        if ((long) sx * sy * sz > MAX_VOLUME) {
            throw new IOException("it is too big");
        }
    }

    private static void add(List<Schematic.Cell> out, int x, int y, int z, BlockState state) {
        if (state != null && !state.isAir()) {
            out.add(new Schematic.Cell(x, y, z, state));
        }
    }

    private static BlockState[] palette(NbtList names, int version) {
        return names.stream().map(e -> state((NbtCompound) e, version)).toArray(BlockState[]::new);
    }

    /** "minecraft:oak_stairs[facing=east,half=top]" the way the other formats write it. */
    private static NbtCompound parse(String text) {
        NbtCompound state = new NbtCompound();
        int open = text.indexOf('[');
        state.putString("Name", open < 0 ? text : text.substring(0, open));
        if (open >= 0) {
            NbtCompound properties = new NbtCompound();
            for (String pair : text.substring(open + 1, text.lastIndexOf(']')).split(",")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) {
                    properties.putString(parts[0].trim(), parts[1].trim());
                }
            }
            state.put("Properties", properties);
        }
        return state;
    }

    /** The block of today. Schematics from older versions go through the game's own updater. */
    private static BlockState state(NbtCompound nbt, int version) {
        int now = SharedConstants.getGameVersion().dataVersion().id();
        NbtElement fixed = nbt;
        if (version > 0 && version < now) {
            fixed = Schemas.getFixer().update(TypeReferences.BLOCK_STATE, new Dynamic<>(NbtOps.INSTANCE, nbt), version, now).getValue();
        }
        return NbtHelper.toBlockState(Registries.BLOCK, (NbtCompound) fixed);
    }
}
