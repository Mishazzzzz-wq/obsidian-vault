package dev.voidvisuals.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads an item render state's layers and display context (for weapon cosmetics). */
@Mixin(ItemRenderState.class)
public interface ItemRenderStateAccessor {
    @Accessor("layers")
    ItemRenderState.LayerRenderState[] vv$layers();

    @Accessor("layerCount")
    int vv$layerCount();

    @Accessor("displayContext")
    ItemDisplayContext vv$displayContext();
}
