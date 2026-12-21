package dev.voidvisuals.mixin;

import dev.voidvisuals.nameswitch.Nameswitch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nameswitch: your own tab-list name shows the chosen name when enabled (only on your screen). */
@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void vv$nameswitchName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !entry.getProfile().id().equals(client.player.getUuid())) {
            return;
        }
        String name = Nameswitch.get().nameOverride();
        if (name != null) {
            cir.setReturnValue(Text.literal(name));
        }
    }
}
