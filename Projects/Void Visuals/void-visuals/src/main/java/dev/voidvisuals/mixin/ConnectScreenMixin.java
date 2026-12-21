package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.CookieStorage;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Auto Reconnect: every server connection starts in ConnectScreen.connect, so the address is remembered there. */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
    /**
     * Injected where vanilla opens the connect screen, which is after its "already connecting" check, so
     * ignored calls aren't recorded. Cookies are only passed when a server transfers the player.
     */
    @Inject(method = "connect(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/network/ServerAddress;Lnet/minecraft/client/network/ServerInfo;ZLnet/minecraft/client/network/CookieStorage;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;setScreen(Lnet/minecraft/client/gui/screen/Screen;)V"))
    private static void vv$rememberServer(Screen parent, MinecraftClient client, ServerAddress address, ServerInfo info,
                                          boolean quickPlay, CookieStorage cookies, CallbackInfo ci) {
        Modules.AUTO_RECONNECT.onConnect(address, info, cookies != null);
    }
}
