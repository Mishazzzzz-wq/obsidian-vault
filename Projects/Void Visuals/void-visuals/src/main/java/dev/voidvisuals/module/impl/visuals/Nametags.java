package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.impl.utility.Freecam;
import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.nameswitch.OtherPlayers;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.joml.Matrix3x2fStack;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Bigger name tags with health, ping, distance and gear, drawn on the HUD at each player's place on the screen.
 * They replace the vanilla tag of everyone they're shown for.
 *
 * <p>Off by default: they show through walls and tell more than vanilla does. Invisible players are never shown.
 */
public final class Nametags extends Module {
    private static final List<EquipmentSlot> GEAR = List.of(EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND);
    private static final int ITEM = 16;
    private static final int PADDING = 2;
    /** Height above the head, in blocks. */
    private static final double ABOVE = 0.3;
    /** Full size up to this distance; at the end of the range, tags are this much smaller. */
    private static final double FULL_SIZE = 12;
    private static final float FAR_SIZE = 0.6f;
    private static final float ENCHANTMENT_SIZE = 0.5f;
    private static final int GREEN = 0xFF50E070;
    private static final int YELLOW = 0xFFFFE030;
    private static final int RED = 0xFFFF4040;
    private static final int GOLD = 0xFFFFC040;
    private static final int GRAY = 0xFFB0B4C0;

