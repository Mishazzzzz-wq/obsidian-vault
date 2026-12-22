package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the block-scanning modules about block changes so their caches stay current: server updates arrive through
 * {@code handleBlockUpdate} (which calls the base {@code World.setBlockState} directly), your own
 * predicted changes through {@code setBlockState}.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z", at = @At("HEAD"))
    private void vv$blockChange(BlockPos pos, BlockState state, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> cir) {
        vv$tellScanners(pos, state);
    }

    @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
    private void vv$serverBlockChange(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        vv$tellScanners(pos, state);
    }

    @Unique
    private void vv$tellScanners(BlockPos pos, BlockState state) {
        ClientWorld world = (ClientWorld) (Object) this;
        if (Modules.GEODE_FINDER.isEnabled()) {
            Modules.GEODE_FINDER.scanner.onBlockChange(world, pos, state);
        }
        if (Modules.BLOCK_ESP.isEnabled()) {
            Modules.BLOCK_ESP.scanner.onBlockChange(world, pos, state);
        }
    }
}
