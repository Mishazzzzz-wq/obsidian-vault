package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.compat.FreecamMod;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.setting.TextSetting;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

/**
 * Freecam: the view detaches and flies on its own while your real player stands still. The camera
 * is a client-only entity that is never added to the world or sent to the server, and every input
 * that would move or act with your real player is held back while it is on (see the freecam
 * mixins). Two instances exist: {@code Freecam} stops at blocks (always in multiplayer), and
 * {@code Noclip Freecam} passes through blocks and walls like spectator mode. Only one is on at a time.
 * Both are client-side only: the real player never moves and nothing is sent to the server.
 *
 * <p>{@code Freecam} can instead run the Freecam mod when it is installed (Engine = Freecam Mod, the
 * default). The module then only mirrors that mod's on/off state, binds its toggle key to this
 * module's Toggle Key, and opens its settings; the mod moves the camera itself (see {@link FreecamMod}).
 */
public final class Freecam extends Module {
    /** Cheap gate read by the mixins: true while either freecam is on. */
    public static volatile boolean active;
    /** The freecam that is on right now (null when none is). */
    private static Freecam current;

    private static final String ENGINE_MOD = "Freecam Mod";
    private static final String ENGINE_VOID = "Void";

    private final boolean noclip;
    private final ModeSetting engine = addSetting(new ModeSetting("Engine",
            "Freecam Mod: the installed Freecam mod by hashalite (its own settings). Void: the built-in camera",
            // Always defaults to the mod; usesMod() falls back to Void without saving that choice.
            ENGINE_MOD, List.of(ENGINE_MOD, ENGINE_VOID))
            .visibleWhen(() -> !isNoclip() && FreecamMod.AVAILABLE));
    private final ActionSetting modSettings = addSetting(new ActionSetting("Freecam Mod Settings",
            "Speed, collision, visuals, tripods and keys of the Freecam mod", "Open",
            () -> FreecamMod.openSettings(MinecraftClient.getInstance().currentScreen)).visibleWhen(this::usesMod));
    public final KeybindSetting toggleKey;
    private final NumberSetting speed = addSetting(new NumberSetting("Horizontal Speed", "Flying speed; scroll while flying to change it",
            1.0, 0.1, 5.0, 0.05).suffix(" b/t").visibleWhen(() -> !usesMod()));
    private final NumberSetting vertical = addSetting(new NumberSetting("Vertical Speed", "Up (jump) and down (sneak) speed",
            0.8, 0.1, 5.0, 0.05).suffix(" b/t").visibleWhen(() -> !usesMod()));
    private final BooleanSetting smooth = addSetting(new BooleanSetting("Smooth Acceleration", "Ease into and out of movement", true)
            .visibleWhen(() -> !usesMod()));
    private final BooleanSetting collide = addSetting(new BooleanSetting("Collide In Singleplayer",
            "Stop at blocks in singleplayer (always on in multiplayer)", false).visibleWhen(() -> !isNoclip() && !usesMod()));
    private final BooleanSetting showBody = addSetting(new BooleanSetting("Show Own Body", "Draw your real player where it stands", true)
            .visibleWhen(() -> !usesMod()));
    private final BooleanSetting hideHand = addSetting(new BooleanSetting("Hide Hand", "No first-person hand while flying", true)
            .visibleWhen(() -> !usesMod()));
    private final BooleanSetting hideHud = addSetting(new BooleanSetting("Hide HUD", "Hide the HUD while flying", false)
            .visibleWhen(() -> !usesMod()));
    private final BooleanSetting toast = addSetting(new BooleanSetting("Toast", "Show “Freecam ON/OFF”", true)
            .visibleWhen(() -> !usesMod()));
    public final KeybindSetting returnKey = addSetting(new KeybindSetting("Return Key", "Bring the camera back to your player",
            KeybindSetting.UNBOUND).visibleWhen(() -> !usesMod()));
    public final KeybindSetting[] tripodKeys = {
            addSetting(new KeybindSetting("Tripod 1 Key", "Jump to tripod 1 (hold Shift to save it here)", KeybindSetting.UNBOUND)
                    .visibleWhen(() -> !usesMod())),
            addSetting(new KeybindSetting("Tripod 2 Key", "Jump to tripod 2 (hold Shift to save it here)", KeybindSetting.UNBOUND)
                    .visibleWhen(() -> !usesMod())),
            addSetting(new KeybindSetting("Tripod 3 Key", "Jump to tripod 3 (hold Shift to save it here)", KeybindSetting.UNBOUND)
                    .visibleWhen(() -> !usesMod()))};
    private final TextSetting[] tripods = {
            addSetting(new TextSetting("Tripod 1", "Saved camera spot", "", 200).visibleWhen(() -> false)),
            addSetting(new TextSetting("Tripod 2", "Saved camera spot", "", 200).visibleWhen(() -> false)),
            addSetting(new TextSetting("Tripod 3", "Saved camera spot", "", 200).visibleWhen(() -> false))};
    private final ActionSetting tripodActions = addSetting(new ActionSetting("Tripods",
            "Save the current camera spot, or jump to a saved one (frozen until you move)",
            List.of("Save 1", "Save 2", "Save 3", "Go to 1", "Go to 2", "Go to 3"), "Run", i -> {
        if (i < 3) {
            saveTripod(i);
        } else {
            loadTripod(i - 3);
        }
    }).visibleWhen(() -> !usesMod()));

