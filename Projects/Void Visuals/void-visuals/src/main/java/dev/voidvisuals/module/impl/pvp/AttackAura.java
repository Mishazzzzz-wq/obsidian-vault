package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.impl.utility.Freecam;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.TextSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.function.Predicate;

/**
 * Fights the nearest visible player with fixed rules per gamemode. It plays by the normal limits: it only
 * hits the player the crosshair is really on, so reach is vanilla and walls block it.
 *
 * <p>Off by default: almost every public server bans this. It does nothing to hide itself.
 */
public final class AttackAura extends Module {
    private static final String SWORD = "Sword";
    private static final String AXE = "Axe";
    private static final String MACE = "Mace";
    private static final String SMP = "SMP";
    private static final String DIAMOND_SMP = "Diamond SMP";
    private static final String UHC = "UHC";
    /** Degrees turned per tick at most. */
    private static final float TURN = 30f;
    /** Close enough to stop walking in, and to stop sprinting (a sprinting player can't crit). */
    private static final double STOP_DISTANCE = 2.2;
    static final double SPRINT_DISTANCE = 4;
    /** A jump starts falling after about this many ticks, which is when a hit crits. */
    private static final float JUMP_LEAD = 6f;
    /** Ticks a target is still followed after it goes out of sight. */
    private static final int MEMORY = 40;
    private static final int MAX_DROP = 4;

    private final ModeSetting gamemode = addSetting(new ModeSetting("Gamemode", "How to fight, and with which weapon",
            SWORD, List.of(SWORD, AXE, MACE, SMP, DIAMOND_SMP, UHC)));
    private final NumberSetting range = addSetting(new NumberSetting("Target Range",
            "How close a player must be to go after them (hits still need normal reach)", 16, 4, 32, 1).suffix(" blocks"));
    private final BooleanSetting crits = addSetting(new BooleanSetting("Crits", "Jump to land critical hits", true));
    private final NumberSetting eatBelow = addSetting(new NumberSetting("Eat Below",
            "Eats a golden apple from your hotbar at this health or lower", 5, 1, 9, 0.5).suffix(" hearts").visibleWhen(this::usesItems));
    private final BooleanSetting aggro = addSetting(new BooleanSetting("Aggro",
            "Keeps attacking an opponent who is nearly dead or eating, instead of healing first", true).visibleWhen(this::usesItems));
    private final BooleanSetting drain = addSetting(new BooleanSetting("Drain",
            "Places cobwebs in your opponent's water and stays on them when they try to mend", true).visibleWhen(this::usesItems));
    private final BooleanSetting potions = addSetting(new BooleanSetting("Potions",
            "Throws healing potions and renews Strength, Speed and Fire Resistance", true).visibleWhen(this::usesItems));
    private final BooleanSetting smartMend = addSetting(new BooleanSetting("Smart Mend",
            "Repairs Mending armor with bottles o' enchanting while nobody is near", true).visibleWhen(this::usesItems));
    private final NumberSetting mendBelow = addSetting(new NumberSetting("Mend Below",
            "Starts repairing when a piece has this much durability left", 50, 10, 80, 5).suffix("%")
            .visibleWhen(() -> usesItems() && smartMend.get()));
    private final TextSetting friends = addSetting(new TextSetting("Friends", "Players to never attack, separated by commas", "", 1000));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Attack Aura on or off", KeybindSetting.UNBOUND));

    private final AuraItems items = new AuraItems(this);
    private ClientWorld world;
    private PlayerEntity target;
    private int unseen;
    private boolean sawNoScreen;
    private boolean attacking;
    /** Set after a smash until the next launch or landing: the fall is used up, so more hits are wasted. */
    private boolean smashed;
    /** Movement for the next tick, or null to leave the keys alone. */
    private PlayerInput input;

