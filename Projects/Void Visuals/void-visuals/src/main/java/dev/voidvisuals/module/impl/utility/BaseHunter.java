package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.mine.CaveRule;
import dev.voidvisuals.mine.MinePlanner;
import dev.voidvisuals.mine.MobGuard;
import dev.voidvisuals.mine.PathDigger;
import dev.voidvisuals.mine.PickaxeCare;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.util.LogOut;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Digs a long tunnel the way you face until something in the loaded chunks may be a base. Then it flies Freecam
 * there for a picture, and logs out if the built-in AI is sure enough that it is one of the wanted types and wasn't
 * griefed. It goes around caves, mends its pickaxe, fights mobs that come close and logs out at low health.
 *
 * <p>Off by default: it plays by itself and finds bases through terrain, which many servers ban.
 */
public final class BaseHunter extends Module {
    private static final String LEFT = "Base Hunter logged out";
    private static final int SEARCH_PER_TICK = 1500;
    /** Blocks planned ahead at a time, and how far around that a detour may lead. */
    private static final int LEG = 12;
    private static final int MAX_SIDEWAYS = 20;
    private static final int MAX_BACK = 6;
    private static final int MAX_CLIMB = 10;
    private static final int CHECK_TICKS = 20;
    /** Places with this much of the certainty get a look too: more of them may load meanwhile. */
    private static final double LOOK_SHARE = 0.5;
    /** How sure the AI must be, in percent, that a base was griefed. */
    private static final int GRIEFED = 50;
    /** Times in a row it may get stuck on the way before it stops. */
    private static final int MAX_STUCK = 6;

    private final NumberSetting logOutBelow = addSetting(new NumberSetting("Log Out Below",
            "Leaves the server when your health drops below this", 7, 1, 9.5, 0.5).suffix(" hearts"));
    private final BooleanSetting logOutAtBase = addSetting(new BooleanSetting("Log Out at Base",
            "Leaves the server when a base is found and shows where it is. Off: only stops", true));
    private final BooleanSetting smp = addSetting(new BooleanSetting("SMP Bases",
            "Looks for bases to live in, with chests, beds, work blocks and often villagers", true));
    private final BooleanSetting media = addSetting(new BooleanSetting("Media Bases",
            "Looks for gambling and media bases: droppers, lamps and redstone, or lots of glass, concrete and quartz", true));
    private final BooleanSetting farms = addSetting(new BooleanSetting("Farms",
            "Looks for automated farms: hoppers with redstone, or many spawners", true));
    private final BooleanSetting stashes = addSetting(new BooleanSetting("Stashes",
            "Looks for lots of chests or shulker boxes with little else", true));
    private final BooleanSetting skipGriefed = addSetting(new BooleanSetting("Skip Griefed",
            "Digs on when a base looks blown up, broken, burnt or flooded with lava", true));
    private final NumberSetting certainty = addSetting(new NumberSetting("AI Certainty",
            "How sure the built-in AI must be that a place is a base of a type you picked. Lower: more finds, but also a mansion or an old camp now and then",
            80, 50, 99, 1).suffix("%"));
    private final NumberSetting marks = addSetting(new NumberSetting("Chunk Marks",
            "Takes a closer look at this many Sus and Prime Chunk Finder marks close together. Works with those modules off too", 2, 1, 10, 1));
    private final NumberSetting storage = addSetting(new NumberSetting("Storage",
            "Also takes a closer look at this many chests, barrels, shulker boxes, ender chests and hoppers close together", 10, 1, 64, 1));
    private final NumberSetting ignore = addSetting(new NumberSetting("Ignore Near Start",
            "Skips bases this close to where you turned it on, such as your own", 96, 0, 512, 16).suffix(" blocks"));
    private final BooleanSetting avoidCaves = addSetting(new BooleanSetting("Avoid Caves",
            "Goes around caves, mineshafts, water and lava", true));
    private final BooleanSetting mend = addSetting(new BooleanSetting("Mend Pickaxe",
            "Throws bottles o' enchanting to repair a worn pickaxe with Mending", true));
    private final NumberSetting mendBelow = addSetting(new NumberSetting("Mend Below",
            "Durability at which it starts mending", 20, 5, 90, 5).suffix("%").visibleWhen(mend::get));
    private final BooleanSetting fightMobs = addSetting(new BooleanSetting("Fight Mobs",
            "Fights mobs that come close and backs away from creepers", true));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Base Hunter on or off", KeybindSetting.UNBOUND));