    private MarkerEntity camera;
    private Entity previousCamera;
    private World world;
    private boolean previousHudHidden;
    private double vx;
    private double vy;
    private double vz;
    private boolean frozen;
    private double scrollScale = 1.0;
    /** True while this module is on because the Freecam mod's camera is on. */
    private boolean viaMod;
    /** Set while mirroring the Freecam mod's state, so on/off doesn't toggle the mod back. */
    private boolean syncing;
    /** The key last given to the Freecam mod's toggle binding (MIN_VALUE until the first sync). */
    private int syncedKey = Integer.MIN_VALUE;

    /**
     * @param noclip true for Noclip Freecam (passes through blocks, off by default, its own key);
     *               false for the regular freecam that stops at blocks.
     */
    public Freecam(boolean noclip) {
        super(noclip ? "Noclip Freecam" : "Freecam",
                noclip ? "Fly the camera through blocks and walls, like spectator (F6)"
                        : "Fly the camera while your player stays put (F4); uses the Freecam mod if installed", Category.UTILITY);
        this.noclip = noclip;
        this.toggleKey = addSetting(new KeybindSetting("Toggle Key", noclip ? "Turns Noclip Freecam on or off"
                : "Turns Freecam on or off (also the Freecam mod's toggle key)", noclip ? GLFW.GLFW_KEY_F6 : GLFW.GLFW_KEY_F4));
        if (!noclip) {
            ClientTickEvents.END_CLIENT_TICK.register(client -> syncWithMod());
        }
    }

    public boolean isNoclip() {
        return noclip;
    }

    /** True when this is the regular Freecam and it runs the bundled Freecam mod. */
    public boolean usesMod() {
        return !noclip && FreecamMod.AVAILABLE && ENGINE_MOD.equals(engine.get());
    }

    /** True while any freecam is on: Void's own (either kind) or the Freecam mod's. */
    public static boolean anyActive() {
        return active || FreecamMod.isEnabled();
    }

    @Override
    protected void onSettingChanged(Setting<?> setting) {
        if (setting == engine && isEnabled()) {
            // Switching engines while flying: land the running camera first.
            setEnabled(false);
        }
    }

