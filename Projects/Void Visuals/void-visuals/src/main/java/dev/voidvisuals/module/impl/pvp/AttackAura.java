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
import dev.voidvisuals.util.Aim;
import net.minecraft.block.Blocks;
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
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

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
    /** Close enough to stop walking in, and to stop sprinting (a sprinting player can't crit). */
    private static final double STOP_DISTANCE = 2.2;
    static final double SPRINT_DISTANCE = 4;
    /** A jump starts falling after about this many ticks, which is when a hit crits. */
    private static final float JUMP_LEAD = 6f;
    /** Ticks a target is still followed after it goes out of sight. */
    private static final int MEMORY = 40;
    private static final int MAX_DROP = 4;
    /** Parts of the target's height to aim at, the first one in view. */
    private static final double[] AIM_AT = {0.6, 0.85, 0.35, 0.12};
    private static final double NEAR_SIDE = 0.25;
    /** Distance to keep from someone in a web, so as not to get caught in it too. */
    private static final double WEB_FROM = 2.3;
    private static final double WEB_TO = 2.8;
    /** Ticks a charged weapon waits for a crit before it hits anyway, under a low ceiling for example. */
    private static final int CRIT_WAIT = 10;
    private static final String BALANCED = "Balanced";
    private static final String CRITS = "Crits";
    private static final String COMBO = "Combo";
    /** Combo: wait this far away until the weapon is nearly charged, then step in with this many ticks left. */
    private static final double SPACING = 3.2;
    private static final double TOO_CLOSE = 2.4;
    private static final float STEP_IN = 5f;
    /** Balanced goes for a crit after this many knockback hits, when the opponent is close enough. */
    private static final int COMBO_HITS = 2;
    /** Ticks to let go of forward after a knockback hit, so the next one can sprint again. */
    private static final int RESET = 2;
    /** Ticks a charged weapon waits for the sprint before it hits anyway. */
    private static final int SPRINT_WAIT = 6;

    private final ModeSetting gamemode = addSetting(new ModeSetting("Gamemode", "How to fight, and with which weapon",
            SWORD, List.of(SWORD, AXE, MACE, SMP, DIAMOND_SMP, UHC)));
    private final NumberSetting range = addSetting(new NumberSetting("Target Range",
            "How close a player must be to go after them (hits still need normal reach)", 16, 4, 32, 1).suffix(" blocks"));
    private final ModeSetting style = addSetting(new ModeSetting("Fight Style",
            "Crits hits hardest, Combo keeps knocking them back, Balanced does both", BALANCED, List.of(BALANCED, CRITS, COMBO)));
    private final NumberSetting eatBelow = addSetting(new NumberSetting("Eat Below",
            "Eats a golden apple from your hotbar at this health or lower", 5, 1, 9, 0.5).suffix(" hearts").visibleWhen(this::usesItems));
    private final BooleanSetting aggro = addSetting(new BooleanSetting("Aggro",
            "Keeps attacking an opponent who is nearly dead or eating, instead of healing first", true).visibleWhen(this::usesItems));
    private final BooleanSetting drain = addSetting(new BooleanSetting("Drain",
            "Places cobwebs in your opponent's water and stays on them when they try to mend", true).visibleWhen(this::usesItems));
    private final BooleanSetting waterOut = addSetting(new BooleanSetting("Water Out",
            "Gets out of cobwebs with a water bucket, then takes the water back", true).visibleWhen(this::usesItems));
    private final BooleanSetting webbing = addSetting(new BooleanSetting("Webbing",
            "Puts cobwebs on your opponent after hits, when they run, and right after breaking their shield", true).visibleWhen(this::usesItems));
    private final BooleanSetting trap = addSetting(new BooleanSetting("Wall Trap",
            "Beside a wall: a web at their head, a pressure plate at their feet and blocks around them", true)
            .visibleWhen(() -> usesItems() && webbing.get()));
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
    /** Knockback hits since the last crit, ticks left without pressing forward, and ticks the weapon has been charged. */
    private int comboHits;
    private int reset;
    private int charged;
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
        comboHits = 0;
        reset = 0;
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

    boolean waterOut() {
        return waterOut.get();
    }

    boolean webbing() {
        return webbing.get();
    }

    boolean trap() {
        return trap.get();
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
                if (!input.sprint()) {
                    self.setSprinting(false);
                }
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
        // A web stops every fall, so there are no crits in one, and no knockback run either.
        boolean stuck = AuraPlace.inWeb(self);
        boolean crit = !flying && !stuck && wantsCrit(distance);
        boolean combo = !flying && !stuck && !crit;
        reset--;
        charged = self.getAttackCooldownProgress(0.5f) >= 1f ? charged + 1 : 0;
        move(self, distance, flying, crit, combo);

        if (self.isOnGround() || self.getVelocity().y > 0) {
            smashed = false;
        }
        boolean falling = !self.isOnGround() && self.getVelocity().y < 0 && self.fallDistance > 0;
        boolean ready = flying ? smash && !smashed
                : charged > 0 && (stuck || falling || self.isTouchingWater() || self.isClimbing()
                || (combo && (self.isSprinting() || charged > SPRINT_WAIT)) || charged > CRIT_WAIT);
        if (ready && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == target
                && self.getEyePos().squaredDistanceTo(hit.getPos()) <= self.getEntityInteractionRange() * self.getEntityInteractionRange()) {
            boolean shieldUp = Shieldbreaker.shieldBlocks(target, self) && slot(self, stack -> stack.isIn(ItemTags.AXES)) >= 0;
            boolean knockback = combo && !falling;
            attacking = true;
            try {
                client.interactionManager.attackEntity(self, target);
            } finally {
                attacking = false;
            }
            self.swingHand(Hand.MAIN_HAND);
            smashed = flying;
            comboHits = knockback ? comboHits + 1 : 0;
            reset = knockback ? RESET : 0;
            items.hit(shieldUp);
        }
    }

    /** Balanced: crits on someone who is held, nearly dead, or close by after a few knockback hits. */
    private boolean wantsCrit(double distance) {
        return switch (style.get()) {
            case CRITS -> true;
            case COMBO -> false;
            default -> AuraPlace.inWeb(target) || target.getHealth() + target.getAbsorptionAmount() <= AuraItems.WEAK
                    || (comboHits >= COMBO_HITS && target.isOnGround() && distance < SPACING);
        };
    }

    /** Mace mode: a wind charge at your own feet. Returns whether this tick is used for it. */
    private boolean launch(MinecraftClient client, ClientPlayerEntity self) {
        int charge = slot(self, s -> s.isOf(Items.WIND_CHARGE));
        if (charge < 0 || self.getItemCooldownManager().isCoolingDown(self.getInventory().getStack(charge))) {
            return false;
        }
        select(self, charge);
        self.setPitch(Math.min(90f, self.getPitch() + Aim.TURN));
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
        Aim.at(self, openPart(self, target));
    }

    /** A part of the target's near side that no block covers: a web at their head leaves only the legs, for example. */
    private static Vec3d openPart(ClientPlayerEntity self, PlayerEntity target) {
        Vec3d near = target.getEntityPos().add(Vec3d.fromPolar(0, yawTo(self, target)).multiply(-NEAR_SIDE));
        for (double part : AIM_AT) {
            Vec3d point = new Vec3d(near.x, target.getBodyY(part), near.z);
            if (AuraPlace.look(self, point, RaycastContext.FluidHandling.NONE).getType() == HitResult.Type.MISS) {
                return point;
            }
        }
        return new Vec3d(near.x, target.getBodyY(AIM_AT[0]), near.z);
    }

    static float yawTo(ClientPlayerEntity self, PlayerEntity target) {
        return (float) Math.toDegrees(Math.atan2(self.getX() - target.getX(), target.getZ() - self.getZ()));
    }

    static boolean turn(ClientPlayerEntity self, float yaw, float pitch) {
        return Aim.turn(self, yaw, pitch);
    }

    private void move(ClientPlayerEntity self, double distance, boolean flying, boolean crit, boolean combo) {
        float ticksLeft = (1f - self.getAttackCooldownProgress(0f)) * self.getAttackCooldownProgressPerTick();
        boolean held = !flying && AuraPlace.inWeb(target);
        boolean closer = combo ? reset <= 0 && (distance > SPACING || (ticksLeft <= STEP_IN && distance > 0.8))
                : distance > (flying ? 0.8 : held ? WEB_TO : STOP_DISTANCE);
        boolean forward = closer && (!self.isOnGround() || groundAhead(self, 1));
        // Around cobwebs, or no closer when the opponent is right behind one.
        boolean web = forward && !AuraPlace.inWeb(self) && webWithin(self, 0);
        boolean left = web && distance >= SPACING && !webWithin(self, -90) && groundTowards(self, -90);
        boolean right = web && distance >= SPACING && !left && !webWithin(self, 90) && groundTowards(self, 90);
        forward &= !web;
        boolean back = !forward && ((combo && distance < TOO_CLOSE && ticksLeft > STEP_IN) || (held && distance < WEB_FROM))
                && groundAhead(self, -1);
        boolean sprint = forward && (combo || distance > SPRINT_DISTANCE);
        if (!sprint) {
            self.setSprinting(false);
        }
        boolean critJump = crit && distance < 3.5 && ticksLeft <= JUMP_LEAD;
        boolean jump = self.isTouchingWater() || (self.isOnGround() && (critJump || (forward && self.horizontalCollision)));
        input = new PlayerInput(forward, back, left, right, jump, false, sprint);
    }

    /** Whether there's a cobweb within a step, in a direction relative to where the player looks. */
    private boolean webWithin(ClientPlayerEntity self, float direction) {
        Vec3d step = Vec3d.fromPolar(0, self.getYaw() + direction).multiply(1.2);
        return world.getStatesInBox(self.getBoundingBox().stretch(step)).anyMatch(s -> s.isOf(Blocks.COBWEB));
    }

    private static PlayerInput keys(boolean forward, boolean jump, boolean sprint) {
        return new PlayerInput(forward, false, false, false, jump, false, sprint);
    }

    /** Whether there is ground at most a few blocks below the next step (1 is forward, -1 is back), so it doesn't run off a cliff. */
    boolean groundAhead(ClientPlayerEntity self, int direction) {
        return groundTowards(self, direction > 0 ? 0 : 180);
    }

    private boolean groundTowards(ClientPlayerEntity self, float direction) {
        Vec3d ahead = self.getEntityPos().add(Vec3d.fromPolar(0, self.getYaw() + direction));
        for (int i = 0; i <= MAX_DROP; i++) {
            BlockPos pos = BlockPos.ofFloored(ahead.x, self.getY() + 0.5 - i, ahead.z);
            if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
