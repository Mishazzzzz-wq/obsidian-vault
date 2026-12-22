package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.TextSetting;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.glfw.GLFW;

/**
 * Freecam: the view detaches and flies through blocks and walls, like spectator mode, while your real
 * player stands still. The camera is a client-only entity that is never added to the world or sent to
 * the server, and every input that would move or act with your real player is held back while it is
 * on (see the freecam mixins). The real player never moves and nothing is sent to the server.
 *
 * <p>This used to be "Noclip Freecam", next to a regular Freecam that stopped at blocks; that one
 * (and its bridge to the Freecam mod) was removed, and its name went to this module.
 */
public final class Freecam extends Module {
    /** Cheap gate read by the mixins: true while freecam is on. */
    public static volatile boolean active;
    /** The module while it is on (null when off). */
    private static Freecam current;

    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Freecam on or off",
            GLFW.GLFW_KEY_F4));
    private final NumberSetting speed = addSetting(new NumberSetting("Horizontal Speed", "Flying speed; scroll while flying to change it",
            1.0, 0.1, 5.0, 0.05).suffix(" b/t"));
    private final NumberSetting vertical = addSetting(new NumberSetting("Vertical Speed", "Up (jump) and down (sneak) speed",
            0.8, 0.1, 5.0, 0.05).suffix(" b/t"));
    private final BooleanSetting smooth = addSetting(new BooleanSetting("Smooth Acceleration", "Ease into and out of movement", true));
    private final BooleanSetting showBody = addSetting(new BooleanSetting("Show Own Body", "Draw your real player where it stands", true));
    private final BooleanSetting hideHand = addSetting(new BooleanSetting("Hide Hand", "No first-person hand while flying", true));
    private final BooleanSetting hideHud = addSetting(new BooleanSetting("Hide HUD", "Hide the HUD while flying", false));
    private final BooleanSetting toast = addSetting(new BooleanSetting("Toast", "Show “Freecam ON/OFF”", true));
    public final KeybindSetting returnKey = addSetting(new KeybindSetting("Return Key", "Bring the camera back to your player",
            KeybindSetting.UNBOUND));
    public final KeybindSetting[] tripodKeys = {
            addSetting(new KeybindSetting("Tripod 1 Key", "Jump to tripod 1 (hold Shift to save it here)", KeybindSetting.UNBOUND)),
            addSetting(new KeybindSetting("Tripod 2 Key", "Jump to tripod 2 (hold Shift to save it here)", KeybindSetting.UNBOUND)),
            addSetting(new KeybindSetting("Tripod 3 Key", "Jump to tripod 3 (hold Shift to save it here)", KeybindSetting.UNBOUND))};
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
    }));

    private MarkerEntity camera;
    private Entity previousCamera;
    private World world;
    private boolean previousHudHidden;
    private double vx;
    private double vy;
    private double vz;
    private boolean frozen;
    private double scrollScale = 1.0;

    public Freecam() {
        super("Freecam", "Fly the camera through blocks and walls while your player stays put (F4)", Category.UTILITY);
    }

    /** The module while it is on, or null. */
    public static Freecam get() {
        return current;
    }

    /** True while freecam is on (vanilla's spectator-in-a-wall culling rule then applies). */
    public static boolean noclipActive() {
        return active;
    }

    public static boolean hideHand() {
        Freecam c = current;
        return active && c != null && c.hideHand.get();
    }

    public static boolean hideBody() {
        Freecam c = current;
        return active && c != null && !c.showBody.get();
    }

    // ------------------------------------------------------------------ on / off

    @Override
    protected void onEnable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null || !player.isAlive()) {
            // Never left on across restarts or without a world.
            setEnabled(false);
            return;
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

    @Override
    protected void onDisable() {
        if (current != this) {
            // Never got a camera (no world when turned on): nothing to restore.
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

    /** Puts the camera somewhere, looking at a point. It stays there until you move. */
    void moveTo(Vec3d eye, Vec3d at) {
        Vec3d to = at.subtract(eye);
        camera.setPos(eye.x, eye.y, eye.z);
        camera.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        camera.setPitch((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalLength())));
        syncLast();
        vx = vy = vz = 0;
        frozen = true;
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

    private void move(double dx, double dy, double dz) {
        camera.setPos(camera.getX() + dx, camera.getY() + dy, camera.getZ() + dz);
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
