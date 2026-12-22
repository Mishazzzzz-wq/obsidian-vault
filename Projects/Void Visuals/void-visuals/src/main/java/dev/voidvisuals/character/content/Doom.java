package dev.voidvisuals.character.content;

import dev.voidvisuals.character.BuiltinCharacter;
import dev.voidvisuals.character.CharacterPrefs;
import dev.voidvisuals.character.Part;
import dev.voidvisuals.character.Rig;
import dev.voidvisuals.character.mesh.Mesh;
import dev.voidvisuals.character.mesh.Surface;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.util.ColorUtil;

/**
 * Doom: steel armor under a hooded green cloak. The armor follows the six player parts; the skirt
 * gives way to the legs and the cape swings with the player's speed. Shapes are in {@link DoomSculpt}
 * and are only built when Doom is first drawn.
 */
public final class Doom extends BuiltinCharacter {
    private static final int LEATHER = 0xFF7D5243;
    private static final int SKIN = 0xFF211813;
    private static final int EYE = 0xFF44240F;
    private static final int DARK = 0xFF101113;
    /** Hip pivot below the neck. */
    private static final float HIP = Part.LEFT_LEG.restY - Part.BODY.restY;

    private Mesh head;
    private Mesh body;
    private Mesh skirt;
    private Mesh cape;
    private Mesh leftArm;
    private Mesh rightArm;
    private Mesh leftLeg;
    private Mesh rightLeg;
    private final int[] palette = new int[Surface.values().length];

    // Inputs of the two cloth warps for this draw.
    private float leftSwing;
    private float rightSwing;
    private float lean;
    private float hipShiftY;
    private float hipShiftZ;
    private float capeAngle;
    private float time;
    private final Mesh.Warp skirtWarp = this::bendSkirt;
    private final Mesh.Warp capeWarp = this::bendCape;

    public Doom() {
        super("doom", "Doom", "Steel armor under a hooded green cloak", style());
    }

    private static Style style() {
        Style s = new Style().colors(Material.SOLID, 0xFF9AA0A7, 0xFF237530, 0xFFE39A14);
        s.glow = 0f;
        return s;
    }

    private void sculpt() {
        if (head == null) {
            body = DoomSculpt.body();
            skirt = DoomSculpt.skirt();
            cape = DoomSculpt.cape();
            leftArm = DoomSculpt.arm(true);
            rightArm = DoomSculpt.arm(false);
            leftLeg = DoomSculpt.leg(true);
            rightLeg = DoomSculpt.leg(false);
            head = DoomSculpt.head();
        }
    }

    private void palette(Brush b) {
        Style s = b.style();
        palette[Surface.STEEL.ordinal()] = s.primary;
        palette[Surface.CLOTH.ordinal()] = s.secondary;
        palette[Surface.LINING.ordinal()] = ColorUtil.lerp(s.secondary, 0xFF000000, 0.12f);
        palette[Surface.GOLD.ordinal()] = s.accent;
        palette[Surface.LEATHER.ordinal()] = LEATHER;
        palette[Surface.SKIN.ordinal()] = SKIN;
        palette[Surface.EYE.ordinal()] = EYE;
        palette[Surface.DARK.ordinal()] = DARK;
    }

    @Override
    public void draw(Brush b, Rig rig, CharacterPrefs prefs) {
        sculpt();
        palette(b);
        time = b.time() * b.style().speed;
        leftSwing = rig.pitch(Part.LEFT_LEG);
        rightSwing = rig.pitch(Part.RIGHT_LEG);
        // Sneaking leans the body but not the legs: cloth keeps hanging down, over where the hips went.
        lean = rig.pitch(Part.BODY);
        float c = (float) Math.cos(lean);
        float s = (float) Math.sin(lean);
        float hipY = (rig.dy(Part.LEFT_LEG) + rig.dy(Part.RIGHT_LEG)) * 0.5f - rig.dy(Part.BODY) + HIP;
        float hipZ = (rig.dz(Part.LEFT_LEG) + rig.dz(Part.RIGHT_LEG)) * 0.5f - rig.dz(Part.BODY);
        hipShiftY = hipY * c + hipZ * s - HIP;
        hipShiftZ = hipZ * c - hipY * s;
        capeAngle = (float) Math.toRadians(rig.capeSwing - 6f) - lean * 0.5f;

        // Vanilla sinks a sneaking player's feet into the ground; shorter legs keep the boots in sight.
        float crouch = Math.max(0f, Math.min(1f, -rig.dy(Part.BODY) / 0.2f)) * Math.max(0f, Math.min(1f, lean / 0.5f));
        leg(b, rig, Part.RIGHT_LEG, rightLeg, crouch);
        leg(b, rig, Part.LEFT_LEG, leftLeg, crouch);
        part(b, rig, Part.RIGHT_ARM, rightArm);
        part(b, rig, Part.LEFT_ARM, leftArm);
        b.push();
        rig.apply(b, Part.BODY);
        if (rig.cape) {
            b.mesh(cape, palette, capeWarp);
        }
        b.mesh(skirt, palette, skirtWarp);
        b.mesh(body, palette, null);
        b.pop();
        part(b, rig, Part.HEAD, head);
    }

