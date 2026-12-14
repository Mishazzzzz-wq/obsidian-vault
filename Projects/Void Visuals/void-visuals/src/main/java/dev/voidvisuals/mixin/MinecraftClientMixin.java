package dev.voidvisuals.mixin;

import dev.voidvisuals.packs.Packs;
import java.util.Arrays;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePackProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Adds the Void Visuals pack provider (built-in and imported packs) to the client's pack manager. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/resource/ResourcePackManager;<init>([Lnet/minecraft/resource/ResourcePackProvider;)V"))
    private ResourcePackProvider[] vv$addPackProvider(ResourcePackProvider[] providers) {
        ResourcePackProvider[] out = Arrays.copyOf(providers, providers.length + 1);
        out[providers.length] = Packs.provider();
        return out;
    }
}
