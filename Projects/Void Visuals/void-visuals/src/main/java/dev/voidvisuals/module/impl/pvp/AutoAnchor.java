package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * One click on a respawn anchor, with anything in your hand, puts in glowstone from your hotbar and, after a
 * short delay, blows it up. It only extends clicks you make yourself (see ClientPlayerInteractionManagerMixin).
 *
 * <p>Off by default: this automates part of a fight, which many servers ban. It does nothing to hide that.
 */
public final class AutoAnchor extends Module {
    private static final int NONE = -1;

    private final NumberSetting delay = addSetting(new NumberSetting("Blow Up Delay",
            "Time between putting in the glowstone and blowing it up. One tick is 50 ms, 0 does both at once", 1, 0, 10, 1).suffix(" ticks"));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Auto Anchor on or off", KeybindSetting.UNBOUND));

    /** True while a held use key repeats, which isn't a new click: placing an anchor would set it off at once. */
    private boolean repeating;
    /** True while this module makes its own clicks. */
    private boolean busy;
    /** The charged anchor that is about to be blown up, or null. */
    private BlockPos waitingFor;
    private World waitingIn;
    private int ticksLeft;

    public AutoAnchor() {
        super("Auto Anchor", "Click an anchor once to charge it and blow it up (many servers ban this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        Notifications.push("Auto Anchor: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        waitingFor = null;
    }

    public void setRepeating(boolean repeating) {
        this.repeating = repeating;
    }

    /** Before a click on a block is sent. Returns the result if this module took the click over, else null. */
    public ActionResult onClick(ClientPlayerEntity self, Hand hand, BlockHitResult hit) {
        World world = self.getEntityWorld();
        // In the Nether anchors don't explode. Sneaking would place the item instead.
        if (!isEnabled() || busy || repeating || hand != Hand.MAIN_HAND || self.isSpectator() || self.shouldCancelInteraction()
                || world.getRegistryKey() == World.NETHER) {
            return null;
        }
        BlockState state = world.getBlockState(hit.getBlockPos());
        // Glowstone in the offhand would go into the anchor instead of setting it off.
        if (!state.isOf(Blocks.RESPAWN_ANCHOR) || self.getOffHandStack().isOf(Items.GLOWSTONE)) {
            return null;
        }
        waitingFor = null;
        if (state.get(RespawnAnchorBlock.CHARGES) > 0) {
            return blowUp(self, hit);
        }
        int glowstone = Shieldbreaker.hotbarSlot(self, stack -> stack.isOf(Items.GLOWSTONE));
        if (glowstone == NONE || otherSlot(self) == NONE) {
            return null;
        }
        ActionResult result = click(self, glowstone, hit);
        if (delay.get() == 0) {
            return blowUp(self, hit);
        }
        waitingFor = hit.getBlockPos().toImmutable();
        waitingIn = world;
        ticksLeft = delay.get().intValue();
        return result;
    }

    @Override
    public void onTick() {
        // The tick of the click itself comes through here too, and doesn't count.
        if (waitingFor == null || ticksLeft-- > 0) {
            return;
        }
        BlockPos anchor = waitingFor;
        waitingFor = null;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        // Only while you still look at it.
        if (client.world == waitingIn && self.isAlive() && client.currentScreen == null && !self.shouldCancelInteraction()
                && !self.getOffHandStack().isOf(Items.GLOWSTONE)
                && client.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(anchor)
                && client.world.getBlockState(anchor).isOf(Blocks.RESPAWN_ANCHOR)
                && client.world.getBlockState(anchor).get(RespawnAnchorBlock.CHARGES) > 0 && blowUp(self, hit) != null) {
            self.swingHand(Hand.MAIN_HAND);
        }
    }

    /** Clicks a charged anchor with anything but glowstone. Null if there is nothing else in the hotbar. */
    private ActionResult blowUp(ClientPlayerEntity self, BlockHitResult hit) {
        int slot = otherSlot(self);
        return slot == NONE ? null : click(self, slot, hit);
    }

    /** The held slot, or the first other one if it holds glowstone. */
    private static int otherSlot(ClientPlayerEntity self) {
        return self.getMainHandStack().isOf(Items.GLOWSTONE)
                ? Shieldbreaker.hotbarSlot(self, stack -> !stack.isOf(Items.GLOWSTONE)) : self.getInventory().getSelectedSlot();
    }

    /** Clicks with the item in a slot, then goes back. The game sends the new slot itself, right before the click. */
    private ActionResult click(ClientPlayerEntity self, int slot, BlockHitResult hit) {
        int before = self.getInventory().getSelectedSlot();
        busy = true;
        try {
            self.getInventory().setSelectedSlot(slot);
            return MinecraftClient.getInstance().interactionManager.interactBlock(self, Hand.MAIN_HAND, hit);
        } finally {
            busy = false;
            self.getInventory().setSelectedSlot(before);
        }
    }
}
