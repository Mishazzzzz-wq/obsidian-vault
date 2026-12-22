package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.mine.BlockFinder;
import dev.voidvisuals.mine.Digging;
import dev.voidvisuals.mine.MinePlanner;
import dev.voidvisuals.mine.MobGuard;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.Aim;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Walks and digs to the nearest chosen block, mines it, picks up what it dropped and goes on to the next.
 * It digs with the attack key on whatever the crosshair is on, so mining takes its normal time and reach.
 *
 * <p>Off by default: it finds blocks through stone (X-ray) and plays by itself, which many servers ban.
 */
public final class AutoMiner extends Module {
    private static final PlayerInput STAND = new PlayerInput(false, false, false, false, false, false, false);
    /** Places the route search looks at per tick. */
    private static final int SEARCH_PER_TICK = 1500;
    /** Close enough to the middle of a cell to go on to the next. */
    private static final double ARRIVED = 0.3;
    /** How far from the mined block a drop still counts as its own. */
    private static final double DROP_RADIUS = 2.5;
    /** Ticks for drops to appear and be picked up from where you stand. */
    private static final int DROP_WAIT = 12;
    /** Ticks allowed for a step, on top of twice the digging time, before it counts as stuck. */
    private static final int STUCK = 80;
    private static final int MAX_FAILURES = 40;