    /**
     * Every client tick (regular Freecam only): gives the Freecam mod's toggle binding this module's
     * key in Freecam Mod engine and no key otherwise, and mirrors the mod's on/off state, since its
     * own key, death, dimension changes and disconnects turn it on and off without this module.
     */
    private void syncWithMod() {
        if (!FreecamMod.AVAILABLE) {
            return;
        }
        boolean mod = usesMod();
        int want = mod ? toggleKey.get() : KeybindSetting.UNBOUND;
        if (want != syncedKey) {
            FreecamMod.setToggleKey(want);
            syncedKey = want;
        }
        boolean on = FreecamMod.isEnabled();
        if (!mod) {
            if (on) {
                // Shouldn't happen (its key is unbound in Void engine), but never run two freecams.
                dev.voidvisuals.VoidVisuals.LOGGER.info("Freecam mod turned on while Engine is Void; turning it off");
                FreecamMod.toggle();
            }
            return;
        }
        if (on != (isEnabled() && viaMod)) {
            syncing = true;
            try {
                setEnabled(on);
            } finally {
                syncing = false;
            }
        }
    }

    /** The freecam that is on right now, or null. */
    public static Freecam get() {
        return current;
    }

    /** True while Noclip Freecam is on (vanilla's spectator-in-a-wall culling rule then applies). */
    public static boolean noclipActive() {
        Freecam c = current;
        return active && c != null && c.noclip;
    }

    public static boolean hideHand() {
        Freecam c = current;
        return active && c != null && c.hideHand.get();
    }

    public static boolean hideBody() {
        Freecam c = current;
        return active && c != null && !c.showBody.get();
    }

    private static boolean multiplayer(MinecraftClient mc) {
        return !mc.isInSingleplayer();
    }

    // ------------------------------------------------------------------ on / off

