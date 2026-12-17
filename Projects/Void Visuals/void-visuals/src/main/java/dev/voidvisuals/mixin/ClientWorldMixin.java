package dev.voidvisuals.mixin;

import dev.voidvisuals.geode.GeodeScanner;
import dev.voidvisuals.module.Modules;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the Geode Finder about block changes so its cache stays current: server updates arrive through
 * {@code handleBlockUpdate} (which calls the base {@code World.setBlockState} directly), your own
 * predicted changes through {@code setBlockState}.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z", at = @At("HEAD"))
    private void vv$blockChange(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        if (Modules.GEODE_FINDER.isEnabled()) {
            GeodeScanner.get().onBlockChange((ClientWorld) (Object) this, pos, state);
        }
    }

    @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
    private void vv$serverBlockChange(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        if (Modules.GEODE_FINDER.isEnabled()) {
            GeodeScanner.get().onBlockChange((ClientWorld) (Object) this, pos, state);
        }
    }
}
