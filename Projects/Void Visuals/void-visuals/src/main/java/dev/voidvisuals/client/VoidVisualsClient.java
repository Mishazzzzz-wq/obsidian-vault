package dev.voidvisuals.client;

import dev.voidvisuals.VoidVisuals;
import net.fabricmc.api.ClientModInitializer;

/** Fabric client entrypoint. Delegates to the shared mod core. */
public final class VoidVisualsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        VoidVisuals.init();
    }
}
