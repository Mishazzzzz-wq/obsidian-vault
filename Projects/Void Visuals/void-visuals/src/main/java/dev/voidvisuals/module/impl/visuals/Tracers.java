package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Lines from the middle of the screen to players, mobs and items, also through walls and behind you.
 *
 * <p>Off by default: many servers treat it as cheating. Invisible players are never shown.
 */
public final class Tracers extends Module {
    private static final String HEAD = "Head";
    private static final String BODY = "Body";
    private static final String FEET = "Feet";

    private final BooleanSetting players = addSetting(new BooleanSetting("Players", "Lines to other players", true));
    private final ColorSetting playerColor = addSetting(new ColorSetting("Player Color", "Color of lines to players", 0xFFFF3B5C)
            .visibleWhen(() -> players.get() && !byDistance()));
    private final BooleanSetting monsters = addSetting(new BooleanSetting("Hostile Mobs", "Lines to zombies, creepers and other hostile mobs", false));
    private final ColorSetting monsterColor = addSetting(new ColorSetting("Hostile Color", "Color of lines to hostile mobs", 0xFFFF9B30)
            .visibleWhen(() -> monsters.get() && !byDistance()));
    private final BooleanSetting animals = addSetting(new BooleanSetting("Other Mobs", "Lines to animals, villagers and golems", false));
    private final ColorSetting animalColor = addSetting(new ColorSetting("Other Mob Color", "Color of lines to other mobs", 0xFF50E070)
            .visibleWhen(() -> animals.get() && !byDistance()));
    private final BooleanSetting items = addSetting(new BooleanSetting("Items", "Lines to dropped items", false));
    private final ColorSetting itemColor = addSetting(new ColorSetting("Item Color", "Color of lines to items", 0xFF50B8FF)
            .visibleWhen(() -> items.get() && !byDistance()));
    private final BooleanSetting distanceColors = addSetting(new BooleanSetting("Distance Colors",
            "Color by distance instead: red is close, green is far", false));
    private final ModeSetting end = addSetting(new ModeSetting("Line To", "Where on them the line ends", BODY, List.of(HEAD, BODY, FEET)));
    private final BooleanSetting stem = addSetting(new BooleanSetting("Stem", "Also a line from their feet to their head", false));
    private final NumberSetting width = addSetting(new NumberSetting("Width", "How thick the lines are", 1.5, 0.5, 5, 0.5));
    private final NumberSetting range = addSetting(new NumberSetting("Range", "How far to show them, in blocks", 128, 16, 256, 16).suffix(" blocks"));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Tracers on or off", KeybindSetting.UNBOUND));

    public Tracers() {
        super("Tracers", "Lines to players, mobs and items through walls (many servers ban this)", Category.VISUALS, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    private boolean byDistance() {
        return distanceColors.get();
    }

    private void render(WorldDraw d) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || client.world == null) {
            return;
        }
        VertexConsumer vc = d.xrayLines();
        float thick = width.get().floatValue();
        for (Entity entity : client.world.getEntities()) {
            ColorSetting kind = entity == self || entity.isInvisible() || entity.isSpectator() ? null : colorOf(entity);
            double distance = entity.distanceTo(self);
            if (kind == null || distance > range.get()) {
                continue;
            }
            int color = byDistance() ? PlayerEsp.colorAt((float) (distance / range.get())) | 0xFF000000 : kind.resolved();
            // Where it's drawn this frame, not where it was at the last tick.
            Vec3d at = entity.getLerpedPos(d.tickDelta());
            double height = switch (end.get()) {
                case HEAD -> entity.getStandingEyeHeight();
                case FEET -> 0;
                default -> entity.getHeight() / 2;
            };
            d.tracer(vc, at.x, at.y + height, at.z, color, thick);
            if (stem.get()) {
                d.line(vc, at.x, at.y, at.z, at.x, at.y + entity.getHeight(), at.z, color, thick);
            }
        }
    }

    /** The color setting for this kind of entity, or null when it's switched off. */
    private ColorSetting colorOf(Entity entity) {
        return switch (entity) {
            case PlayerEntity p -> players.get() ? playerColor : null;
            case Monster m -> monsters.get() ? monsterColor : null;
            case MobEntity m -> animals.get() ? animalColor : null;
            case ItemEntity i -> items.get() ? itemColor : null;
            default -> null;
        };
    }
}
