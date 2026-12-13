package dev.voidvisuals.cosmetic;

/** One wearable cosmetic: identity, slot, anchor, default look and a draw function. */
public class Cosmetic {
    @FunctionalInterface
    public interface Drawer {
        void draw(Brush b, Pose p);
    }

    private final String id;
    private final String name;
    private final Slot slot;
    private final Anchor anchor;
    private final Style defaults;
    private final Drawer drawer;

    public Cosmetic(String id, String name, Slot slot, Anchor anchor, Style defaults, Drawer drawer) {
        this.id = id;
        this.name = name;
        this.slot = slot;
        this.anchor = anchor;
        this.defaults = defaults;
        this.drawer = drawer;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Slot slot() {
        return slot;
    }

    public Anchor anchor() {
        return anchor;
    }

    public Style defaults() {
        return defaults;
    }

    public void draw(Brush b, Pose p) {
        drawer.draw(b, p);
    }
}
