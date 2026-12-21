package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.util.ColorUtil;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A character loaded from a Blockbench {@code .bbmodel} or Bedrock {@code .geo.json} file. The
 * texture is baked into colored quads at load time (one quad per run of same-colored texels), so
 * drawing needs no texture and works in the world, the menu preview and the first-person arm.
 */
public final class ImportedCharacter extends CharacterModel {
    /** One bone: pivot and rest rotation in pose space, its baked quads, and its children. */
    public static final class Bone {
        public final String name;
        public final Part guessed;
        final float px;
        final float py;
        final float pz;
        /** Rest rotation in pose space, applied as rotZ(rz).rotY(ry).rotX(rx). */
        final float rx;
        final float ry;
        final float rz;
        /** 13 floats per quad: four corners (x, y, z) then the color as raw int bits. */
        float[] quads = new float[0];
        int quadCount;
        final List<Bone> children = new ArrayList<>();
        Bone parent;

        Bone(String name, float px, float py, float pz, float rx, float ry, float rz) {
            this.name = name;
            this.guessed = Part.guess(name);
            this.px = px;
            this.py = py;
            this.pz = pz;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
        }

        void addQuad(float[] corners, int color) {
            if ((quadCount + 1) * 13 > quads.length) {
                quads = java.util.Arrays.copyOf(quads, Math.max(13 * 16, quads.length * 2));
            }
            int o = quadCount * 13;
            System.arraycopy(corners, 0, quads, o, 12);
            quads[o + 12] = Float.intBitsToFloat(color);
            quadCount++;
        }

        public Bone parent() {
            return parent;
        }
    }

    private final Path source;
    private final List<Bone> roots;
    private final List<Bone> allBones;
    private final int totalQuads;

    ImportedCharacter(String id, String name, Path source, List<Bone> roots, List<Bone> allBones) {
        super(id, name, "Imported from " + source.getFileName(), defaultStyle());
        this.source = source;
        this.roots = roots;
        this.allBones = allBones;
        int n = 0;
        for (Bone b : allBones) {
            n += b.quadCount;
        }
        this.totalQuads = n;
    }

    private static Style defaultStyle() {
        Style s = new Style();
        s.primary = 0xFFFFFFFF;
        s.glow = 0f;
        return s;
    }

    @Override
    public boolean imported() {
        return true;
    }

    public Path source() {
        return source;
    }

    public List<Bone> bones() {
        return allBones;
    }

    public int quadCount() {
        return totalQuads;
    }

    /** The part a bone follows: the user's override, else the guess from its name. */
    public static Part mapping(Bone bone, CharacterPrefs prefs) {
        Part o = prefs.boneOverrides.get(bone.name);
        return o != null ? o : bone.guessed;
    }

    @Override
    public void draw(Brush b, Rig rig, CharacterPrefs prefs) {
        int tint = tint(prefs);
        for (Bone bone : roots) {
            drawBone(b, bone, rig, prefs, tint);
        }
    }

    private void drawBone(Brush b, Bone bone, Rig rig, CharacterPrefs prefs, int tint) {
        b.push();
        Part part = mapping(bone, prefs);
        if (part != Part.NONE && rig != null) {
            // Follow the vanilla part: move with its pivot and turn around this bone's own pivot.
            b.translate(rig.dx(part), rig.dy(part), rig.dz(part));
            b.translate(bone.px, bone.py, bone.pz);
            rig.rotate(b, part);
        } else {
            b.translate(bone.px, bone.py, bone.pz);
        }
        b.rotZ(bone.rz).rotY(bone.ry).rotX(bone.rx);
        b.translate(-bone.px, -bone.py, -bone.pz);
        emit(b, bone, tint);
        for (Bone child : bone.children) {
            drawBone(b, child, rig, prefs, tint);
        }
        b.pop();
    }

    @Override
    public boolean drawPart(Brush b, Part part, CharacterPrefs prefs) {
        int tint = tint(prefs);
        boolean any = false;
        for (Bone bone : allBones) {
            if (mapping(bone, prefs) != part) {
                continue;
            }
            // Skip bones whose ancestor is also mapped to this part; they are drawn with it.
            boolean nested = false;
            for (Bone p = bone.parent; p != null; p = p.parent) {
                if (mapping(p, prefs) == part) {
                    nested = true;
                    break;
                }
            }
            if (nested) {
                continue;
            }
            b.push();
            b.rotZ(bone.rz).rotY(bone.ry).rotX(bone.rx);
            b.translate(-bone.px, -bone.py, -bone.pz);
            emitTree(b, bone, prefs, part, tint);
            b.pop();
            any = true;
        }
        return any;
    }

    private void emitTree(Brush b, Bone bone, CharacterPrefs prefs, Part part, int tint) {
        emit(b, bone, tint);
        for (Bone child : bone.children) {
            Part cp = mapping(child, prefs);
            if (cp != Part.NONE && cp != part) {
                continue;
            }
            b.push();
            b.translate(child.px, child.py, child.pz);
            b.rotZ(child.rz).rotY(child.ry).rotX(child.rx);
            b.translate(-child.px, -child.py, -child.pz);
            emitTree(b, child, prefs, part, tint);
            b.pop();
        }
    }

    private static int tint(CharacterPrefs prefs) {
        return ColorUtil.lerp(0xFFFFFFFF, prefs.style.primary | 0xFF000000, prefs.tintStrength);
    }

    private static void emit(Brush b, Bone bone, int tint) {
        float[] q = bone.quads;
        boolean was = b.closed(true);
        boolean tinted = tint != 0xFFFFFFFF;
        for (int i = 0; i < bone.quadCount; i++) {
            int o = i * 13;
            int c = Float.floatToRawIntBits(q[o + 12]);
            if (tinted) {
                c = multiply(c, tint);
            }
            b.rawQuad(q[o], q[o + 1], q[o + 2], q[o + 3], q[o + 4], q[o + 5],
                    q[o + 6], q[o + 7], q[o + 8], q[o + 9], q[o + 10], q[o + 11], c, c, c, c, false);
        }
        b.closed(was);
    }

    private static int multiply(int a, int b) {
        return ColorUtil.argb(ColorUtil.alpha(a),
                ColorUtil.red(a) * ColorUtil.red(b) / 255,
                ColorUtil.green(a) * ColorUtil.green(b) / 255,
                ColorUtil.blue(a) * ColorUtil.blue(b) / 255);
    }
}