    private final MobGuard guard = new MobGuard();
    private final PathDigger digger = new PathDigger();
    private final PickaxeCare pickaxe = new PickaxeCare();
    private final BaseInspector inspector = new BaseInspector();
    private BaseDetector detector;
    private ClientWorld world;
    private PlayerInput input;
    /** The hunt is over, and only the health check still runs. */
    private boolean onlyWatching;
    private int untilCheck;
    private BlockPos start;

    /** The way you faced, and the way of the current leg, which is to the side while something is in the way. */
    private Direction ahead;
    private Direction heading;
    private boolean left;
    private boolean triedOtherSide;
    private int stuck;
    private CaveRule caves;
    private MinePlanner planner;
    private boolean moving;

    public BaseHunter() {
        super("Base Hunter", "Tunnels through the ground until it finds a base, then logs out (many servers ban this)", Category.UTILITY, false);
    }

    @Override
    protected void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        world = client.world;
        onlyWatching = false;
        untilCheck = CHECK_TICKS;
        left = false;
        triedOtherSide = false;
        stuck = 0;
        guard.reset();
        pickaxe.reset();
        detector = new BaseDetector(wanted(), finders());
        clearLeg();
        if (client.player == null) {
            return; // Was on in the saved settings: the first tick turns it off.
        }
        start = client.player.getBlockPos();
        ahead = client.player.getHorizontalFacing();
        heading = ahead;
        caves = new CaveRule(world);
        if (Modules.AUTO_MINER.isEnabled()) {
            Modules.AUTO_MINER.setEnabled(false);
        }
        if (Modules.SCHEMATIC_BUILDER.isEnabled()) {
            Modules.SCHEMATIC_BUILDER.setEnabled(false);
        }
        Notifications.push("Base Hunter: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        MinecraftClient client = MinecraftClient.getInstance();
        release(client);
        clearLeg();
        inspector.cancel();
        if (client.player != null && client.world == world && pickaxe.usesOffhand()) {
            pickaxe.stop(client, client.player);
        }
        pickaxe.reset();
        for (ChunkFinder finder : finders()) {
            if (!finder.isEnabled()) {
                finder.clear();
            }
        }
        caves = null;
        world = null;
    }

    public PlayerInput input() {
        return isEnabled() ? input : null;
    }

