package dev.voidvisuals.character;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voidvisuals.VoidVisuals;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.texture.NativeImage;

/**
 * Reads Blockbench {@code .bbmodel} files and Bedrock {@code .geo.json} files (with a PNG beside
 * them) into {@link ImportedCharacter}s. Only cubes are supported; mesh elements are skipped.
 *
 * <p>Coordinates: Blockbench works in pixels with +Y up and the model's front facing north (-Z).
 * Pose space is blocks with the front facing +Z, so a point maps to (-x, y, -z) / 16 and a
 * rotation (rx, ry, rz) to rotZ(-rz) rotY(ry) rotX(-rx). Bedrock files store X negated (and the
 * X and Y rotations negated) relative to Blockbench, which is undone first.
 */
public final class ModelImporter {
    /** Most quads one model may bake to; bigger models are sampled more coarsely. */
    private static final int QUAD_BUDGET = 24000;
    private static final String[] FACES = {"north", "south", "east", "west", "up", "down"};
    private static final float[] FACE_SHADE = {0.86f, 0.86f, 0.74f, 0.74f, 1f, 0.56f};

    private ModelImporter() {
    }

    /** Loads a model file; returns null (and logs why) when it cannot be read. */
    public static ImportedCharacter load(Path file) {
        String fileName = file.getFileName().toString();
        String lower = fileName.toLowerCase(Locale.ROOT);
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            Model model = lower.endsWith(".bbmodel") ? readBlockbench(root, file) : readBedrock(root, file);
            if (model == null || model.cubes.isEmpty()) {
                VoidVisuals.LOGGER.warn("Character {} has no cubes; skipped", fileName);
                return null;
            }
            String name = prettyName(fileName);
            return bake(model, "import:" + lower, name, file);
        } catch (Exception e) {
            VoidVisuals.LOGGER.warn("Could not import character {}: {}", fileName, e.toString());
            return null;
        }
    }

    public static boolean isModelFile(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".bbmodel") || n.endsWith(".geo.json");
    }

    private static String prettyName(String fileName) {
        String n = fileName.replaceAll("(?i)\\.geo\\.json$|\\.bbmodel$|\\.json$", "").replace('_', ' ').replace('-', ' ').trim();
        if (n.isEmpty()) {
            return "Imported";
        }
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    // ------------------------------------------------------------------ intermediate model

    /** Everything in Blockbench coordinates (pixels, +Y up, front at -Z). */
    private static final class Model {
        final List<Group> groups = new ArrayList<>();
        final List<Cube> cubes = new ArrayList<>();
        Texture texture;
        float uvWidth = 64f;
        float uvHeight = 64f;
    }

    private static final class Group {
        String name;
        Group parent;
        float[] pivot = new float[3];
        float[] rotation = new float[3];
    }

    private static final class Cube {
        Group group;
        float[] from;
        float[] to;
        float[] origin = new float[3];
        float[] rotation = new float[3];
        /** Per face (north, south, east, west, up, down): u1 v1 u2 v2 in UV units, or null. */
        final float[][] uv = new float[6][];
        final int[] faceRotation = new int[6];
    }

    private static final class Texture {
        final int width;
        final int height;
        final int[] argb;

        Texture(NativeImage img) {
            width = img.getWidth();
            height = img.getHeight();
            argb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    argb[y * width + x] = img.getColorArgb(x, y);
                }
            }
        }

        int at(float u, float v) {
            int x = Math.min(width - 1, Math.max(0, (int) Math.floor(u)));
            int y = Math.min(height - 1, Math.max(0, (int) Math.floor(v)));
            return argb[y * width + x];
        }
    }

    private static Texture readTexture(InputStream in) throws IOException {
        try (NativeImage img = NativeImage.read(in)) {
            return new Texture(img);
        }
    }

    private static Texture siblingTexture(Path file, String... names) {
        for (String n : names) {
            if (n == null || n.isEmpty()) {
                continue;
            }
            Path p = file.resolveSibling(n.toLowerCase(Locale.ROOT).endsWith(".png") ? n : n + ".png");
            if (Files.isRegularFile(p)) {
                try (InputStream in = Files.newInputStream(p)) {
                    return readTexture(in);
                } catch (IOException e) {
                    VoidVisuals.LOGGER.warn("Could not read texture {}: {}", p.getFileName(), e.toString());
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ Blockbench

    private static Model readBlockbench(JsonObject root, Path file) throws IOException {
        Model m = new Model();
        if (root.has("resolution")) {
            JsonObject res = root.getAsJsonObject("resolution");
            m.uvWidth = num(res, "width", 64f);
            m.uvHeight = num(res, "height", 64f);
        }
        if (root.has("textures") && root.get("textures").isJsonArray() && !root.getAsJsonArray("textures").isEmpty()) {
            JsonObject tex = root.getAsJsonArray("textures").get(0).getAsJsonObject();
            if (tex.has("uv_width")) {
                m.uvWidth = num(tex, "uv_width", m.uvWidth);
                m.uvHeight = num(tex, "uv_height", m.uvHeight);
            }
            String src = str(tex, "source");
            int comma = src.indexOf("base64,");
            if (comma >= 0) {
                byte[] bytes = Base64.getDecoder().decode(src.substring(comma + 7).trim());
                m.texture = readTexture(new ByteArrayInputStream(bytes));
            } else {
                m.texture = siblingTexture(file, str(tex, "name"));
            }
        }
        if (m.texture == null) {
            String base = file.getFileName().toString().replaceAll("(?i)\\.bbmodel$", "");
            m.texture = siblingTexture(file, base);
        }

        Map<String, Cube> byUuid = new HashMap<>();
        if (root.has("elements")) {
            for (JsonElement e : root.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                String type = str(el, "type");
                if (!type.isEmpty() && !type.equals("cube")) {
                    continue;
                }
                if (el.has("visibility") && !el.get("visibility").getAsBoolean()) {
                    continue;
                }
                Cube c = new Cube();
                c.from = vec(el, "from");
                c.to = vec(el, "to");
                float inflate = num(el, "inflate", 0f);
                for (int i = 0; i < 3; i++) {
                    c.from[i] -= inflate;
                    c.to[i] += inflate;
                }
                c.origin = vec(el, "origin");
                c.rotation = vec(el, "rotation");
                JsonObject faces = el.has("faces") ? el.getAsJsonObject("faces") : new JsonObject();
                for (int f = 0; f < 6; f++) {
                    if (!faces.has(FACES[f])) {
                        continue;
                    }
                    JsonObject face = faces.getAsJsonObject(FACES[f]);
                    if (face.has("texture") && face.get("texture").isJsonNull()) {
                        continue;
                    }
                    if (face.has("uv")) {
                        c.uv[f] = vec4(face.getAsJsonArray("uv"));
                    }
                    c.faceRotation[f] = (int) num(face, "rotation", 0f);
                }
                byUuid.put(str(el, "uuid"), c);
                m.cubes.add(c);
            }
        }
        // Groups: inline in the outliner (older files) or in a "groups" list the outliner refers to.
        Map<String, JsonObject> groupDefs = new HashMap<>();
        if (root.has("groups") && root.get("groups").isJsonArray()) {
            for (JsonElement g : root.getAsJsonArray("groups")) {
                groupDefs.put(str(g.getAsJsonObject(), "uuid"), g.getAsJsonObject());
            }
        }
        if (root.has("outliner")) {
            walkOutliner(m, root.getAsJsonArray("outliner"), null, byUuid, groupDefs);
        }
        return m;
    }

    private static void walkOutliner(Model m, JsonArray nodes, Group parent, Map<String, Cube> cubes,
                                     Map<String, JsonObject> groupDefs) {
        for (JsonElement n : nodes) {
            if (n.isJsonPrimitive()) {
                Cube c = cubes.get(n.getAsString());
                if (c != null) {
                    c.group = parent;
                }
                continue;
            }
            JsonObject node = n.getAsJsonObject();
            JsonObject def = groupDefs.getOrDefault(str(node, "uuid"), node);
            if (def.has("visibility") && !def.get("visibility").getAsBoolean()) {
                continue;
            }
            Group g = new Group();
            g.name = str(def, "name");
            g.parent = parent;
            g.pivot = vec(def, "origin");
            g.rotation = vec(def, "rotation");
            m.groups.add(g);
            if (node.has("children")) {
                walkOutliner(m, node.getAsJsonArray("children"), g, cubes, groupDefs);
            }
        }
    }

    // ------------------------------------------------------------------ Bedrock

    private static Model readBedrock(JsonObject root, Path file) {
        Model m = new Model();
        JsonObject geo = null;
        if (root.has("minecraft:geometry")) {
            geo = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            JsonObject desc = geo.has("description") ? geo.getAsJsonObject("description") : new JsonObject();
            m.uvWidth = num(desc, "texture_width", 64f);
            m.uvHeight = num(desc, "texture_height", 64f);
        } else {
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (e.getKey().startsWith("geometry.") && e.getValue().isJsonObject()) {
                    geo = e.getValue().getAsJsonObject();
                    m.uvWidth = num(geo, "texturewidth", 64f);
                    m.uvHeight = num(geo, "textureheight", 64f);
                    break;
                }
            }
        }
        if (geo == null || !geo.has("bones")) {
            return null;
        }
        String base = file.getFileName().toString().replaceAll("(?i)\\.geo\\.json$|\\.json$", "");
        m.texture = siblingTexture(file, base, base.replaceAll("(?i)\\.geo$", ""));

        Map<String, Group> byName = new HashMap<>();
        Map<Group, String> parents = new HashMap<>();
        for (JsonElement e : geo.getAsJsonArray("bones")) {
            JsonObject bone = e.getAsJsonObject();
            Group g = new Group();
            g.name = str(bone, "name");
            float[] p = vec(bone, "pivot");
            g.pivot = new float[]{-p[0], p[1], p[2]};
            float[] r = vec(bone, "rotation");
            g.rotation = new float[]{-r[0], -r[1], r[2]};
            byName.put(g.name, g);
            parents.put(g, str(bone, "parent"));
            m.groups.add(g);
            boolean mirror = bone.has("mirror") && bone.get("mirror").getAsBoolean();
            if (!bone.has("cubes")) {
                continue;
            }
            for (JsonElement ce : bone.getAsJsonArray("cubes")) {
                JsonObject cj = ce.getAsJsonObject();
                float[] o = vec(cj, "origin");
                float[] s = vec(cj, "size");
                float inflate = num(cj, "inflate", 0f);
                Cube c = new Cube();
                c.group = g;
                c.from = new float[]{-(o[0] + s[0]) - inflate, o[1] - inflate, o[2] - inflate};
                c.to = new float[]{-o[0] + inflate, o[1] + s[1] + inflate, o[2] + s[2] + inflate};
                if (cj.has("pivot")) {
                    float[] cp = vec(cj, "pivot");
                    c.origin = new float[]{-cp[0], cp[1], cp[2]};
                }
                if (cj.has("rotation")) {
                    float[] cr = vec(cj, "rotation");
                    c.rotation = new float[]{-cr[0], -cr[1], cr[2]};
                }
                boolean cubeMirror = cj.has("mirror") ? cj.get("mirror").getAsBoolean() : mirror;
                JsonElement uv = cj.get("uv");
                if (uv != null && uv.isJsonArray()) {
                    float[] uv0 = vec2(uv.getAsJsonArray());
                    boxUv(c, uv0[0], uv0[1], s[0], s[1], s[2], cubeMirror);
                } else if (uv != null && uv.isJsonObject()) {
                    JsonObject faces = uv.getAsJsonObject();
                    for (int f = 0; f < 6; f++) {
                        if (!faces.has(FACES[f])) {
                            continue;
                        }
                        JsonObject face = faces.getAsJsonObject(FACES[f]);
                        float[] at = vec2(face.getAsJsonArray("uv"));
                        float[] size = face.has("uv_size") ? vec2(face.getAsJsonArray("uv_size")) : new float[]{0, 0};
                        c.uv[f] = new float[]{at[0], at[1], at[0] + size[0], at[1] + size[1]};
                    }
                    // East and west swap sides when X is negated.
                    float[] east = c.uv[2];
                    c.uv[2] = c.uv[3];
                    c.uv[3] = east;
                }
                m.cubes.add(c);
            }
        }
        parents.forEach((g, parentName) -> g.parent = byName.get(parentName));
        return m;
    }

    /** Classic box UV layout, as Blockbench lays it out. */
    private static void boxUv(Cube c, float u, float v, float dx, float dy, float dz, boolean mirror) {
        dx = Math.abs(dx);
        dy = Math.abs(dy);
        dz = Math.abs(dz);
        float[] north = {u + dz, v + dz, u + dz + dx, v + dz + dy};
        float[] east = {u, v + dz, u + dz, v + dz + dy};
        float[] south = {u + 2 * dz + dx, v + dz, u + 2 * dz + 2 * dx, v + dz + dy};
        float[] west = {u + dz + dx, v + dz, u + 2 * dz + dx, v + dz + dy};
        float[] up = {u + dz + dx, v + dz, u + dz, v};
        float[] down = {u + dz + 2 * dx, v, u + dz + dx, v + dz};
        if (mirror) {
            for (float[] f : new float[][]{north, east, south, west, up, down}) {
                float t = f[0];
                f[0] = f[2];
                f[2] = t;
            }
            float[] t = east;
            east = west;
            west = t;
        }
        c.uv[0] = north;
        c.uv[1] = south;
        c.uv[2] = east;
        c.uv[3] = west;
        c.uv[4] = up;
        c.uv[5] = down;
    }

    // ------------------------------------------------------------------ baking

    private static ImportedCharacter bake(Model m, String id, String name, Path file) {
        // Bones in pose space.
        Map<Group, ImportedCharacter.Bone> bones = new HashMap<>();
        List<ImportedCharacter.Bone> all = new ArrayList<>();
        for (Group g : m.groups) {
            ImportedCharacter.Bone b = new ImportedCharacter.Bone(g.name.isEmpty() ? "bone" : g.name,
                    -g.pivot[0] / 16f, g.pivot[1] / 16f, -g.pivot[2] / 16f,
                    (float) Math.toRadians(-g.rotation[0]), (float) Math.toRadians(g.rotation[1]),
                    (float) Math.toRadians(-g.rotation[2]));
            bones.put(g, b);
            all.add(b);
        }
        List<ImportedCharacter.Bone> roots = new ArrayList<>();
        for (Group g : m.groups) {
            ImportedCharacter.Bone b = bones.get(g);
            if (g.parent != null && bones.containsKey(g.parent)) {
                b.parent = bones.get(g.parent);
                b.parent.children.add(b);
            } else {
                roots.add(b);
            }
        }
        ImportedCharacter.Bone loose = null;
        // Pick a sampling density that keeps the model inside the quad budget.
        int maxCells = 16;
        while (maxCells > 2 && estimate(m, maxCells) > QUAD_BUDGET) {
            maxCells /= 2;
        }
        for (Cube c : m.cubes) {
            ImportedCharacter.Bone target = c.group != null ? bones.get(c.group) : null;
            if (target == null) {
                if (loose == null) {
                    loose = new ImportedCharacter.Bone("root", 0f, 0f, 0f, 0f, 0f, 0f);
                    roots.add(loose);
                    all.add(loose);
                }
                target = loose;
            }
            bakeCube(m, c, target, maxCells);
        }
        return new ImportedCharacter(id, name, file, roots, all);
    }

    private static int estimate(Model m, int maxCells) {
        int n = 0;
        float sx = m.texture != null ? m.texture.width / m.uvWidth : 1f;
        float sy = m.texture != null ? m.texture.height / m.uvHeight : 1f;
        for (Cube c : m.cubes) {
            for (float[] uv : c.uv) {
                if (uv == null) {
                    continue;
                }
                int nu = clampCells(Math.abs(uv[2] - uv[0]) * sx, maxCells);
                int nv = clampCells(Math.abs(uv[3] - uv[1]) * sy, maxCells);
                n += m.texture != null ? nu * nv : 1;
            }
        }
        return n;
    }

    private static int clampCells(float texels, int max) {
        return Math.max(1, Math.min(max, Math.round(texels)));
    }

    private static final float[] CORNERS = new float[12];
    private static final float[] QUAD = new float[12];
    private static final float[] NORMAL = new float[3];

    private static void bakeCube(Model m, Cube c, ImportedCharacter.Bone bone, int maxCells) {
        float x0 = c.from[0], y0 = c.from[1], z0 = c.from[2];
        float x1 = c.to[0], y1 = c.to[1], z1 = c.to[2];
        float sx = m.texture != null ? m.texture.width / m.uvWidth : 1f;
        float sy = m.texture != null ? m.texture.height / m.uvHeight : 1f;
        for (int f = 0; f < 6; f++) {
            float[] uv = c.uv[f];
            if (uv == null && m.texture != null) {
                continue;
            }
            // Corners TL, TR, BR, BL as seen from outside the face.
            switch (f) {
                case 0 -> set(x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0);
                case 1 -> set(x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1);
                case 2 -> set(x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1);
                case 3 -> set(x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0);
                case 4 -> set(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
                default -> set(x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
            }
            // Outward direction of this face in pose space, to wind every quad outward.
            NORMAL[0] = f == 2 ? 1f : f == 3 ? -1f : 0f;
            NORMAL[1] = f == 4 ? 1f : f == 5 ? -1f : 0f;
            NORMAL[2] = f == 1 ? 1f : f == 0 ? -1f : 0f;
            rotateVector(c, NORMAL);
            NORMAL[0] = -NORMAL[0];
            NORMAL[2] = -NORMAL[2];
            float shade = FACE_SHADE[f];
            if (m.texture == null || uv == null) {
                int col = shadeColor(0xFFD0D0D0, shade);
                emit(c, bone, 0f, 0f, 1f, 1f, col);
                continue;
            }
            // UV of each corner, rotated by the face rotation.
            float[] cu = {uv[0], uv[2], uv[2], uv[0]};
            float[] cv = {uv[1], uv[1], uv[3], uv[3]};
            int k = ((c.faceRotation[f] / 90) % 4 + 4) % 4;
            float[] ru = new float[4];
            float[] rv = new float[4];
            for (int i = 0; i < 4; i++) {
                ru[i] = cu[(i + 4 - k) % 4];
                rv[i] = cv[(i + 4 - k) % 4];
            }
            int nu = clampCells(Math.abs(uv[2] - uv[0]) * sx, maxCells);
            int nv = clampCells(Math.abs(uv[3] - uv[1]) * sy, maxCells);
            if (k % 2 == 1) {
                int t = nu;
                nu = nv;
                nv = t;
            }
            for (int j = 0; j < nv; j++) {
                float t0 = j / (float) nv;
                float t1 = (j + 1) / (float) nv;
                float tc = (j + 0.5f) / nv;
                int runStart = 0;
                int runColor = 0;
                for (int i = 0; i <= nu; i++) {
                    int col = 0;
                    if (i < nu) {
                        float sc = (i + 0.5f) / nu;
                        float u = bilerp(ru, sc, tc) * sx;
                        float v = bilerp(rv, sc, tc) * sy;
                        int texel = m.texture.at(u, v);
                        col = (texel >>> 24) < 26 ? 0 : shadeColor(texel | 0xFF000000, shade);
                    }
                    if (i == 0) {
                        runColor = col;
                        continue;
                    }
                    if (i == nu || col != runColor) {
                        if (runColor != 0) {
                            emit(c, bone, runStart / (float) nu, t0, i / (float) nu, t1, runColor);
                        }
                        runStart = i;
                        runColor = col;
                    }
                }
            }
        }
    }

    private static void set(float... v) {
        System.arraycopy(v, 0, CORNERS, 0, 12);
    }

    private static float bilerp(float[] c, float s, float t) {
        float top = c[0] + (c[1] - c[0]) * s;
        float bottom = c[3] + (c[2] - c[3]) * s;
        return top + (bottom - top) * t;
    }

    /** Emits the sub-rectangle [s0, s1] x [t0, t1] of the current face, transformed into pose space. */
    private static void emit(Cube c, ImportedCharacter.Bone bone, float s0, float t0, float s1, float t1, int color) {
        float[] st = {s0, t0, s1, t0, s1, t1, s0, t1};
        for (int i = 0; i < 4; i++) {
            float s = st[i * 2];
            float t = st[i * 2 + 1];
            for (int a = 0; a < 3; a++) {
                float top = CORNERS[a] + (CORNERS[3 + a] - CORNERS[a]) * s;
                float bottom = CORNERS[9 + a] + (CORNERS[6 + a] - CORNERS[9 + a]) * s;
                QUAD[i * 3 + a] = top + (bottom - top) * t;
            }
            rotateCube(c, i * 3);
            // Blockbench pixels to pose blocks.
            QUAD[i * 3] = -QUAD[i * 3] / 16f;
            QUAD[i * 3 + 1] = QUAD[i * 3 + 1] / 16f;
            QUAD[i * 3 + 2] = -QUAD[i * 3 + 2] / 16f;
        }
        // Wind outward (corner order 0-1-2-3 gives the normal (1-0) x (2-0)).
        float ux = QUAD[3] - QUAD[0], uy = QUAD[4] - QUAD[1], uz = QUAD[5] - QUAD[2];
        float vx = QUAD[6] - QUAD[0], vy = QUAD[7] - QUAD[1], vz = QUAD[8] - QUAD[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        if (nx * NORMAL[0] + ny * NORMAL[1] + nz * NORMAL[2] < 0f) {
            for (int a = 0; a < 3; a++) {
                float t = QUAD[3 + a];
                QUAD[3 + a] = QUAD[9 + a];
                QUAD[9 + a] = t;
            }
        }
        bone.addQuad(QUAD, color);
    }

    /** Applies the cube's own rotation (Z * Y * X, degrees) about its origin, in Blockbench space. */
    private static void rotateCube(Cube c, int o) {
        float[] r = c.rotation;
        if (r[0] == 0f && r[1] == 0f && r[2] == 0f) {
            return;
        }
        double x = QUAD[o] - c.origin[0];
        double y = QUAD[o + 1] - c.origin[1];
        double z = QUAD[o + 2] - c.origin[2];
        double ax = Math.toRadians(r[0]);
        double ay = Math.toRadians(r[1]);
        double az = Math.toRadians(r[2]);
        // X first.
        double y1 = y * Math.cos(ax) - z * Math.sin(ax);
        double z1 = y * Math.sin(ax) + z * Math.cos(ax);
        // Then Y.
        double x2 = x * Math.cos(ay) + z1 * Math.sin(ay);
        double z2 = -x * Math.sin(ay) + z1 * Math.cos(ay);
        // Then Z.
        double x3 = x2 * Math.cos(az) - y1 * Math.sin(az);
        double y3 = x2 * Math.sin(az) + y1 * Math.cos(az);
        QUAD[o] = (float) (x3 + c.origin[0]);
        QUAD[o + 1] = (float) (y3 + c.origin[1]);
        QUAD[o + 2] = (float) (z2 + c.origin[2]);
    }

    /** Rotates a direction by the cube's rotation (no origin), in Blockbench space. */
    private static void rotateVector(Cube c, float[] v) {
        float[] r = c.rotation;
        if (r[0] == 0f && r[1] == 0f && r[2] == 0f) {
            return;
        }
        double ax = Math.toRadians(r[0]);
        double ay = Math.toRadians(r[1]);
        double az = Math.toRadians(r[2]);
        double y1 = v[1] * Math.cos(ax) - v[2] * Math.sin(ax);
        double z1 = v[1] * Math.sin(ax) + v[2] * Math.cos(ax);
        double x2 = v[0] * Math.cos(ay) + z1 * Math.sin(ay);
        double z2 = -v[0] * Math.sin(ay) + z1 * Math.cos(ay);
        double x3 = x2 * Math.cos(az) - y1 * Math.sin(az);
        double y3 = x2 * Math.sin(az) + y1 * Math.cos(az);
        v[0] = (float) x3;
        v[1] = (float) y3;
        v[2] = (float) z2;
    }

    private static int shadeColor(int c, float f) {
        int r = Math.round(((c >> 16) & 0xFF) * f);
        int g = Math.round(((c >> 8) & 0xFF) * f);
        int b = Math.round((c & 0xFF) * f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    // ------------------------------------------------------------------ json helpers

    private static String str(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
    }

    private static float num(JsonObject o, String key, float fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsFloat() : fallback;
    }

    private static float[] vec(JsonObject o, String key) {
        float[] out = new float[3];
        if (o.has(key) && o.get(key).isJsonArray()) {
            JsonArray a = o.getAsJsonArray(key);
            for (int i = 0; i < Math.min(3, a.size()); i++) {
                out[i] = a.get(i).getAsFloat();
            }
        }
        return out;
    }

    private static float[] vec2(JsonArray a) {
        return new float[]{a.size() > 0 ? a.get(0).getAsFloat() : 0f, a.size() > 1 ? a.get(1).getAsFloat() : 0f};
    }

    private static float[] vec4(JsonArray a) {
        float[] out = new float[4];
        for (int i = 0; i < Math.min(4, a.size()); i++) {
            out[i] = a.get(i).getAsFloat();
        }
        return out;
    }
}
