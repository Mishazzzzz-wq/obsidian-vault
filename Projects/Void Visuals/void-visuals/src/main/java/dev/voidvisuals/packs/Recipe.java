package dev.voidvisuals.packs;

/** What a generated or tinted pack does to textures. */
public interface Recipe {
    /** Whether this recipe changes the texture at {@code path} (e.g. "textures/item/mace.png"). */
    boolean handles(String namespace, String path);

    /** Changes the decoded texture in place (or returns a new one). */
    Img apply(String path, Img img);

    /** Changes whenever the output would change, so cached textures can be told apart. */
    String key();
}