    private final ColorSetting nameColor = addSetting(new ColorSetting("Name Color", "Color of names without a team color", 0xFFFFFFFF));
    private final BooleanSetting health = addSetting(new BooleanSetting("Health", "Health points, 20 is full; extra hearts are gold", true));
    private final BooleanSetting distance = addSetting(new BooleanSetting("Distance", "How far away they are", true));
    private final BooleanSetting ping = addSetting(new BooleanSetting("Ping", "Their connection delay", false));
    private final BooleanSetting gamemode = addSetting(new BooleanSetting("Gamemode", "S, C, A or SP in front of the name", false));
    private final BooleanSetting gear = addSetting(new BooleanSetting("Gear", "Armor and held items above the name, with durability", true));
    private final BooleanSetting enchantments = addSetting(new BooleanSetting("Enchantments", "Short enchantment names on their gear", false)
            .visibleWhen(gear::get));
    private final BooleanSetting walls = addSetting(new BooleanSetting("Through Walls", "Off: only players you can see", true));
    private final BooleanSetting own = addSetting(new BooleanSetting("Own Tag", "Also yours, in third person and Freecam", false));
    private final BooleanSetting mobs = addSetting(new BooleanSetting("Mobs", "Name and health of mobs", false));
    private final BooleanSetting items = addSetting(new BooleanSetting("Items", "Name and number of dropped items", false));
    private final NumberSetting scale = addSetting(new NumberSetting("Scale", "Size of the tags", 1, 0.5, 2, 0.1).suffix("x"));
    private final NumberSetting background = addSetting(new NumberSetting("Background", "How dark the box behind the text is", 45, 0, 100, 5).suffix("%"));
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to show tags, in blocks", 128, 16, 256, 16).suffix(" blocks"));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Nametags on or off", KeybindSetting.UNBOUND));

    private final Vector4f point = new Vector4f();

    public Nametags() {
        super("Nametags", "Name tags with health and gear, through walls (many servers ban this)", Category.VISUALS, false);
        VoidVisuals.events().subscribe(Events.HudRender.class, e -> {
            if (isEnabled()) {
                render(e.context);
            }
        });
    }

    /** Whether this entity gets a tag from here, so vanilla shouldn't draw its own. */
    public boolean shows(Entity entity) {
        ClientPlayerEntity self = MinecraftClient.getInstance().player;
        if (!isEnabled() || self == null || !entity.isAlive() || entity.isInvisible() || entity.isSpectator()
                || entity.squaredDistanceTo(self) > range.get() * range.get()) {
            return false;
        }
        if (entity == self) {
            return own.get() && (Freecam.active || !MinecraftClient.getInstance().options.getPerspective().isFirstPerson());
        }
        boolean wanted = entity instanceof PlayerEntity || (mobs.get() && entity instanceof MobEntity) || (items.get() && entity instanceof ItemEntity);
        return wanted && (walls.get() || self.canSee(entity));
    }

    private void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return;
        }
        List<Entity> shown = new ArrayList<>();
        for (Entity entity : client.world.getEntities()) {
            if (shows(entity)) {
                shown.add(entity);
            }
        }
        // The nearest last, so it's on top.
        shown.sort(Comparator.comparingDouble(e -> -e.squaredDistanceTo(FrameState.cameraPos)));
        for (Entity entity : shown) {
            Vec3d at = entity.getLerpedPos(FrameState.tickDelta).add(0, entity.getHeight() + ABOVE, 0).subtract(FrameState.cameraPos);
            FrameState.VIEW_PROJ.transform(point.set((float) at.x, (float) at.y, (float) at.z, 1f));
            // Behind the camera, or out of the picture.
            if (point.w <= 0.05f || Math.abs(point.x) > point.w * 1.2f || Math.abs(point.y) > point.w * 1.2f) {
                continue;
            }
            float x = (point.x / point.w * 0.5f + 0.5f) * context.getScaledWindowWidth();
            float y = (0.5f - point.y / point.w * 0.5f) * context.getScaledWindowHeight();
            float far = (float) MathHelper.clamp((at.length() - FULL_SIZE) / Math.max(1, range.get() - FULL_SIZE), 0, 1);
            float size = scale.get().floatValue() * MathHelper.lerp(far, 1f, FAR_SIZE);
            Matrix3x2fStack matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(x, y);
            matrices.scale(size, size);
            draw(context, client, entity);
            matrices.popMatrix();
        }
    }

    /** Draws one tag upwards from the origin. */
    private void draw(DrawContext context, MinecraftClient client, Entity entity) {
        TextRenderer font = client.textRenderer;
        Text line = line(client, entity);
        int width = font.getWidth(line);
        int left = -width / 2;
        int top = -font.fontHeight - PADDING;
        context.fill(left - PADDING, top - PADDING, left + width + PADDING, 0, ColorUtil.fade(0xFF000000, (float) (background.get() / 100)));
        context.drawText(font, line, left, top, nameColor.resolved() | 0xFF000000, true);
        if (gear.get() && entity instanceof PlayerEntity player) {
            drawGear(context, font, player, top - PADDING - ITEM - 1);
        }
    }

    private Text line(MinecraftClient client, Entity entity) {
        if (entity instanceof ItemEntity item) {
            MutableText text = item.getStack().getName().copy();
            return item.getStack().getCount() > 1 ? text.append(colored(" x" + item.getStack().getCount(), GRAY)) : text;
        }
        MutableText text = Text.empty();
        PlayerListEntry entry = entity instanceof PlayerEntity && client.getNetworkHandler() != null
                ? client.getNetworkHandler().getPlayerListEntry(entity.getUuid()) : null;
        if (gamemode.get() && entry != null) {
            text.append(colored("[" + letter(entry.getGameMode()) + "] ", GRAY));
        }
        text.append(name(client, entity));
        if (health.get() && entity instanceof LivingEntity living) {
            float share = MathHelper.clamp(living.getHealth() / living.getMaxHealth(), 0, 1);
            int color = share < 0.5f ? ColorUtil.lerp(RED, YELLOW, share * 2) : ColorUtil.lerp(YELLOW, GREEN, share * 2 - 1);
            text.append(colored(" " + MathHelper.ceil(living.getHealth()), color));
            if (living.getAbsorptionAmount() > 0) {
                text.append(colored("+" + MathHelper.ceil(living.getAbsorptionAmount()), GOLD));
            }
        }
        if (ping.get() && entry != null) {
            text.append(colored(" " + entry.getLatency() + "ms", GRAY));
        }
        if (distance.get() && entity != client.player) {
            text.append(colored(" " + Math.round(entity.distanceTo(client.player)) + "m", GRAY));
        }
        return text;
    }

    /** The name Nameswitch shows for this entity, or its real one. */
    private static Text name(MinecraftClient client, Entity entity) {
        Text switched = null;
        if (entity == client.player) {
            String own = Nameswitch.get().nameOverride();
            switched = own != null ? Text.literal(own) : null;
        } else if (entity instanceof PlayerEntity player) {
            switched = OtherPlayers.get().nameFor(player.getGameProfile(), player.getScoreboardTeam());
        }
        return switched != null ? switched : entity.getDisplayName();
    }

    private static Text colored(String text, int color) {
        return Text.literal(text).withColor(color & 0xFFFFFF);
    }

    private static String letter(GameMode mode) {
        return switch (mode) {
            case SURVIVAL -> "S";
            case CREATIVE -> "C";
            case ADVENTURE -> "A";
            case SPECTATOR -> "SP";
        };
    }

    private void drawGear(DrawContext context, TextRenderer font, PlayerEntity player, int top) {
        List<ItemStack> worn = new ArrayList<>(GEAR.size());
        for (EquipmentSlot slot : GEAR) {
            if (!player.getEquippedStack(slot).isEmpty()) {
                worn.add(player.getEquippedStack(slot));
            }
        }
        int x = -worn.size() * ITEM / 2;
        for (ItemStack stack : worn) {
            context.drawItem(stack, x, top);
            context.drawStackOverlay(font, stack, x, top);
            if (enchantments.get()) {
                drawEnchantments(context, font, stack, x, top);
            }
            x += ITEM;
        }
    }

    /** One short line per enchantment, stacked above the item. */
    private static void drawEnchantments(DrawContext context, TextRenderer font, ItemStack stack, int x, int top) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, top);
        matrices.scale(ENCHANTMENT_SIZE, ENCHANTMENT_SIZE);
        int y = 0;
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : EnchantmentHelper.getEnchantments(stack).getEnchantmentEntries()) {
            Enchantment enchantment = entry.getKey().value();
            String level = enchantment.getMaxLevel() > 1 ? String.valueOf(entry.getIntValue()) : "";
            y -= font.fontHeight;
            context.drawText(font, shorten(enchantment.description().getString()) + level, 1, y, 0xFFFFFFFF, true);
        }
        matrices.popMatrix();
    }

    /** "Protection" becomes "Pro" and "Fire Protection" becomes "FiPr"; the level follows. */
    private static String shorten(String name) {
        String[] words = name.trim().split("\\s+");
        if (words.length == 1) {
            return name.substring(0, Math.min(3, name.length()));
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(2, words.length); i++) {
            String word = words[words.length > 2 && i == 1 ? words.length - 1 : i];
            out.append(word, 0, Math.min(2, word.length()));
        }
        return out.toString();
    }
}
