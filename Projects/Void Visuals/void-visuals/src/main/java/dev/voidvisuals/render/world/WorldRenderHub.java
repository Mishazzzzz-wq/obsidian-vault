package dev.voidvisuals.render.world;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.render.FrameState;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

/**
 * Hooks world-space drawing into Fabric's END_MAIN event (after terrain and entities, before
 * particles and weather). Modules subscribe to {@link Events.WorldRender}; shared effect pools
 * (shockwaves, glow particles) draw afterwards.
 */
public final class WorldRenderHub {
    private static final WorldDraw DRAW = new WorldDraw();

    private WorldRenderHub() {
    }

    public static void init() {
        WorldRenderEvents.END_MAIN.register(WorldRenderHub::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return;
        }
        DRAW.begin(context.consumers(), FrameState.tickDelta);
        Events.WorldRender event = Events.WorldRender.INSTANCE;
        event.draw = DRAW;
        event.matrices = context.matrices();
        event.consumers = context.consumers();
        event.cameraPos = FrameState.cameraPos;
        event.tickDelta = FrameState.tickDelta;
        VoidVisuals.events().post(event);
        Shockwaves.render(DRAW);
        GlowParticles.render(DRAW);
        event.draw = null;
        event.matrices = null;
        event.consumers = null;
        DRAW.end();
    }
}
