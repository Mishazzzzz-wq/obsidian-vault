package dev.voidvisuals.character;

import java.util.Locale;

/** The six vanilla player parts a character can follow, plus NONE (inherit the parent bone). */
public enum Part {
    HEAD("Head", 0f, 1.501f, 0f),
    BODY("Body", 0f, 1.501f, 0f),
    RIGHT_ARM("Right Arm", -0.3125f, 1.376f, 0f),
    LEFT_ARM("Left Arm", 0.3125f, 1.376f, 0f),
    RIGHT_LEG("Right Leg", -0.11875f, 0.751f, 0f),
    LEFT_LEG("Left Leg", 0.11875f, 0.751f, 0f),
    NONE("Follow parent", 0f, 0f, 0f);

    public static final Part[] RIGGED = {HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG};

    private final String label;
    /** Rest pivot in pose space (blocks, +Y up, +Z forward, +X = the wearer's left). */
    public final float restX;
    public final float restY;
    public final float restZ;

    Part(String label, float x, float y, float z) {
        this.label = label;
        this.restX = x;
        this.restY = y;
        this.restZ = z;
    }

    public String label() {
        return label;
    }

    /** Guesses the part from a bone name such as "Head", "bipedRightArm", "left_leg" or "torso". */
    public static Part guess(String boneName) {
        String n = boneName.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "").replace("biped", "");
        switch (n) {
            case "head", "helmet", "skull" -> {
                return HEAD;
            }
            case "body", "torso", "chest", "upperbody" -> {
                return BODY;
            }
            case "rightarm", "armright", "rarm", "armr", "rightupperarm" -> {
                return RIGHT_ARM;
            }
            case "leftarm", "armleft", "larm", "arml", "leftupperarm" -> {
                return LEFT_ARM;
            }
            case "rightleg", "legright", "rleg", "legr", "rightupperleg", "rightthigh" -> {
                return RIGHT_LEG;
            }
            case "leftleg", "legleft", "lleg", "legl", "leftupperleg", "leftthigh" -> {
                return LEFT_LEG;
            }
            default -> {
                return NONE;
            }
        }
    }

    public static Part byName(String name) {
        for (Part p : values()) {
            if (p.name().equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }
}
