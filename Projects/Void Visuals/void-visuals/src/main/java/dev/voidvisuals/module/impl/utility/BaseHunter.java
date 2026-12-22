package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.ai.BaseAi;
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
import dev.voidvisuals.util.LogOut;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.List;
import java.util.Locale;

/**
 * Digs a long tunnel the way you face until something in the loaded chunks may be a base. Then it flies Freecam
 * there, judges the place by its blocks and, with an API key, by a picture, and logs out if it is a good one. It goes
 * around caves, mends its pickaxe, fights mobs that come close and logs out at low health.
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
    /** With the AI deciding, places rated this much of a good base get a look too. */
    private static final double AI_SHARE = 0.6;
    /** Times in a row it may get stuck on the way before it stops. */
    private static final int MAX_STUCK = 6;

    private final NumberSetting logOutBelow = addSetting(new NumberSetting("Log Out Below",
            "Leaves the server when your health drops below this", 7, 1, 9.5, 0.5).suffix(" hearts"));
    private final BooleanSetting logOutAtBase = addSetting(new BooleanSetting("Log Out at Base",
            "Leaves the server when a base is found and shows where it is. Off: only stops", true));
    private final NumberSetting goodRating = addSetting(new NumberSetting("Good Base",
            "How high it must rate a place, out of 100. Villages and other structures stay under about 25", 50, 25, 100, 5));
    private final BooleanSetting askAi = addSetting(new BooleanSetting("AI Check",
            "Lets Claude look at a picture of the place and decide. Needs your own API key in config/voidvisuals/claude-key.txt; each look costs a little",
            true));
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
        detector = new BaseDetector(finders());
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
        Notifications.push("Base Hunter: anti-cheats may flag you for this");
        if (askAi.get() && !BaseAi.hasKey()) {
            Notifications.push("Base Hunter: no API key for AI Check, using its own rating");
        }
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
            BaseInspector.Result result = inspector.tick(client);
            if (result != null) {
                judged(client, result);
                return;
            }
            if (inspector.isFlying()) {
                release(client);
                return;
            }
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
        if (inspector.isBusy() || lookForBase(client, self)) {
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
    private boolean lookForBase(MinecraftClient client, ClientPlayerEntity self) {
        if (--untilCheck > 0) {
            return false;
        }
        untilCheck = CHECK_TICKS;
        boolean ai = askAi.get() && BaseAi.hasKey();
        int good = goodRating.get().intValue();
        BaseDetector.Place place = detector.find(world, start, ignore.get().intValue(), marks.get().intValue(), storage.get().intValue(),
                ai ? (int) (good * AI_SHARE) : good);
        if (place == null) {
            return false;
        }
        inspector.start(client, self, place, good, ai);
        return true;
    }

    private void judged(MinecraftClient client, BaseInspector.Result result) {
        BaseDetector.Place place = inspector.place();
        String picture = inspector.picture();
        inspector.cancel();
        BlockPos at = place.middle();
        String where = at.getX() + " " + at.getY() + " " + at.getZ();
        if (!result.good()) {
            detector.turnDown(place);
            Notifications.push("Base Hunter: not a good base at " + where + ", digging on");
            VoidVisuals.LOGGER.info("Base Hunter turned down {} (rated {}): {}", where, place.rating(), result.text());
            return;
        }
        if (!logOutAtBase.get()) {
            finish("found base at " + where);
            return;
        }
        StringBuilder text = new StringBuilder("At " + where + ", rated " + place.rating() + "/100\n" + place.contents());
        if (result.text() != null) {
            text.append("\nAI: ").append(result.text());
        }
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
