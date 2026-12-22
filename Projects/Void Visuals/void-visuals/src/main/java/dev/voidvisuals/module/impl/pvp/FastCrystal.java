package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Faster end crystals for clicks you make yourself. A crystal you hit disappears on your screen at once, so the next
 * one can be placed without waiting for the server's answer, and holding use places with a shorter delay. It never
 * aims, hits or places for you.
 *
 * <p>Off by default: some servers ban this. It does nothing to hide that.
 */
public final class FastCrystal extends Module {
    /** Extra ticks beyond the ping before a crystal the server didn't remove comes back. */
    private static final int GRACE = 10;

    private final BooleanSetting instantBreak = addSetting(new BooleanSetting("Instant Break",
            "Crystals you hit disappear at once, without waiting for your ping. One the server keeps comes back", true));
    private final BooleanSetting fastPlace = addSetting(new BooleanSetting("Fast Place",
            "Shorter delay between crystals while you hold use", true));
    private final NumberSetting placeDelay = addSetting(new NumberSetting("Place Delay",
            "Time between placed crystals. 1 is the fastest, 4 is the normal game", 1, 1, 4, 1).suffix(" ticks").visibleWhen(fastPlace::get));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Fast Crystal on or off", KeybindSetting.UNBOUND));

    /** A crystal that was hit and is gone on this screen, while the server hasn't confirmed it. */
    private static final class Hidden {
        private final EndCrystalEntity crystal;
        private int ticksLeft;

        private Hidden(EndCrystalEntity crystal, int ticksLeft) {
            this.crystal = crystal;
            this.ticksLeft = ticksLeft;
        }
    }

    private final List<Hidden> hidden = new ArrayList<>();

    public FastCrystal() {
        super("Fast Crystal", "Faster placing and breaking of end crystals (some servers ban this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        Notifications.push("Fast Crystal: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        for (Hidden one : hidden) {
            bringBack(one.crystal);
        }
        hidden.clear();
    }

    /** After your attack was sent. */
    public void afterAttack(PlayerEntity self, Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!isEnabled() || !instantBreak.get() || !(target instanceof EndCrystalEntity crystal) || crystal.isRemoved()
                || self != client.player || self.isSpectator() || !dealsDamage(self)) {
            return;
        }
        PlayerListEntry entry = client.player.networkHandler.getPlayerListEntry(self.getUuid());
        int ping = entry == null ? 0 : entry.getLatency();
        hidden.add(new Hidden(crystal, ping / 50 + GRACE));
        client.world.removeEntity(crystal.getId(), Entity.RemovalReason.DISCARDED);
    }

    /** Whether a hit does any damage at all. With Weakness it may not, and then the crystal stays. */
    private static boolean dealsDamage(PlayerEntity self) {
        double[] damage = {self.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE) + 3 * level(self, StatusEffects.STRENGTH)
                - 4 * level(self, StatusEffects.WEAKNESS)};
        self.getMainHandStack().applyAttributeModifiers(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(EntityAttributes.ATTACK_DAMAGE) && modifier.operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                damage[0] += modifier.value();
            }
        });
        return damage[0] > 0;
    }

    private static int level(PlayerEntity self, RegistryEntry<StatusEffect> effect) {
        return self.hasStatusEffect(effect) ? self.getStatusEffect(effect).getAmplifier() + 1 : 0;
    }

    @Override
    public void onTick() {
        for (Iterator<Hidden> all = hidden.iterator(); all.hasNext(); ) {
            Hidden one = all.next();
            if (--one.ticksLeft <= 0) {
                all.remove();
                bringBack(one.crystal);
            }
        }
    }

    /** The server removed an entity: a hidden crystal is really gone. */
    public void onRemoved(int id) {
        hidden.removeIf(one -> one.crystal.getId() == id);
    }

    /** Whether a crystal that is only gone on this screen was close to this point. */
    public boolean hidNear(Vec3d point) {
        return hidden.stream().anyMatch(one -> one.crystal.squaredDistanceTo(point) < 4);
    }

    private static void bringBack(EndCrystalEntity crystal) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null || crystal.getEntityWorld() != world || world.getEntityById(crystal.getId()) != null) {
            return;
        }
        // A removed entity can't be added again, so a copy takes its place.
        EndCrystalEntity copy = new EndCrystalEntity(world, crystal.getX(), crystal.getY(), crystal.getZ());
        copy.setId(crystal.getId());
        copy.setUuid(crystal.getUuid());
        copy.setShowBottom(crystal.shouldShowBottom());
        copy.setBeamTarget(crystal.getBeamTarget());
        copy.endCrystalAge = crystal.endCrystalAge;
        world.addEntity(copy);
    }

    /** The wait after a click with the use key, in ticks. */
    public int useDelay(int normal) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (!isEnabled() || !fastPlace.get() || self == null || client.world == null
                || !(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return normal;
        }
        // With a crystal in the offhand, a block in the main hand would be placed instead.
        boolean placing = self.getMainHandStack().isOf(Items.END_CRYSTAL)
                || self.getOffHandStack().isOf(Items.END_CRYSTAL) && !(self.getMainHandStack().getItem() instanceof BlockItem);
        BlockState on = client.world.getBlockState(hit.getBlockPos());
        return placing && (on.isOf(Blocks.OBSIDIAN) || on.isOf(Blocks.BEDROCK)) ? Math.min(normal, placeDelay.get().intValue()) : normal;
    }
}