    @Override
    protected void onEnable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (usesMod()) {
            enableMod(mc);
            return;
        }
        if (player == null || mc.world == null || !player.isAlive()) {
            // Never left on across restarts or without a world.
            setEnabled(false);
            return;
        }
        if (noclip && Modules.FREECAM.viaMod) {
            // The Freecam mod's camera lands first, so the noclip camera starts from the player.
            Modules.FREECAM.setEnabled(false);
        }
        if (current != null && current != this) {
            // Only one freecam at a time: the other one hands the camera back first.
            current.setEnabled(false);
        }
        world = mc.world;
        camera = new MarkerEntity(EntityType.MARKER, mc.world);
        Vec3d eye = player.getEyePos();
        camera.setPos(eye.x, eye.y, eye.z);
        camera.setYaw(player.getYaw());
        camera.setPitch(player.getPitch());
        syncLast();
        vx = vy = vz = 0;
        frozen = false;
        scrollScale = 1.0;
        previousCamera = mc.getCameraEntity();
        mc.setCameraEntity(camera);
        previousHudHidden = mc.options.hudHidden;
        if (hideHud.get()) {
            mc.options.hudHidden = true;
        }
        player.input.playerInput = net.minecraft.util.PlayerInput.DEFAULT;
        current = this;
        active = true;
        if (toast.get()) {
            Notifications.push(name() + " ON");
        }
    }

    /** Freecam Mod engine: turns the mod's camera on (unless it already is) and Noclip Freecam off. */
    private void enableMod(MinecraftClient mc) {
        viaMod = true;
        if (Modules.NOCLIP_FREECAM.isEnabled()) {
            Modules.NOCLIP_FREECAM.setEnabled(false);
            Entity modCamera = FreecamMod.camera();
            if (syncing && modCamera != null) {
                // The mod's own key turned it on: Noclip Freecam just handed the view back to the player.
                mc.setCameraEntity(modCamera);
            }
        }
        if (!syncing && !FreecamMod.isEnabled()) {
            FreecamMod.toggle();
            if (!FreecamMod.isEnabled()) {
                // The mod refused (no world, or the server restricts it): stay off.
                syncing = true;
                try {
                    setEnabled(false);
                } finally {
                    syncing = false;
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        if (viaMod) {
            viaMod = false;
            if (!syncing && FreecamMod.isEnabled()) {
                FreecamMod.toggle();
            }
            return;
        }
        if (current != this) {
            // Not the active freecam (e.g. turned off while the other one runs): nothing to restore.
            camera = null;
            return;
        }
        boolean was = active;
        active = false;
        current = null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (camera != null) {
            Entity back = previousCamera != null && previousCamera.isAlive() && previousCamera.getEntityWorld() == mc.world
                    ? previousCamera : mc.player;
            if (back != null) {
                mc.setCameraEntity(back);
            }
            mc.options.hudHidden = previousHudHidden;
        }
        camera = null;
        previousCamera = null;
        world = null;
        if (was && toast.get()) {
            Notifications.push(name() + " OFF");
        }
    }

    // ------------------------------------------------------------------ keys

    /** Keys while freecam is on (toggle key is handled globally). */
    public void key(int key) {
        if (!active || current != this) {
            return;
        }
        if (key == returnKey.get() && returnKey.isBound()) {
            ClientPlayerEntity p = MinecraftClient.getInstance().player;
            if (p != null) {
                Vec3d eye = p.getEyePos();
                camera.setPos(eye.x, eye.y, eye.z);
                camera.setYaw(p.getYaw());
                camera.setPitch(p.getPitch());
                syncLast();
                frozen = false;
            }
            return;
        }
        for (int i = 0; i < 3; i++) {
            if (tripodKeys[i].isBound() && key == tripodKeys[i].get()) {
                long w = MinecraftClient.getInstance().getWindow().getHandle();
                boolean shift = GLFW.glfwGetKey(w, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                        || GLFW.glfwGetKey(w, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
                if (shift) {
                    saveTripod(i);
                } else {
                    loadTripod(i);
                }
            }
        }
    }

    private void saveTripod(int i) {
        if (!active || current != this) {
            Notifications.push("Turn " + name() + " on to save a tripod");
            return;
        }
        String dim = world.getRegistryKey().getValue().toString();
        tripods[i].set(String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.2f,%.2f,%s", camera.getX(), camera.getY(), camera.getZ(),
                camera.getYaw(), camera.getPitch(), dim));
        Notifications.push("Tripod " + (i + 1) + " saved");
    }

    private void loadTripod(int i) {
        String s = tripods[i].get();
        if (s.isEmpty()) {
            Notifications.push("Tripod " + (i + 1) + " is empty");
            return;
        }
        if (!active || current != this) {
            setEnabled(true);
            if (!active || current != this) {
                return;
            }
        }
        try {
            String[] p = s.split(",");
            if (p.length > 5 && !p[5].equals(world.getRegistryKey().getValue().toString())) {
                Notifications.push("Tripod " + (i + 1) + " is in another dimension");
                return;
            }
            double x = Double.parseDouble(p[0]);
            double y = Double.parseDouble(p[1]);
            double z = Double.parseDouble(p[2]);
            if (mustCollide() && !world.isSpaceEmpty(box(x, y, z))) {
                Notifications.push("Tripod " + (i + 1) + " is inside a block");
                return;
            }
            camera.setPos(x, y, z);
            camera.setYaw(Float.parseFloat(p[3]));
            camera.setPitch(Float.parseFloat(p[4]));
            syncLast();
            vx = vy = vz = 0;
            frozen = true;
            Notifications.push("Tripod " + (i + 1) + " · move to leave it");
        } catch (RuntimeException e) {
            Notifications.push("Tripod " + (i + 1) + " could not be read");
        }
    }

    /** Scroll while flying changes the speed. */
    public void scroll(double amount) {
        scrollScale = MathHelper.clamp(scrollScale * (amount > 0 ? 1.15 : 1 / 1.15), 0.1, 10.0);
        Notifications.push(String.format(Locale.ROOT, "Freecam speed %.2fx", scrollScale));
    }

    /** Mouse look goes to the camera instead of the player. */
    public void look(double dx, double dy) {
        if (camera != null) {
            camera.changeLookDirection(dx, dy);
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (!active || current != this) {
            return;
        }
        // Auto-off on death, dimension change or disconnect.
        if (player == null || mc.world == null || mc.world != world || !player.isAlive() || player.isDead()) {
            setEnabled(false);
            return;
        }
        if (mc.getCameraEntity() != camera) {
            mc.setCameraEntity(camera);
        }
        if (hideHud.get()) {
            mc.options.hudHidden = true;
        }
        syncLast();

        boolean typing = mc.currentScreen != null;
        float fwd = 0;
        float side = 0;
        float up = 0;
        if (!typing) {
            if (mc.options.forwardKey.isPressed()) fwd += 1;
            if (mc.options.backKey.isPressed()) fwd -= 1;
            if (mc.options.leftKey.isPressed()) side += 1;
            if (mc.options.rightKey.isPressed()) side -= 1;
            if (mc.options.jumpKey.isPressed()) up += 1;
            if (mc.options.sneakKey.isPressed()) up -= 1;
        }
        if (frozen) {
            if (fwd == 0 && side == 0 && up == 0) {
                return;
            }
            frozen = false;
        }
        double sprint = !typing && mc.options.sprintKey.isPressed() ? 2.0 : 1.0;
        double h = speed.get() * scrollScale * sprint;
        double v = vertical.get() * scrollScale * sprint;
        double yaw = Math.toRadians(camera.getYaw());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double len = Math.sqrt(fwd * fwd + side * side);
        double nf = len > 0 ? fwd / len : 0;
        double ns = len > 0 ? side / len : 0;
        double tx = (-sin * nf + cos * ns) * h;
        double tz = (cos * nf + sin * ns) * h;
        double ty = up * v;
        if (smooth.get()) {
            double k = 0.35;
            vx += (tx - vx) * k;
            vy += (ty - vy) * k;
            vz += (tz - vz) * k;
            if (Math.abs(vx) < 1e-3) vx = 0;
            if (Math.abs(vy) < 1e-3) vy = 0;
            if (Math.abs(vz) < 1e-3) vz = 0;
        } else {
            vx = tx;
            vy = ty;
            vz = tz;
        }
        move(vx, vy, vz);
    }

    private boolean mustCollide() {
        return !noclip && (multiplayer(MinecraftClient.getInstance()) || collide.get());
    }

    private static Box box(double x, double y, double z) {
        return new Box(x - 0.2, y - 0.2, z - 0.2, x + 0.2, y + 0.2, z + 0.2);
    }

    /** Moves the camera, sliding along blocks when collision is on (in small steps, so it can't tunnel). */
    private void move(double dx, double dy, double dz) {
        double x = camera.getX();
        double y = camera.getY();
        double z = camera.getZ();
        if (!mustCollide()) {
            camera.setPos(x + dx, y + dy, z + dz);
            return;
        }
        int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))) / 0.15);
        steps = Math.max(1, steps);
        double sx = dx / steps;
        double sy = dy / steps;
        double sz = dz / steps;
        for (int i = 0; i < steps; i++) {
            if (sx != 0 && world.isSpaceEmpty(box(x + sx, y, z))) x += sx; else { sx = 0; vx = 0; }
            if (sy != 0 && world.isSpaceEmpty(box(x, y + sy, z))) y += sy; else { sy = 0; vy = 0; }
            if (sz != 0 && world.isSpaceEmpty(box(x, y, z + sz))) z += sz; else { sz = 0; vz = 0; }
        }
        camera.setPos(x, y, z);
    }

    private void syncLast() {
        camera.lastX = camera.getX();
        camera.lastY = camera.getY();
        camera.lastZ = camera.getZ();
        camera.lastRenderX = camera.getX();
        camera.lastRenderY = camera.getY();
        camera.lastRenderZ = camera.getZ();
        camera.lastYaw = camera.getYaw();
        camera.lastPitch = camera.getPitch();
    }
}
