package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.mine.Digging;
import dev.voidvisuals.mine.MobGuard;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.schematic.Blueprint;
import dev.voidvisuals.schematic.BuildBag;
import dev.voidvisuals.schematic.BuildPlanner;
import dev.voidvisuals.schematic.BuildPreview;
import dev.voidvisuals.schematic.BuildWalker;
import dev.voidvisuals.schematic.LitematicaLink;
import dev.voidvisuals.schematic.Pace;
import dev.voidvisuals.schematic.PlacedSchematic;
import dev.voidvisuals.schematic.Placing;
import dev.voidvisuals.schematic.SchematicFiles;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BlockListSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.Util;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Builds a schematic from the blocks in your inventory: walks to a place it can build from, sneaks, looks at the spot and
 * clicks, from the bottom up. Where it can't reach, it stacks cheap blocks under itself, and digs them away at the end.
 *
 * <p>It breaks only blocks it placed itself. Off by default: it plays by itself, which many servers ban.
 */
public final class SchematicBuilder extends Module {
    private static final long SEARCH_NANOS = 4_000_000;
    /** Places looked at in one search. */
    private static final int AT_ONCE = 24;
    /** Clicks that didn't stick before a place is left alone. */
    private static final int MAX_TRIES = 4;
    /** Ticks for lining up a click. */
    private static final int MAX_AIM = 80;
    /** Ticks to hold still before placing a block that lands the way the head looks. One would do without lag. */
    private static final int HOLD = 3;
    private static final BlockState WATER = Blocks.WATER.getDefaultState();
    /** How many layers it may build ahead. */
    private static final int AHEAD = 2;
    /** Ticks until poured water has stopped flowing and what it set off is over. */
    private static final int CALM = 40;
    /** With fewer scaffold blocks than this it takes old ones back, until it has enough again. */
    private static final int FEW = 8;
    private static final int ENOUGH = 28;
    private static final int PICKUP = 16;
    private static final int INDOORS = 40;
    private static final int RECHECK = 20;
    private static final List<Direction> WAYS = List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN);

    /** A place to fill; {@code wanted} is null for a block that only helps and goes away again. */
    private record Target(BlockPos pos, BlockState wanted, Item item) {
    }

    private final PlacedSchematic placed = new PlacedSchematic();

    private final ActionSetting file = addSetting(new ActionSetting("Schematic",
            "Files in the schematics folder (.litematic, .schem, .nbt). Load puts it in front of you", SchematicFiles::list, "Load", this::load));
    private final ActionSetting folder = addSetting(new ActionSetting("Schematics Folder", "Drop your schematic files here", "Open",
            () -> Util.getOperatingSystem().open(SchematicFiles.directory().toFile())));
    private final ActionSetting here = addSetting(new ActionSetting("Place Here", "Puts it in front of where you stand and look", "Place", this::placeHere));
    private final ActionSetting move = addSetting(new ActionSetting("Move", "Moves it by one block",
            List.of("North", "South", "West", "East", "Up", "Down"), "Move", i -> changePlaced(() -> placed.move(WAYS.get(i)))));
    private final ActionSetting turn = addSetting(new ActionSetting("Turn", "Turns it by a quarter", "Turn", () -> changePlaced(placed::turn)));
    private final ActionSetting remove = addSetting(new ActionSetting("Remove", "Takes the preview away. Built blocks stay", "Remove", () -> changePlaced(placed::remove)));
    private final BooleanSetting preview = addSetting(new BooleanSetting("Preview", "Shows what is still to be built. Red: something is in the way", true));
    private final NumberSetting smoothness = addSetting(new NumberSetting("Smoothness",
            "1: snaps to each spot and builds as fast as it can. 10: turns slowly and smoothly and takes its time", 5, 1, 10, 1));
    private final BlockListSetting scaffoldBlocks = addSetting(new BlockListSetting("Scaffold Blocks",
            "Cheap blocks to stand on for high places. It removes them at the end",
            List.of(Blocks.DIRT, Blocks.COBBLESTONE, Blocks.NETHERRACK, Blocks.COBBLED_DEEPSLATE)));
    private final NumberSetting stopBelow = addSetting(new NumberSetting("Low Health", "Stops building at this health", 6, 1, 9, 0.5).suffix(" hearts"));
    private final BooleanSetting fightMobs = addSetting(new BooleanSetting("Fight Mobs",
            "Fights mobs that come close and backs away from creepers. Off: stops when anything hurts you", true));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Starts or stops building", KeybindSetting.UNBOUND));
    public final KeybindSetting placeKey = addSetting(new KeybindSetting("Place Key", "Same as Place Here", KeybindSetting.UNBOUND));

    private final MobGuard guard = new MobGuard();
    private final BuildBag bag = new BuildBag();
    /** Kept when it is turned off, so the next run still cleans up. */
    private final Set<BlockPos> scaffold = new HashSet<>();
    private final Set<BlockPos> built = new HashSet<>();
    /** Places that came out wrong and were dug up once. If it happens again they stay. */
    private final Set<BlockPos> redone = new HashSet<>();
    private final BuildWalker walker = new BuildWalker(bag, scaffold);
    private Blueprint plan;
    /** The placement in Litematica that is being built, or null. */
    private LitematicaLink link;
    private Blueprint linked;
    private ClientWorld world;
    private PlayerInput input;

    private Target target;
    private BlockPos digging;
    private Placing.Aim aim;
    private Vec3d aimedFrom;
    private int aiming;
    /** Ticks since the view last moved. */
    private int still;
    private float lastYaw;
    private float lastPitch;
    private BuildPlanner planner;
    /** What the search for a place to stand is for, unless it is for digging. */
    private List<Target> wantedNext = List.of();
    /** The places the current search is about. */
    private List<BlockPos> searched = List.of();
    private boolean walking;
    private int delay;
    private final Map<BlockPos, Integer> tries = new HashMap<>();
    private final Set<BlockPos> failed = new HashSet<>();
    /** Something was placed since places were last given up on, so they may work now. */
    private boolean progress;
    private boolean waitingForBlocks;
    /** How many scaffold blocks it wants to have again before it goes on. */
    private int gather;
    private int reclaims;
    /** Where scaffold was dug away, and the dropped blocks it already went to. */
    private final Set<BlockPos> dug = new HashSet<>();
    private final Set<Integer> fetched = new HashSet<>();
    private long calmAt;

    public SchematicBuilder() {
        super("Schematic Builder", "Builds a schematic for you from the blocks in your inventory (many servers ban this)", Category.UTILITY, false);
        BuildPreview.show(() -> preview.get() ? placed.get() : null);
    }

    private void load(int index) {
        List<String> files = SchematicFiles.list();
        if (index >= files.size()) {
            Notifications.push("Put a schematic into the schematics folder first");
            return;
        }
        if (MinecraftClient.getInstance().player == null) {
            Notifications.push("Join a world first");
            return;
        }
        change(() -> {
            try {
                placed.put(files.get(index));
                Blueprint b = placed.get();
                Notifications.push(b.schematic.name() + ": " + b.order.size() + " blocks, "
                        + b.schematic.sizeX() + " x " + b.schematic.sizeY() + " x " + b.schematic.sizeZ());
            } catch (IOException e) {
                Notifications.push("Can't load it: " + e.getMessage());
            }
        });
    }

    public void placeHere() {
        changePlaced(placed::putInFront);
    }

    private void changePlaced(Runnable change) {
        if (placed.get() == null) {
            Notifications.push("Load a schematic first");
        } else {
            change(change);
        }
    }

    /** Changes the placed schematic, which ends the building of the old one. */
    private void change(Runnable change) {
        if (isEnabled()) {
            stop("Schematic Builder stopped: the schematic moved");
        }
        change.run();
    }

    @Override
    protected void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        world = client.world;
        Blueprint next = placed.get();
        try {
            LitematicaLink selected = LitematicaLink.selected();
            if (selected != null) {
                next = selected.equals(link) ? linked : selected.load();
                linked = next;
            }
            link = selected;
        } catch (IOException e) {
            Notifications.push("Can't use the Litematica placement: " + e.getMessage());
            next = null;
            link = null;
        }
        if (next != plan) {
            // Whatever was built belongs to the old one, or to another world.
            scaffold.clear();
            built.clear();
            redone.clear();
            dug.clear();
        }
        plan = next;
        failed.clear();
        tries.clear();
        bag.reset();
        guard.reset();
        progress = false;
        gather = 0;
        reclaims = 0;
        fetched.clear();
        waitingForBlocks = false;
        calmAt = 0;
        delay = 0;
        clearJob();
        if (client.player == null) {
            return; // Was on in the saved settings: the first tick turns it off.
        }
        if (plan == null) {
            return;
        }
        if (Modules.AUTO_MINER.isEnabled()) {
            Modules.AUTO_MINER.setEnabled(false);
        }
        if (Modules.BASE_HUNTER.isEnabled()) {
            Modules.BASE_HUNTER.setEnabled(false);
        }
        Notifications.push("Schematic Builder: anti-cheats may flag you for this");
        String missing = missing(client.player);
        if (missing != null) {
            Notifications.push("Still needed: " + missing);
        }
    }

    @Override
    protected void onDisable() {
        release();
        clearJob();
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
            stop("Schematic Builder stopped");
            return;
        }
        if (plan == null) {
            stop("Load a schematic in the settings of Schematic Builder, or select a placement in Litematica");
            return;
        }
        if (client.currentScreen instanceof AbstractSignEditScreen && target != null) {
            client.setScreen(null); // Opened by the sign it just put up.
        }
        if (client.currentScreen != null || Freecam.active || self.isSpectator() || Modules.ATTACK_AURA.input() != null) {
            release();
            return;
        }
        if (fightMobs.get()) {
            PlayerInput fight = guard.tick(client, self);
            if (fight != null) {
                walker.letGo(client);
                clearJob(); // It may end up somewhere else.
                input = fight;
                return;
            }
        }
        String reason = reasonToStop(self);
        if (reason != null) {
            stop("Schematic Builder stopped: " + reason);
            return;
        }
        if (self.age % RECHECK == 0) {
            if (link != null && !isStillSelected()) {
                stop("Schematic Builder stopped: the placement changed in Litematica");
                return;
            }
            showProgress(self);
        }
        work(client, self);
    }

    private boolean isStillSelected() {
        try {
            return link.equals(LitematicaLink.selected());
        } catch (IOException e) {
            return false;
        }
    }

    private String reasonToStop(ClientPlayerEntity self) {
        if (self.isSubmergedInWater()) {
            return "you are under water";
        }
        if (self.getHealth() <= stopBelow.get() * 2) {
            return "low health";
        }
        if (self.hurtTime > 0 && !(fightMobs.get() && MobGuard.hurtByMob(self))) {
            return "you took damage";
        }
        MobEntity danger = MobGuard.danger(self);
        return danger == null ? null : danger.getName().getString() + " nearby";
    }

    private void showProgress(ClientPlayerEntity self) {
        long done = plan.order.stream().filter(p -> status(p) == Placing.Status.DONE).count();
        self.sendMessage(Text.literal(plan.schematic.name() + ": " + done + " of " + plan.order.size() + " blocks"), true);
    }

    private Pace pace() {
        return new Pace(smoothness.get().intValue());
    }

    private Placing.Status status(BlockPos pos) {
        return Placing.status(world, pos, plan.at(pos));
    }

    private void work(MinecraftClient client, ClientPlayerEntity self) {
        still = self.getYaw() == lastYaw && self.getPitch() == lastPitch ? still + 1 : 0;
        lastYaw = self.getYaw();
        lastPitch = self.getPitch();
        // Stay low between two blocks too: this may be the edge of a roof.
        input = BuildWalker.SNEAK;
        if (delay > 0) {
            delay--;
            return;
        }
        if (walking) {
            BuildWalker.Result result = walker.tick(client, self, pace());
            input = walker.input();
            if (result == BuildWalker.Result.GOING) {
                return;
            }
            walking = false;
            if (result == BuildWalker.Result.FAILED && countTry(searched.getFirst())) {
                failed.addAll(searched);
            }
            input = BuildWalker.SNEAK;
        }
        if (planner != null) {
            if (planner.step(SEARCH_NANOS)) {
                List<BlockPos> path = planner.path();
                planner = null;
                List<Target> here = path == null || path.size() > 1 ? List.of() : worksFromMiddle(self, path.getFirst());
                if (!here.isEmpty()) {
                    aim(here.getFirst()); // It only has to step to the middle of the block.
                } else if (path == null && !wantedNext.isEmpty() && reclaims < MAX_TRIES && !scaffold.isEmpty()) {
                    reclaims++;
                    gather = Integer.MAX_VALUE; // With its old pillars back it may get there.
                } else if (path == null || path.size() == 1 && countTry(searched.getFirst())) {
                    failed.addAll(searched);
                } else {
                    walker.start(world, path, scaffoldItem(self));
                    walking = true;
                }
            }
            return;
        }
        if (digging != null) {
            dig(client, self);
            return;
        }
        if (target != null && !fill(client, self)) {
            return;
        }
        if (target == null && self.isOnGround()) {
            choose(self);
            if (target != null) {
                fill(client, self);
            }
        }
    }

    // ---- choosing ----

    private void choose(ClientPlayerEntity self) {
        if (waitingForBlocks && self.age % RECHECK != 0) {
            return;
        }
        for (BlockPos wrong : built) {
            // The server put something down differently, for example because of lag.
            if (!redone.contains(wrong) && !failed.contains(wrong) && status(wrong) == Placing.Status.BLOCKED) {
                goDig(self, List.of(wrong));
                return;
            }
        }
        List<Target> next = nextLayer(self);
        if (next.isEmpty()) {
            next = supports(self);
        }
        if (next.isEmpty() && (!progress || failed.isEmpty())) {
            next = water(self); // Everything dry had its second chance.
        }
        if (!next.isEmpty()) {
            waitingForBlocks = false;
            goPlace(self, next);
            return;
        }
        if (progress && !failed.isEmpty()) {
            progress = false;
            failed.clear();
            tries.clear();
            return;
        }
        if (world.getTime() <= calmAt) {
            return;
        }
        String missing = missing(self);
        if (missing != null) {
            if (!waitingForBlocks) {
                waitingForBlocks = true;
                Notifications.push("Out of blocks. Still needed: " + missing);
            }
            input = BuildWalker.SNEAK;
            return;
        }
        if (!takeBack(self)) {
            finish();
        }
    }

    /** Picks up what fell from its scaffold, or digs away more of it. Returns whether there was anything to do. */
    private boolean takeBack(ClientPlayerEntity self) {
        for (ItemEntity drop : world.getEntitiesByClass(ItemEntity.class, self.getBoundingBox().expand(PICKUP), ItemEntity::isOnGround)) {
            BlockPos at = drop.getBlockPos();
            if (scaffoldBlocks.get().containsKey(Block.getBlockFromItem(drop.getStack().getItem()))
                    && dug.stream().anyMatch(p -> p.getY() >= at.getY() && Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < 3)
                    && fetched.add(drop.getId())) {
                search(self, List.of(at), feet -> feet.getSquaredDistance(at) <= 1 ? 1 : 0);
                return true;
            }
        }
        scaffold.removeIf(p -> world.getBlockState(p).isReplaceable());
        List<BlockPos> tops = scaffold.stream().filter(p -> !failed.contains(p) && !scaffold.contains(p.up())).toList();
        if (tops.isEmpty()) {
            return false;
        }
        goDig(self, tops);
        return true;
    }

    /** What can be placed in the lowest layer that has anything to do, and right above it where that is finished. */
    private List<Target> nextLayer(ClientPlayerEntity self) {
        List<Target> found = new ArrayList<>();
        Map<Item, Boolean> have = new HashMap<>();
        for (BlockPos pos : plan.order) {
            int above = found.isEmpty() ? 0 : pos.getY() - found.getFirst().pos.getY();
            if (above > AHEAD) {
                break;
            }
            if (failed.contains(pos)) {
                continue;
            }
            Item item = Blueprint.item(plan.at(pos));
            if (have.computeIfAbsent(item, i -> BuildBag.count(self, i) > 0) && status(pos) == Placing.Status.MISSING
                    && isReady(pos) && Placing.hasSupport(world, pos) && (above == 0 || isDoneBelow(pos))) {
                found.add(new Target(pos, plan.at(pos), item));
            }
        }
        sort(self, found);
        return found;
    }

    /** Water plants come after all of the water: while it still flows, the observers of a kelp farm set off its pistons. */
    private boolean isReady(BlockPos pos) {
        return !isWet(pos) || Placing.isFull(world, pos) && world.getTime() > calmAt
                && plan.water.stream().noneMatch(p -> !failed.contains(p) && needsWater(p));
    }

    /** Whether nothing is missing below a place and around that, so that a block here is in nobody's way. */
    private boolean isDoneBelow(BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos below = pos.add(x, -1, z);
                if (plan.at(below) != null && !isWet(below) && status(below) == Placing.Status.MISSING) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Where to pour water, highest first. Only once every wall that is to hold it is there. */
    private List<Target> water(ClientPlayerEntity self) {
        List<Target> found = new ArrayList<>();
        if (BuildBag.count(self, Items.WATER_BUCKET) == 0) {
            return found;
        }
        for (BlockPos pos : plan.water) {
            if (!found.isEmpty() && found.getFirst().pos.getY() != pos.getY()) {
                break;
            }
            if (!failed.contains(pos) && needsWater(pos) && Placing.hasSupport(world, pos) && !leaks(pos)) {
                found.add(new Target(pos, WATER, Items.WATER_BUCKET));
            }
        }
        sort(self, found);
        return found;
    }

    private boolean needsWater(BlockPos pos) {
        return !Placing.isFull(world, pos) && world.getBlockState(pos).isReplaceable();
    }

    /** Whether a wall or floor around a place, or around the water below it, is still missing. */
    private boolean leaks(BlockPos pos) {
        for (BlockPos at = pos; at.equals(pos) || isWet(at); at = at.down()) {
            for (Direction side : Direction.values()) {
                BlockPos beside = at.offset(side);
                BlockState wanted = plan.at(beside);
                if (side != Direction.UP && wanted != null && !isWet(beside) && status(beside) == Placing.Status.MISSING) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether water is to be where the player would stand, or right above. */
    private boolean isInTank(BlockPos feet) {
        return isWet(feet) || isWet(feet.up()) || isWet(feet.up(2));
    }

    private boolean isWet(BlockPos pos) {
        return plan.isWater(pos);
    }

    /**
     * Places for a helping block, where nothing around a place can be clicked to get the block right: it hangs in the air,
     * or is a log that lies on its side on top of a pillar.
     */
    private List<Target> supports(ClientPlayerEntity self) {
        Item item = scaffoldItem(self);
        List<Target> found = new ArrayList<>();
        if (item == null) {
            return found;
        }
        for (BlockPos pos : plan.order) {
            if (found.size() >= AT_ONCE) {
                break;
            }
            BlockState wanted = plan.at(pos);
            ItemStack stack = new ItemStack(Blueprint.item(wanted));
            if (status(pos) != Placing.Status.MISSING || !isReady(pos) || BuildBag.count(self, stack.getItem()) == 0
                    || Placing.canWork(world, self, pos, wanted, stack)) {
                continue;
            }
            BlockPos help = support(self, pos, wanted, stack);
            if (help != null) {
                found.add(new Target(help, null, item));
            }
        }
        sort(self, found);
        return found;
    }

    /** Beside the place, or, if that hangs in the air too, one further. */
    private BlockPos support(ClientPlayerEntity self, BlockPos pos, BlockState wanted, ItemStack stack) {
        BlockPos further = null;
        for (Direction side : Direction.values()) { // Below comes first.
            BlockPos beside = pos.offset(side);
            if (!isFree(beside) || !Placing.worksOn(world, self, pos, side, wanted, stack)) {
                continue;
            }
            if (Placing.hasSupport(world, beside)) {
                return beside;
            }
            for (Direction next : Direction.values()) {
                BlockPos second = beside.offset(next);
                if (further == null && !second.equals(pos) && isFree(second) && Placing.hasSupport(world, second)) {
                    further = second;
                }
            }
        }
        return further;
    }

    private boolean isFree(BlockPos pos) {
        return plan.at(pos) == null && !failed.contains(pos) && world.getBlockState(pos).isReplaceable();
    }

    private static void sort(ClientPlayerEntity self, List<Target> targets) {
        targets.sort(Comparator.<Target>comparingInt(t -> t.pos.getY()).thenComparingDouble(t -> self.squaredDistanceTo(Vec3d.ofCenter(t.pos))));
    }

    private void goPlace(ClientPlayerEntity self, List<Target> targets) {
        boolean inTank = isInTank(self.getBlockPos());
        for (Target t : targets) {
            if (!inTank && solve(self, self.getEntityPos(), t) != null) {
                aim(t);
                return;
            }
        }
        Item block = scaffoldItem(self);
        int stock = block == null ? 0 : BuildBag.count(self, block);
        gather = stock < FEW ? Math.max(gather, ENOUGH) : gather;
        if (stock < gather && takeBack(self)) {
            return;
        }
        gather = 0;
        List<Target> near = new ArrayList<>(targets.subList(0, Math.min(AT_ONCE, targets.size())));
        near.removeIf(t -> {
            boolean hopeless = t.wanted != null && t.wanted != WATER && !Placing.canWork(world, self, t.pos, t.wanted, new ItemStack(t.item));
            if (hopeless) {
                failed.add(t.pos);
            }
            return hopeless;
        });
        if (near.isEmpty()) {
            return;
        }
        search(self, near.stream().map(Target::pos).toList(), feet -> {
            List<Target> here = worksFromMiddle(self, feet);
            // The lowest first, before the rest closes it in.
            return here.size() + (here.contains(near.getFirst()) ? 3 : 0);
        });
        wantedNext = near;
    }

    /** The blocks it was looking for a place for that can be placed from here. */
    private List<Target> worksFromMiddle(ClientPlayerEntity self, BlockPos feet) {
        List<Target> found = new ArrayList<>();
        if (isInTank(feet)) {
            return found;
        }
        Vec3d at = Vec3d.ofBottomCenter(feet);
        for (Target t : wantedNext) {
            // Also from a little beside the middle, because nobody stops exactly on it.
            if (solve(self, at, t) != null && solve(self, at.add(0.05, 0, 0.04), t) != null && solve(self, at.add(-0.05, 0, -0.04), t) != null) {
                found.add(t);
            }
        }
        return found;
    }

    private void goDig(ClientPlayerEntity self, List<BlockPos> blocks) {
        for (BlockPos block : blocks) {
            if (canDig(self, self.getBlockPos(), self.getEntityPos(), block)) {
                digging = block;
                aiming = 0;
                return;
            }
        }
        search(self, List.copyOf(blocks), feet -> (int) blocks.stream().filter(b -> canDig(self, feet, Vec3d.ofBottomCenter(feet), b)).count());
    }

    /** Whether a block can be hit from a place, and isn't the only thing between the player and a fall. */
    private boolean canDig(ClientPlayerEntity self, BlockPos feet, Vec3d at, BlockPos block) {
        return (!feet.down().equals(block) || Digging.isFloor(world, block.down()))
                && BuildWalker.canSee(world, self, at.add(0, Placing.SNEAK_EYE, 0), block);
    }

    private void search(ClientPlayerEntity self, List<BlockPos> about, ToIntFunction<BlockPos> goal) {
        searched = about;
        wantedNext = List.of();
        BlockPos feet = BlockPos.ofFloored(self.getX(), self.getY() + 0.2, self.getZ());
        Item item = scaffoldItem(self);
        // Rather from outside: a roof built from below would shut it in. But what belongs inside comes before the roof.
        boolean inside = plan.isCovered(about.getFirst());
        planner = new BuildPlanner(world, plan, feet, p -> scaffold.contains(p) && !world.getBlockState(p).isReplaceable(),
                item == null ? 0 : BuildBag.count(self, item), goal, p -> !inside && plan.isCovered(p) ? INDOORS : 0);
    }

    /** The scaffold block there are most of, without those the schematic still needs. Null if there are none. */
    private Item scaffoldItem(ClientPlayerEntity self) {
        Item best = null;
        int most = 0;
        Map<Item, Integer> needed = null;
        for (Block block : scaffoldBlocks.get().keySet()) {
            Item item = block.asItem();
            int count = BuildBag.count(self, item);
            if (count > most) {
                needed = needed == null ? needed() : needed;
                count -= needed.getOrDefault(item, 0);
                if (count > most) {
                    best = item;
                    most = count;
                }
            }
        }
        return best;
    }

    // ---- placing and digging ----

    private Placing.Aim solve(ClientPlayerEntity self, Vec3d feet, Target t) {
        return Placing.solve(world, self, feet, t.pos, t.wanted, new ItemStack(t.item));
    }

    private void aim(Target t) {
        target = t;
        aim = null;
        aiming = 0;
    }

    /** One tick of placing the target. Returns whether it is over and done with. */
    private boolean fill(MinecraftClient client, ClientPlayerEntity self) {
        Target t = target;
        boolean upright = Placing.isUpright(world, t.pos);
        input = upright ? BuildWalker.STAND : BuildWalker.SNEAK;
        boolean done = t.wanted == WATER ? !needsWater(t.pos) : t.wanted == null ? !world.getBlockState(t.pos).isReplaceable() : status(t.pos) != Placing.Status.MISSING;
        if (done) {
            progress = true;
            reclaims = 0;
            clearJob();
            return true;
        }
        if (++aiming > MAX_AIM) {
            failed.add(t.pos);
            clearJob();
            return true;
        }
        if (self.isInSneakingPose() == upright) {
            return false;
        }
        if (!bag.select(client, self, t.item)) {
            clearJob();
            return true;
        }
        if (bag.hasMoved()) {
            delay = pace().delay();
            return false;
        }
        // The server got this way of looking at the start of the tick, and the game worked out the crosshair with it.
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && Placing.hasRoom(world, self, self.getEntityPos(), t.pos, t.wanted)
                && Placing.gives(world, self, hit, self.getYaw(), self.getPitch(), t.pos, t.wanted, self.getMainHandStack())) {
            if (t.wanted != null && still < HOLD && Placing.followsHead(t.wanted, self.getMainHandStack())) {
                return false;
            }
            if (t.wanted == WATER) {
                client.interactionManager.interactItem(self, Hand.MAIN_HAND);
                calmAt = world.getTime() + CALM;
                self.swingHand(Hand.MAIN_HAND);
            } else {
                BuildWalker.place(client, self, hit);
                (t.wanted == null ? scaffold : built).add(t.pos);
            }
            aim = null; // The next slab or layer in the same place needs another spot.
            if (countTry(t.pos)) {
                failed.add(t.pos);
                clearJob();
            }
            delay = pace().delay();
            return false;
        }
        Vec3d at = self.getEntityPos();
        if (aim == null || !at.equals(aimedFrom) || still > HOLD) {
            aim = solve(self, at, t);
            aimedFrom = at;
        }
        if (aim != null) {
            pace().turn(self, aim.yaw(), aim.pitch());
        } else if (BuildWalker.away(self, self.getBlockPos()) > 0.06) {
            // It was worked out for the middle of the block.
            walker.center(self, pace(), self.getBlockPos());
            input = walker.input();
        } else {
            if (countTry(t.pos)) {
                failed.add(t.pos);
            }
            clearJob(); // The second half of a slab may need another place to stand.
        }
        return false;
    }

    private void dig(MinecraftClient client, ClientPlayerEntity self) {
        boolean gone = world.getBlockState(digging).isReplaceable();
        if (!gone && (++aiming > MAX_AIM * 2 || !walker.dig(client, self, pace(), digging))) {
            failed.add(digging);
            gone = true;
        }
        input = BuildWalker.SNEAK;
        if (gone) {
            walker.letGo(client);
            if (scaffold.remove(digging)) {
                dug.add(digging);
            } else if (built.remove(digging)) {
                redone.add(digging);
            }
            digging = null;
            delay = pace().delay();
        }
    }

    /** Whether a place had its last chance. */
    private boolean countTry(BlockPos pos) {
        // Several slabs, candles or snow layers in one place take a click each.
        return tries.merge(pos, 1, Integer::sum) > MAX_TRIES + (plan.at(pos) == null || world.getBlockState(pos).isReplaceable() ? 0 : 8);
    }

    // ---- the rest ----

    /** Blocks still to be placed, by item. */
    private Map<Item, Integer> needed() {
        Map<Item, Integer> needed = new HashMap<>();
        for (BlockPos pos : plan.order) {
            if (status(pos) == Placing.Status.MISSING) {
                needed.merge(Blueprint.item(plan.at(pos)), Placing.clicks(plan.at(pos)), Integer::sum);
            }
        }
        for (BlockPos pos : plan.water) {
            if (needsWater(pos) && !isWet(pos.up())) {
                needed.merge(Items.WATER_BUCKET, 1, Integer::sum);
            }
        }
        return needed;
    }

    /** The blocks you don't have enough of, or null if you have them all. */
    private String missing(ClientPlayerEntity self) {
        boolean endless = self.isInCreativeMode();
        List<Map.Entry<Item, Integer>> lacking = new ArrayList<>();
        needed().forEach((item, count) -> {
            int have = BuildBag.count(self, item);
            if (have < count && !(endless && have > 0)) {
                lacking.add(Map.entry(item, count - have));
            }
        });
        if (lacking.isEmpty()) {
            return null;
        }
        lacking.sort(Map.Entry.<Item, Integer>comparingByValue().reversed());
        StringBuilder text = new StringBuilder();
        for (var e : lacking.subList(0, Math.min(3, lacking.size()))) {
            text.append(text.isEmpty() ? "" : ", ").append(e.getValue()).append(' ').append(e.getKey().getName().getString());
        }
        return lacking.size() > 3 ? text + " and " + (lacking.size() - 3) + " more kinds" : text.toString();
    }

    private void finish() {
        int blocked = 0;
        int open = 0;
        for (BlockPos pos : plan.order) {
            switch (status(pos)) {
                case BLOCKED -> blocked++;
                case MISSING -> open++;
                default -> {
                }
            }
        }
        open += (int) plan.water.stream().filter(this::needsWater).count();
        StringBuilder text = new StringBuilder(open + blocked == 0 ? plan.schematic.name() + " is built" : plan.schematic.name() + " is built as far as possible");
        if (open > 0) {
            text.append(", ").append(open).append(" out of reach");
        }
        if (blocked > 0) {
            text.append(", ").append(blocked).append(" blocked by other blocks");
        }
        if (plan.leftOut > 0) {
            text.append(", ").append(plan.leftOut).append(" left to you (lava, potted plants and the like)");
        }
        if (!scaffold.isEmpty()) {
            text.append(", ").append(scaffold.size()).append(scaffold.size() == 1 ? " scaffold block left" : " scaffold blocks left");
        }
        stop(text.toString());
    }

    private void clearJob() {
        target = null;
        digging = null;
        aim = null;
        planner = null;
        walking = false;
    }

    private void stop(String message) {
        Notifications.push(message);
        setEnabled(false);
    }

    private void release() {
        input = null;
        walker.letGo(MinecraftClient.getInstance());
    }
}
