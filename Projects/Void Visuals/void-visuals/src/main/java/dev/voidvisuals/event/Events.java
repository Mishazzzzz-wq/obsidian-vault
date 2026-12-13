package dev.voidvisuals.event;

import dev.voidvisuals.render.world.WorldDraw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * Event types posted on {@link EventBus}. Per-frame and per-tick events are single mutable
 * instances refilled by the poster, so steady-state dispatch never allocates.
 */
public final class Events {
    private Events() {
    }

    /** End of every client tick while a world is loaded. */
    public static final class Tick {
        public static final Tick INSTANCE = new Tick();

        private Tick() {
        }
    }

    /**
     * World-space render hook, fired at the end of the main world pass (after terrain and entities).
     * {@code matrices} is camera-relative: subtract {@code cameraPos} from world coordinates.
     */
    public static final class WorldRender {
        public static final WorldRender INSTANCE = new WorldRender();
        /** Helpers that take world coordinates and draw depth-tested geometry. */
        public WorldDraw draw;
        public MatrixStack matrices;
        public VertexConsumerProvider consumers;
        public Vec3d cameraPos = Vec3d.ZERO;
        public float tickDelta;

        private WorldRender() {
        }
    }

    /** HUD render hook, fired after vanilla HUD layers are drawn. */
    public static final class HudRender {
        public static final HudRender INSTANCE = new HudRender();
        public DrawContext context;
        public float tickDelta;

        private HudRender() {
        }
    }

    /** The local player attacked an entity. Posted client-side only; nothing is sent by us. */
    public static final class Attack {
        public static final Attack INSTANCE = new Attack();
        public Entity target;

        private Attack() {
        }
    }

    /** The local player killed (or saw die) an entity it hit within the last few seconds. */
    public static final class Kill {
        public static final Kill INSTANCE = new Kill();
        public Entity entity;

        private Kill() {
        }
    }

    /** The local player landed after falling at least a few blocks. */
    public static final class Land {
        public static final Land INSTANCE = new Land();
        public float fallDistance;

        private Land() {
        }
    }

    /** An explosion packet arrived. {@code source} is a best-effort classification. */
    public static final class Explosion {
        public enum Source { END_CRYSTAL, TNT_MINECART, OTHER }

        public static final Explosion INSTANCE = new Explosion();
        public double x;
        public double y;
        public double z;
        public float radius;
        public Source source = Source.OTHER;

        private Explosion() {
        }
    }

    /** A totem of undying popped on some entity (entity status 35). */
    public static final class TotemPop {
        public static final TotemPop INSTANCE = new TotemPop();
        public Entity entity;

        private TotemPop() {
        }
    }
}