    private final BlockListSetting blocks = addSetting(new BlockListSetting("Blocks", "Pick the blocks to mine",
            List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE)));
    private final NumberSetting range = addSetting(new NumberSetting("Range",
            "How far to look for blocks (only loaded chunks)", 64, 16, 128, 16).suffix(" blocks"));
    private final NumberSetting stopBelow = addSetting(new NumberSetting("Low Health",
            "Stops mining at this health", 6, 1, 9, 0.5).suffix(" hearts"));
    private final BooleanSetting fightMobs = addSetting(new BooleanSetting("Fight Mobs",
            "Fights mobs that come close and backs away from creepers. Off: stops when anything hurts you", true));
    private final BooleanSetting logOut = addSetting(new BooleanSetting("Log Out on Low Health",
            "Leaves the server at low health. Keeps watching your health after mining stops", false));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Auto Miner on or off", KeybindSetting.UNBOUND));

    private final MobGuard guard = new MobGuard();
    private ClientWorld world;
    /** Mining is over, and only Log Out on Low Health still runs. */
    private boolean onlyWatching;
    private boolean digging;
    private PlayerInput input;

    private BlockPos target;
    /** The drop being fetched, or null while going for a block. */
    private ItemEntity drop;
    private BlockPos lastMined;
    private int dropWait;
    private MinePlanner planner;
    private List<BlockPos> path;
    private int step;
    private int stepTicks;
    private double stepLimit;
    private BlockPos digCell;
    private int mined;
    private final Set<BlockPos> unreachable = new HashSet<>();
    private final Set<Integer> skippedDrops = new HashSet<>();

    public AutoMiner() {
        super("Auto Miner", "Digs to the blocks you pick and mines them for you (many servers ban this)", Category.UTILITY, false);
    }

    @Override
    protected void onEnable() {
        world = MinecraftClient.getInstance().world;
        onlyWatching = false;
        mined = 0;
        lastMined = null;
        dropWait = 0;
        unreachable.clear();
        skippedDrops.clear();
        guard.reset();
        clearTarget();
        Notifications.push("Auto Miner: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        release();
        clearTarget();
        world = null;
    }

    public PlayerInput input() {
        return isEnabled() ? input : null;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world != world || self.isDead()) {
            stop("Auto Miner stopped");
            return;
        }
        boolean low = self.getHealth() <= stopBelow.get() * 2;
        if (low && logOut.get()) {
            setEnabled(false);
            // After this tick: leaving takes the world away from whatever still runs in it.
            client.send(() -> client.disconnect(Text.literal("Auto Miner: low health")));
            Notifications.push("Auto Miner logged out: low health");
            return;
        }
        if (onlyWatching) {
            return;
        }
        if (client.currentScreen != null || Freecam.active || self.isSpectator() || Modules.ATTACK_AURA.input() != null) {
            release();
            return;
        }
        if (fightMobs.get()) {
            // Before every reason to stop: standing still among mobs would be worse.
            PlayerInput fight = guard.tick(client, self);
            if (fight != null) {
                letGo(client);
                input = fight;
                return;
            }
        }
        String reason = reasonToStop(self, low);
        if (reason != null) {
            finish(reason);
            return;
        }
        input = STAND;
        work(client, self);
    }

    private String reasonToStop(ClientPlayerEntity self, boolean low) {
        if (low) {
            return "low health";
        }
        if (self.hurtTime > 0 && !(fightMobs.get() && MobGuard.hurtByMob(self))) {
            return "you took damage";
        }
        MobEntity danger = MobGuard.danger(self);
        if (danger != null) {
            return danger.getName().getString() + " nearby";
        }
        return self.getInventory().getEmptySlot() < 0 ? "inventory full" : null;
    }

    private void work(MinecraftClient client, ClientPlayerEntity self) {
        if (target != null && drop == null && !isWanted(world.getBlockState(target))) {
            mined++;
            lastMined = target;
            dropWait = DROP_WAIT;
            clearTarget();
        }
        if (drop != null && drop.isRemoved()) {
            clearTarget();
        }
        if (dropWait > 0) {
            dropWait--;
            letGo(client);
            return;
        }
        if (target == null) {
            letGo(client);
            if (self.isOnGround() || self.isTouchingWater()) {
                choose(self);
            }
            return;
        }
        if (path == null) {
            letGo(client);
            if (planner.step(SEARCH_PER_TICK)) {
                path = planner.path();
                planner = null;
                step = 1;
                resetStep();
                if (path == null) {
                    giveUp();
                }
            }
            return;
        }
        if (++stepTicks > stepLimit) {
            giveUp();
            return;
        }
        follow(client, self);
    }

    /** Picks the next thing to do: a drop from the last block, or the nearest block. */
    private void choose(ClientPlayerEntity self) {
        BlockPos feet = BlockPos.ofFloored(self.getX(), self.getY() + 0.2, self.getZ());
        BlockPos next = findNext(self, feet);
        if (!isEnabled() || onlyWatching) {
            // Nothing left to mine, so it just stopped.
            return;
        }
        // In a vein, mine on first: the drops are collected at its end.
        if (lastMined != null && (next == null || !next.isWithinDistance(feet, 3.5))) {
            drop = findDrop(self);
            if (drop != null) {
                target = drop.getBlockPos();
                planner = new MinePlanner(world, self, feet, target, target::equals);
                return;
            }
            lastMined = null;
        }
        if (next == null) {
            return;
        }
        target = next;
        planner = new MinePlanner(world, self, feet, target, MinePlanner.besides(target));
    }

    private BlockPos findNext(ClientPlayerEntity self, BlockPos feet) {
        if (blocks.get().isEmpty()) {
            finish("pick some blocks first");
            return null;
        }
        Predicate<BlockState> minable = state -> isWanted(state) && Digging.toolFor(self, state) >= 0;
        if (blocks.get().keySet().stream().noneMatch(b -> minable.test(b.getDefaultState()))) {
            finish("no tool in your hotbar can mine these, or it's about to break");
            return null;
        }
        BlockPos next = BlockFinder.nearest(world, feet, range.get().intValue(), minable,
                pos -> !unreachable.contains(pos) && Digging.canDig(world, pos));
        if (next == null && (lastMined == null || findDrop(self) == null)) {
            finish(mined == 0 ? "none of your blocks can be reached here" : "nothing left to mine, " + mined + " mined");
        }
        return next;
    }

    private ItemEntity findDrop(ClientPlayerEntity self) {
        ItemEntity nearest = null;
        for (var entity : world.getEntities()) {
            if (entity instanceof ItemEntity item && item.isOnGround() && !skippedDrops.contains(item.getId())
                    && item.squaredDistanceTo(Vec3d.ofCenter(lastMined)) < DROP_RADIUS * DROP_RADIUS
                    && (nearest == null || self.squaredDistanceTo(item) < self.squaredDistanceTo(nearest))) {
                nearest = item;
            }
        }
        return nearest;
    }

    private boolean isWanted(BlockState state) {
        return blocks.get().containsKey(state.getBlock());
    }

    /** One tick along the path: dig what's in the way of the next step, else walk it, and mine at the end. */
    private void follow(MinecraftClient client, ClientPlayerEntity self) {
        if (step >= path.size()) {
            if (drop != null) {
                // On the spot and still not picked up.
                if (stepTicks > 20) {
                    giveUp();
                }
            } else {
                dig(client, self, target, path.getLast());
            }
            return;
        }
        BlockPos from = path.get(step - 1);
        BlockPos to = path.get(step);
        Vec3d middle = Vec3d.ofBottomCenter(to);
        double distance = Math.hypot(middle.x - self.getX(), middle.z - self.getZ());
        if (distance < ARRIVED && Math.abs(self.getY() - to.getY()) < 0.6 && self.isOnGround()) {
            step++;
            resetStep();
            return;
        }
        // Pushed off the way, or something changed: plan again from here.
        if (distance > 2 || self.getY() < Math.min(from.getY(), to.getY()) - 1 || !MinePlanner.isSafe(world, to)) {
            replan();
            return;
        }
        boolean between = !self.getBlockPos().equals(from);
        for (BlockPos cell : MinePlanner.cells(from, to)) {
            if (!Digging.isOpen(world, cell)) {
                if (between && !self.isOnGround()) {
                    letGo(client);
                } else {
                    dig(client, self, cell, from);
                }
                return;
            }
        }
        letGo(client);
        walk(self, middle, to.getY() > self.getY() + 0.5);
    }

    private void walk(ClientPlayerEntity self, Vec3d to, boolean up) {
        float yaw = (float) Math.toDegrees(Math.atan2(self.getX() - to.x, to.z - self.getZ()));
        Aim.turn(self, yaw, 20);
        boolean facing = Math.abs(MathHelper.wrapDegrees(yaw - self.getYaw())) < 30;
        input = new PlayerInput(facing, false, false, false, facing && up && self.isOnGround(), false, false);
    }

    /** Aims at a block and holds the attack key once the crosshair is on it. */
    private void dig(MinecraftClient client, ClientPlayerEntity self, BlockPos cell, BlockPos standing) {
        if (!Digging.canDig(world, cell)) {
            replan();
            return;
        }
        if (!cell.equals(digCell)) {
            digCell = cell;
            stepTicks = 0;
            BlockState state = world.getBlockState(cell);
            stepLimit = STUCK + 2 * Digging.ticks(self, state, state.getHardness(world, cell));
        }
        Vec3d spot = visibleSpot(self, cell);
        if (spot == null) {
            letGo(client);
            Vec3d middle = Vec3d.ofBottomCenter(standing);
            if (Math.hypot(middle.x - self.getX(), middle.z - self.getZ()) > 0.15) {
                walk(self, middle, false);
            }
            return;
        }
        int tool = Digging.toolFor(self, world.getBlockState(cell));
        if (tool >= 0) {
            self.getInventory().setSelectedSlot(tool);
        }
        Aim.at(self, spot);
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && (hit.getBlockPos().equals(cell) || Digging.isOpen(world, hit.getBlockPos()))) {
            client.options.attackKey.setPressed(true);
            digging = true;
        } else {
            letGo(client);
        }
    }

    /** A point on a block that can be hit from here, or null. Plants and torches in front don't count: they get dug too. */
    private Vec3d visibleSpot(ClientPlayerEntity self, BlockPos cell) {
        Vec3d eye = self.getEyePos();
        double reach = self.getBlockInteractionRange();
        Vec3d center = Vec3d.ofCenter(cell);
        for (double out : new double[]{0.45, 0.2}) {
            for (Direction side : Direction.values()) {
                Vec3d spot = center.add(Vec3d.of(side.getVector()).multiply(out));
                if (eye.squaredDistanceTo(spot) > reach * reach) {
                    continue;
                }
                BlockHitResult hit = world.raycast(new RaycastContext(eye, spot, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, self));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(cell)) {
                    return spot;
                }
            }
        }
        return null;
    }

    private void resetStep() {
        stepTicks = 0;
        stepLimit = STUCK;
        digCell = null;
    }

    /** Forgets the way but not the block: it is chosen and planned again from where you are. */
    private void replan() {
        clearTarget();
    }

    /** Leaves this block or drop alone from now on. */
    private void giveUp() {
        if (drop != null) {
            skippedDrops.add(drop.getId());
        } else {
            unreachable.add(target);
        }
        clearTarget();
        if (unreachable.size() >= MAX_FAILURES) {
            finish("can't get to the blocks around here");
        }
    }

    private void clearTarget() {
        target = null;
        drop = null;
        planner = null;
        path = null;
        resetStep();
    }

    /** Ends the mining. Log Out on Low Health keeps the module on to watch your health. */
    private void finish(String reason) {
        if (!logOut.get()) {
            stop("Auto Miner stopped: " + reason);
            return;
        }
        release();
        clearTarget();
        onlyWatching = true;
        Notifications.push("Auto Miner stopped: " + reason + ". Still watching your health");
    }

    private void stop(String message) {
        Notifications.push(message);
        setEnabled(false);
    }

    private void release() {
        input = null;
        letGo(MinecraftClient.getInstance());
    }

    private void letGo(MinecraftClient client) {
        if (digging) {
            digging = false;
            client.options.attackKey.setPressed(false);
        }
    }
}