    private void leg(Brush b, Rig rig, Part part, Mesh mesh, float crouch) {
        b.push();
        rig.apply(b, part);
        b.scale(1f, 1f - 0.17f * crouch, 1f);
        b.mesh(mesh, palette, null);
        b.pop();
    }

    private void part(Brush b, Rig rig, Part part, Mesh mesh) {
        b.push();
        rig.apply(b, part);
        b.mesh(mesh, palette, null);
        b.pop();
    }

    @Override
    public boolean drawPart(Brush b, Part part, CharacterPrefs prefs) {
        sculpt();
        palette(b);
        Mesh mesh = switch (part) {
            case HEAD -> head;
            case BODY -> body;
            case LEFT_ARM -> leftArm;
            case RIGHT_ARM -> rightArm;
            case LEFT_LEG -> leftLeg;
            case RIGHT_LEG -> rightLeg;
            default -> null;
        };
        if (mesh == null) {
            return false;
        }
        b.mesh(mesh, palette, null);
        return true;
    }

    /** The front of the skirt is lifted by whichever leg steps forward, the back by the one behind. */
    private void bendSkirt(float[] p) {
        float free = DoomSculpt.ramp(DoomSculpt.SKIRT_TOP, DoomSculpt.SKIRT_HEM, p[1]);
        float over = DoomSculpt.ramp(-0.485f, -0.575f, p[1]);
        if (over <= 0f) {
            return;
        }
        float left = DoomSculpt.ramp(-0.13f, 0.13f, p[0]);
        float swing = rightSwing + (leftSwing - rightSwing) * left;
        float front = DoomSculpt.ramp(-0.13f, 0.13f, p[2]);
        // Negative pitch is a leg moving forward.
        float lift = Math.min(0f, swing) * front + Math.max(0f, swing) * (1f - front);
        lift *= 0.50f + 0.26f * Math.min(1f, Math.abs(lift) / 1.4f);
        lift += 0.02f * (float) Math.sin(time * 1.9f + p[0] * 9f);
        turn(p, DoomSculpt.SKIRT_TOP, 0f, (lift - lean) * (0.35f + 0.65f * free));
        p[1] += hipShiftY * over;
        p[2] += hipShiftZ * over;
    }

    private void bendCape(float[] p) {
        float down = Math.max(0f, (DoomSculpt.CAPE_TOP - p[1]) / (DoomSculpt.CAPE_TOP - DoomSculpt.CAPE_LOW));
        float wave = (float) Math.sin(time * 1.7f - down * 4.2f + p[0] * 4f) * (0.012f + 0.05f * Math.min(1f, Math.abs(capeAngle)));
        p[2] -= wave * down;
        turn(p, DoomSculpt.CAPE_TOP, DoomSculpt.CAPE_Z, capeAngle * Math.min(1f, 0.55f + down));
    }

    /** Turns a point and its normal about a left-right axis at (y, z); positive swings the low end back. */
    private static void turn(float[] p, float y, float z, float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float dy = p[1] - y;
        float dz = p[2] - z;
        p[1] = y + dy * c - dz * s;
        p[2] = z + dy * s + dz * c;
        float ny = p[4];
        p[4] = ny * c - p[5] * s;
        p[5] = ny * s + p[5] * c;
    }
}
