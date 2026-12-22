package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.mine.BlockFinder;
import dev.voidvisuals.mine.Digging;
import dev.voidvisuals.mine.MinePlanner;
import dev.voidvisuals.mine.MobGuard;
import dev.voidvisuals.mine.PathDigger;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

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
    /** Places the route search looks at per tick. */
    private static final int SEARCH_PER_TICK = 1500;
    /** How far from the mined block a drop still counts as its own. */
    private static final double DROP_RADIUS = 2.5;
    /** Ticks for drops to appear and be picked up from where you stand. */
    private static final int DROP_WAIT = 12;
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
    private final PathDigger digger = new PathDigger();
    private ClientWorld world;
    /** Mining is over, and only Log Out on Low Health still runs. */
    private boolean onlyWatching;
    private PlayerInput input;

    private BlockPos target;
    /** The drop being fetched, or null while going for a block. */
    private ItemEntity drop;
    private BlockPos lastMined;
    private int dropWait;
    private MinePlanner planner;
    private List<BlockPos> path;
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
        if (Modules.BASE_HUNTER.isEnabled()) {
            Modules.BASE_HUNTER.setEnabled(false);
        }
        if (Modules.SCHEMATIC_BUILDER.isEnabled()) {
            Modules.SCHEMATIC_BUILDER.setEnabled(false);
        }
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
                digger.letGo(client);
                input = fight;
                return;
            }
        }
        String reason = reasonToStop(self, low);
        if (reason != null) {
            finish(reason);
            return;
        }
        input = PathDigger.STAND;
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
            digger.letGo(client);
            return;
        }
        if (target == null) {
            digger.letGo(client);
            if (self.isOnGround() || self.isTouchingWater()) {
                choose(self);
            }
            return;
        }
        if (path == null) {
            digger.letGo(client);
            if (planner.step(SEARCH_PER_TICK)) {
                path = planner.path();
                planner = null;
                if (path == null) {
                    giveUp();
                } else {
                    digger.start(world, path);
                }
            }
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

    /** One tick along the path, and mining the block at its end. */
    private void follow(MinecraftClient client, ClientPlayerEntity self) {
        PathDigger.Result result = digger.follow(client, self);
        if (result == PathDigger.Result.ARRIVED) {
            if (drop == null) {
                result = digger.digFromEnd(client, self, target);
            } else if (digger.waited() > 20) {
                // On the spot and still not picked up.
                result = PathDigger.Result.STUCK;
            }
        }
        input = digger.input();
        if (result == PathDigger.Result.CHANGED) {
            replan();
        } else if (result == PathDigger.Result.STUCK) {
            giveUp();
        }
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
        digger.letGo(MinecraftClient.getInstance());
    }
}
