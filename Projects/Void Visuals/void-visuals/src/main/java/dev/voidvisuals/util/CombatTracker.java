package dev.voidvisuals.util;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/**
 * Derives "you killed it" and "you landed" moments from state the client already has, and posts
 * them as {@link Events.Kill} and {@link Events.Land}. Purely observational.
 */
public final class CombatTracker {
    private static final long KILL_WINDOW_MS = 3000L;

    private static Entity lastTarget;
    private static long lastHitAt;
    private static boolean wasOnGround = true;
    private static double airFall;

    private CombatTracker() {
    }

    public static void init() {
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            lastTarget = e.target;
            lastHitAt = System.currentTimeMillis();
        });
    }

    public static void tick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            lastTarget = null;
            return;
        }
        if (lastTarget != null) {
            if (System.currentTimeMillis() - lastHitAt > KILL_WINDOW_MS || lastTarget.getEntityWorld() != client.world) {
                lastTarget = null;
            } else if (lastTarget instanceof LivingEntity living && (living.isDead() || living.getHealth() <= 0f)) {
                Events.Kill.INSTANCE.entity = living;
                VoidVisuals.events().post(Events.Kill.INSTANCE);
                Events.Kill.INSTANCE.entity = null;
                lastTarget = null;
            }
        }
        boolean onGround = player.isOnGround();
        if (!onGround) {
            airFall = Math.max(airFall, player.fallDistance);
        } else if (!wasOnGround) {
            if (airFall >= 2.5 && !player.isTouchingWater() && !player.getAbilities().flying) {
                Events.Land.INSTANCE.fallDistance = (float) airFall;
                VoidVisuals.events().post(Events.Land.INSTANCE);
            }
            airFall = 0;
        }
        if (onGround) {
            airFall = 0;
        }
        wasOnGround = onGround;
    }
}
