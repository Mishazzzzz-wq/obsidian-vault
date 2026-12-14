package dev.voidvisuals.mixin;

import dev.voidvisuals.nameswitch.Nameswitch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nameswitch: your own tab-list head shows the chosen skin (only on your screen). */
@Mixin(PlayerListEntry.class)
public abstract class PlayerListEntryMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void vv$nameswitchHead(CallbackInfoReturnable<SkinTextures> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !((PlayerListEntry) (Object) this).getProfile().id().equals(client.player.getUuid())) {
            return;
        }
        SkinTextures override = Nameswitch.get().skinOverride();
        if (override != null) {
            cir.setReturnValue(override);
        }
    }
}
