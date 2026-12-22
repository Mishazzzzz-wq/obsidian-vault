package dev.voidvisuals.schematic;

import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

/**
 * The schematic placement that is selected in Litematica, if that mod is installed. Looked up by name, so this works
 * without it and doesn't need it to build.
 */
public record LitematicaLink(Path file, BlockPos origin, BlockRotation rotation, BlockMirror mirror) {
    private static boolean missing;

    /** The selected placement, or null if there is none. */
    public static LitematicaLink selected() throws IOException {
        if (missing) {
            return null;
        }
        Object placement;
        try {
            Object manager = Class.forName("fi.dy.masa.litematica.data.DataManager").getMethod("getSchematicPlacementManager").invoke(null);
            placement = call(manager, "getSelectedSchematicPlacement");
            if (placement == null || !(boolean) call(placement, "isEnabled")) {
                return null;
            }
            if ((boolean) call(placement, "isRegionPlacementModified")) {
                throw new IOException("its sub-regions were moved in Litematica, which this can't follow");
            }
            Object source = call(placement, "getSchematicFile"); // Older versions give a File.
            Path file = source instanceof File old ? old.toPath() : (Path) source;
            if (file == null) {
                throw new IOException("save the schematic to a file in Litematica first");
            }
            return new LitematicaLink(file, (BlockPos) call(placement, "getOrigin"),
                    (BlockRotation) call(placement, "getRotation"), (BlockMirror) call(placement, "getMirror"));
        } catch (ClassNotFoundException e) {
            missing = true;
            return null;
        } catch (ReflectiveOperationException | ClassCastException e) {
            missing = true;
            throw new IOException("this version of Litematica isn't supported");
        }
    }

    private static Object call(Object on, String method) throws ReflectiveOperationException {
        return on.getClass().getMethod(method).invoke(on);
    }

    public Blueprint load() throws IOException {
        Schematic schematic = SchematicFiles.load(file).changed(mirror, rotation);
        return new Blueprint(schematic, origin.add(schematic.corner()));
    }
}