    /** Whether bottles are in the offhand right now, so Auto Totem waits. */
    public boolean usesOffhand() {
        return isEnabled() && pickaxe.usesOffhand();
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || start == null || client.world != world || self.isDead()) {
            stop("Base Hunter stopped");
            return;
        }
        // These come before anything that pauses it, such as an open menu.
        if (self.getHealth() < logOutBelow.get() * 2) {
            leave(client, LEFT, String.format(Locale.ROOT, "%.1f hearts left at %s", self.getHealth() / 2, self.getBlockPos().toShortString()));
            return;
        }
        if (onlyWatching) {
            return;
        }
        MobEntity danger = MobGuard.danger(self);
        if (danger != null) {
            leave(client, LEFT, danger.getName().getString() + " nearby at " + self.getBlockPos().toShortString());
            return;
        }
        for (ChunkFinder finder : finders()) {
            if (!finder.isEnabled()) {
                finder.scan();
            }
        }
        if (inspector.isFlying() && fightMobs.get() && guard.isThreatened(self)) {
            inspector.cancel(); // Fight first. The place is still there afterwards.
        }
        if (inspector.isBusy()) {
            release(client);
            if (inspector.tick(client)) {
                judge(client);
            }
            return;
        }
        if (client.currentScreen != null || Freecam.active || self.isSpectator() || Modules.ATTACK_AURA.input() != null) {
            release(client);
            return;
        }
        if (fightMobs.get()) {
            PlayerInput fight = guard.tick(client, self);
            if (fight != null) {
                digger.letGo(client);
                input = fight;
                return;
            }
        }
        input = PathDigger.STAND;
        if (lookForBase(client, self)) {
            digger.letGo(client);
            return;
        }
        PickaxeCare.Result tool = pickaxe.tick(client, self, mend.get() ? mendBelow.get().floatValue() / 100 : 0);
        if (tool == PickaxeCare.Result.NONE) {
            finish("no pickaxe left to dig with");
        } else if (tool == PickaxeCare.Result.BUSY) {
            digger.letGo(client);
        } else {
            tunnel(client, self);
        }
    }

    private static ChunkFinder[] finders() {
        return new ChunkFinder[]{Modules.SUS_CHUNK_FINDER, Modules.PRIME_CHUNK_FINDER};
    }

    /** Starts a closer look if something new may be a base. */
    /** The picked types of base, or all of them if none is picked. */
    private Set<BaseDetector.BaseType> wanted() {
        Set<BaseDetector.BaseType> types = EnumSet.noneOf(BaseDetector.BaseType.class);
        Map.of(BaseDetector.BaseType.SMP, smp, BaseDetector.BaseType.MEDIA, media, BaseDetector.BaseType.FARM, farms,
                BaseDetector.BaseType.STASH, stashes).forEach((type, setting) -> {
                    if (setting.get()) {
                        types.add(type);
                    }
                });
        return types.isEmpty() ? EnumSet.allOf(BaseDetector.BaseType.class) : types;
    }

    @Override
    protected void onSettingChanged(Setting<?> setting) {
        if (isEnabled() && detector != null && List.of(smp, media, farms, stashes).contains(setting)) {
            detector = new BaseDetector(wanted(), finders());
        }
    }

    private boolean lookForBase(MinecraftClient client, ClientPlayerEntity self) {
        if (--untilCheck > 0) {
            return false;
        }
        untilCheck = CHECK_TICKS;
        BaseDetector.Place place = detector.find(world, start, ignore.get().intValue(), marks.get().intValue(), storage.get().intValue(),
                (int) (certainty.get() * LOOK_SHARE));
        if (place == null) {
            return false;
        }
        inspector.start(client, self, place);
        return true;
    }

    /** After the look: leaves if it is a good base, else digs on. */
    private void judge(MinecraftClient client) {
        BaseDetector.Place place = detector.again(world, inspector.place(), start, ignore.get().intValue());
        String picture = inspector.picture();
        inspector.cancel();
        BlockPos at = place.middle();
        String where = at.getX() + " " + at.getY() + " " + at.getZ();
        if (place.sure() < certainty.get()) {
            detector.turnDown(place);
            Notifications.push("Base Hunter: only " + place.sure() + "% sure of a base at " + where + ", digging on");
            VoidVisuals.LOGGER.info("Base Hunter turned down {} ({}% sure): {}", where, place.sure(), place.contents());
            return;
        }
        int griefed = skipGriefed.get() ? GriefCheck.griefed(world, place) : 0;
        if (griefed >= GRIEFED) {
            detector.turnDown(place);
            Notifications.push("Base Hunter: the base at " + where + " looks griefed, digging on");
            VoidVisuals.LOGGER.info("Base Hunter skipped {}, {}% sure it was griefed: {}, {}", where, griefed, place.type(), place.contents());
            return;
        }
        VoidVisuals.LOGGER.info("Base Hunter found {} at {} ({}% sure, {}% griefed): {}", place.type(), where, place.sure(), griefed, place.contents());
        if (!logOutAtBase.get()) {
            finish("found base at " + where + ": " + place.type());
            return;
        }
        StringBuilder text = new StringBuilder(place.type() + " at " + where + ", AI is " + place.sure() + "% sure\n" + place.contents());
        if (picture != null) {
            text.append("\nPicture: screenshots/").append(picture);
        }
        leave(client, "Found base", text.toString());
    }

    private void tunnel(MinecraftClient client, ClientPlayerEntity self) {
        if (moving) {
            PathDigger.Result result = digger.follow(client, self);
            input = digger.input();
            if (result == PathDigger.Result.GOING) {
                return;
            }
            digger.letGo(client);
            clearLeg();
            if (result == PathDigger.Result.ARRIVED) {
                stuck = 0;
                // After a leg to the side, try straight on again.
                heading = ahead;
            } else if (result == PathDigger.Result.STUCK) {
                if (++stuck >= MAX_STUCK) {
                    finish("stuck");
                } else {
                    turn();
                }
            }
            return;
        }
        digger.letGo(client);
        if (planner == null) {
            if (self.isOnGround() || self.isTouchingWater()) {
                plan(self);
            }
            return;
        }
        if (!planner.step(SEARCH_PER_TICK)) {
            return;
        }
        List<BlockPos> path = planner.path();
        planner = null;
        if (path == null) {
            turn();
            return;
        }
        if (heading == ahead) {
            triedOtherSide = false;
        }
        caves.open(path);
        digger.start(world, path);
        moving = true;
    }

    private void plan(ClientPlayerEntity self) {
        BlockPos from = BlockPos.ofFloored(self.getX(), self.getY() + 0.2, self.getZ());
        BlockPos goal = from.offset(heading, LEG).withY(start.getY());
        if (!world.getChunkManager().isChunkLoaded(goal.getX() >> 4, goal.getZ() >> 4)) {
            return; // Wait for the server to send it.
        }
        planner = new MinePlanner(world, self, from, goal, pos -> along(from, pos) >= LEG, (a, b) -> {
            int along = along(from, b);
            int sideways = Math.abs(heading.getAxis() == Direction.Axis.X ? b.getZ() - from.getZ() : b.getX() - from.getX());
            if (along < -MAX_BACK || sideways > MAX_SIDEWAYS || height(b) > MAX_CLIMB && height(b) >= height(a)) {
                return Double.POSITIVE_INFINITY;
            }
            return avoidCaves.get() ? caves.cost(a, b) : 0;
        });
    }

    private int along(BlockPos from, BlockPos to) {
        return (to.getX() - from.getX()) * heading.getOffsetX() + (to.getZ() - from.getZ()) * heading.getOffsetZ();
    }

    /** Blocks above or below the level the tunnel started at. */
    private int height(BlockPos pos) {
        return Math.abs(pos.getY() - start.getY());
    }

    /** Straight on is blocked: go sideways for a leg. If that is blocked too, try the other side once. */
    private void turn() {
        if (heading != ahead) {
            if (triedOtherSide) {
                finish("no way on from here");
                return;
            }
            triedOtherSide = true;
            left = !left;
        }
        heading = left ? ahead.rotateYCounterclockwise() : ahead.rotateYClockwise();
    }

    private void clearLeg() {
        planner = null;
        moving = false;
    }

    private void leave(MinecraftClient client, String title, String reason) {
        setEnabled(false);
        LogOut.leave(client, title, reason);
    }

    /** Ends the hunt but stays on to watch your health. */
    private void finish(String reason) {
        release(MinecraftClient.getInstance());
        clearLeg();
        onlyWatching = true;
        Notifications.push("Base Hunter stopped: " + reason + ". Still watching your health");
        VoidVisuals.LOGGER.info("Base Hunter stopped: {}", reason);
    }

    private void stop(String message) {
        Notifications.push(message);
        setEnabled(false);
    }

    private void release(MinecraftClient client) {
        input = null;
        digger.letGo(client);
    }
}
