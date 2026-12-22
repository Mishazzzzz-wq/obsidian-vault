package dev.voidvisuals.mixin;

import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.nameswitch.OtherPlayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nameswitch: the tab list shows the chosen names, yours and other players' (only on your screen). */
@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void vv$nameswitchName(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        if (!entry.getProfile().id().equals(client.player.getUuid())) {
            Text other = OtherPlayers.get().nameFor(entry.getProfile(), entry.getScoreboardTeam());
            if (other != null) {
                cir.setReturnValue(other);
            }
            return;
        }
        String name = Nameswitch.get().nameOverride();
        if (name != null) {
            cir.setReturnValue(Text.literal(name));
        }
    }
}