    public AttackAura() {
        super("Attack Aura", "Fights nearby players for you (almost every server bans this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        world = MinecraftClient.getInstance().world;
        sawNoScreen = false;
        Notifications.push("Attack Aura: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        target = null;
        input = null;
        world = null;
        smashed = false;
        items.stop(MinecraftClient.getInstance());
    }

    private boolean usesItems() {
        return prefersTotem() || gamemode.get().equals(DIAMOND_SMP) || isUhc();
    }

    boolean prefersTotem() {
        return gamemode.get().equals(SMP);
    }

    boolean isUhc() {
        return gamemode.get().equals(UHC);
    }

    boolean aggro() {
        return aggro.get();
    }

    boolean drain() {
        return drain.get();
    }

    boolean potions() {
        return potions.get();
    }

    boolean smartMend() {
        return smartMend.get();
    }

    float mendBelow() {
        return mendBelow.get().floatValue() / 100f;
    }

    /** Distance to the nearest player it could fight, whatever the target range. */
    double nearestOpponent(ClientPlayerEntity self) {
        double nearest = Double.MAX_VALUE;
        for (PlayerEntity p : world.getPlayers()) {
            if (isOpponent(self, p)) {
                nearest = Math.min(nearest, self.distanceTo(p));
            }
        }
        return nearest;
    }

    /** In health points, two per heart. */
    double eatBelow() {
        return eatBelow.get() * 2;
    }

    /** True while this module's own hit is sent: the shield modules then act even when they're off. */
    public boolean isAttacking() {
        return attacking;
    }

    public PlayerInput input() {
        return isEnabled() ? input : null;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        input = null;
        // It may be switched on from a menu, so a menu only stops it once it has run without one.
        boolean menu = client.currentScreen != null;
        if (self == null || client.world != world || self.isDead() || (menu && sawNoScreen)) {
            Notifications.push("Attack Aura stopped");
            setEnabled(false);
            return;
        }
        if (menu || Freecam.active || self.isSpectator()) {
            return;
        }
        sawNoScreen = true;
        updateTarget(self);
        if (target != null) {
            fight(client, self);
        } else if (usesItems()) {
            input = items.idle(client, self);
        } else {
            items.release(client);
        }
    }

    private void updateTarget(ClientPlayerEntity self) {
        if (target != null && isValid(self, target)) {
            unseen = self.canSee(target) ? 0 : unseen + 1;
        } else {
            target = null;
        }
        if (target != null && unseen == 0 && self.distanceTo(target) < SPRINT_DISTANCE) {
            return;
        }
        PlayerEntity best = null;
        for (PlayerEntity p : world.getPlayers()) {
            if (isValid(self, p) && self.canSee(p) && (best == null || self.squaredDistanceTo(p) < self.squaredDistanceTo(best))) {
                best = p;
            }
        }
        if (best != null) {
            target = best;
            unseen = 0;
        } else if (unseen > MEMORY) {
            target = null;
        }
    }

    private boolean isValid(ClientPlayerEntity self, PlayerEntity p) {
        return isOpponent(self, p) && self.distanceTo(p) <= range.get();
    }

    private boolean isOpponent(ClientPlayerEntity self, PlayerEntity p) {
        return p != self && p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative() && !p.isInvisible()
                && !self.isTeammate(p) && !isFriend(p.getName().getString());
    }

    private boolean isFriend(String name) {
        for (String friend : friends.get().split(",")) {
            if (friend.trim().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private void fight(MinecraftClient client, ClientPlayerEntity self) {
        boolean smash = MaceItem.shouldDealAdditionalDamage(self);
        int mace = slot(self, s -> s.isOf(Items.MACE));
        boolean maceMode = gamemode.get().equals(MACE) && mace >= 0;
        double distance = Math.hypot(target.getX() - self.getX(), target.getZ() - self.getZ());
        if (usesItems()) {
            input = items.tick(client, self, target, distance, unseen == 0);
            if (input != null) {
                self.setSprinting(false);
                return;
            }
        }
        if (maceMode && self.isOnGround() && distance < SPRINT_DISTANCE && launch(client, self)) {
            return;
        }
        // High up in Mace mode means a smash is coming: keep the mace out and wait for the fall.
        boolean flying = maceMode && !self.isOnGround() && (smash || self.getY() - target.getY() > 1.5);
        select(self, flying ? mace : weapon(self));
        aimAt(self, target);
        move(self, distance, !flying);

        if (self.isOnGround() || self.getVelocity().y > 0) {
            smashed = false;
        }
        boolean falling = !self.isOnGround() && self.getVelocity().y < 0 && self.fallDistance > 0;
        boolean ready = flying ? smash && !smashed
                : self.getAttackCooldownProgress(0.5f) >= 1f && (!crits.get() || falling || self.isTouchingWater() || self.isClimbing());
        if (ready && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == target
                && self.getEyePos().squaredDistanceTo(hit.getPos()) <= self.getEntityInteractionRange() * self.getEntityInteractionRange()) {
            attacking = true;
            try {
                client.interactionManager.attackEntity(self, target);
            } finally {
                attacking = false;
            }
            self.swingHand(Hand.MAIN_HAND);
            smashed = flying;
        }
    }

    /** Mace mode: a wind charge at your own feet. Returns whether this tick is used for it. */
    private boolean launch(MinecraftClient client, ClientPlayerEntity self) {
        int charge = slot(self, s -> s.isOf(Items.WIND_CHARGE));
        if (charge < 0 || self.getItemCooldownManager().isCoolingDown(self.getInventory().getStack(charge))) {
            return false;
        }
        select(self, charge);
        self.setPitch(Math.min(90f, self.getPitch() + TURN));
        boolean ready = self.getPitch() >= 89f;
        input = keys(false, ready, false);
        if (ready) {
            client.interactionManager.interactItem(self, Hand.MAIN_HAND);
            self.swingHand(Hand.MAIN_HAND);
        }
        return true;
    }

    int weapon(ClientPlayerEntity self) {
        int sword = slot(self, s -> s.isIn(ItemTags.SWORDS));
        int axe = slot(self, s -> s.isIn(ItemTags.AXES));
        return gamemode.get().equals(AXE) ? (axe >= 0 ? axe : sword) : (sword >= 0 ? sword : axe);
    }

    static int slot(ClientPlayerEntity self, Predicate<ItemStack> wanted) {
        return Shieldbreaker.hotbarSlot(self, wanted);
    }

    static void select(ClientPlayerEntity self, int slot) {
        if (slot >= 0) {
            self.getInventory().setSelectedSlot(slot);
        }
    }

    static void aimAt(ClientPlayerEntity self, PlayerEntity target) {
        double distance = Math.hypot(target.getX() - self.getX(), target.getZ() - self.getZ());
        turn(self, yawTo(self, target), (float) -Math.toDegrees(Math.atan2(target.getBodyY(0.6) - self.getEyeY(), distance)));
    }

    static float yawTo(ClientPlayerEntity self, PlayerEntity target) {
        return (float) Math.toDegrees(Math.atan2(self.getX() - target.getX(), target.getZ() - self.getZ()));
    }

    /** Turns by one tick's worth. Returns whether it faces that way now. */
    static boolean turn(ClientPlayerEntity self, float yaw, float pitch) {
        float yawLeft = MathHelper.wrapDegrees(yaw - self.getYaw());
        float pitchLeft = pitch - self.getPitch();
        self.setYaw(self.getYaw() + MathHelper.clamp(yawLeft, -TURN, TURN));
        self.setPitch(MathHelper.clamp(self.getPitch() + MathHelper.clamp(pitchLeft, -TURN, TURN), -90f, 90f));
        return Math.abs(yawLeft) <= TURN && Math.abs(pitchLeft) <= TURN;
    }

    private void move(ClientPlayerEntity self, double distance, boolean mayCrit) {
        boolean forward = distance > (mayCrit ? STOP_DISTANCE : 0.8) && (!self.isOnGround() || groundAhead(self, 1));
        boolean sprint = forward && distance > SPRINT_DISTANCE;
        if (!sprint) {
            self.setSprinting(false);
        }
        float ticksLeft = (1f - self.getAttackCooldownProgress(0f)) * self.getAttackCooldownProgressPerTick();
        boolean critJump = mayCrit && crits.get() && distance < 3.5 && ticksLeft <= JUMP_LEAD;
        boolean jump = self.isTouchingWater() || (self.isOnGround() && (critJump || (forward && self.horizontalCollision)));
        input = keys(forward, jump, sprint);
    }

    private static PlayerInput keys(boolean forward, boolean jump, boolean sprint) {
        return new PlayerInput(forward, false, false, false, jump, false, sprint);
    }

    /** Whether there is ground at most a few blocks below the next step (1 is forward, -1 is back), so it doesn't run off a cliff. */
    boolean groundAhead(ClientPlayerEntity self, int direction) {
        Vec3d ahead = self.getEntityPos().add(Vec3d.fromPolar(0, self.getYaw()).multiply(direction));
        for (int i = 0; i <= MAX_DROP; i++) {
            BlockPos pos = BlockPos.ofFloored(ahead.x, self.getY() + 0.5 - i, ahead.z);
            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
