package dev.voidvisuals.mixin;

import com.mojang.authlib.GameProfile;
import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.nameswitch.OtherPlayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nameswitch: tab-list heads show the chosen skins, yours and other players' (only on your screen). */
@Mixin(PlayerListEntry.class)
public abstract class PlayerListEntryMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void vv$nameswitchHead(CallbackInfoReturnable<SkinTextures> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        GameProfile profile = ((PlayerListEntry) (Object) this).getProfile();
        SkinTextures override = profile.id().equals(client.player.getUuid()) ? Nameswitch.get().skinOverride()
                : OtherPlayers.get().skinFor(profile);
        if (override != null) {
            cir.setReturnValue(override);
        }
    }
}
