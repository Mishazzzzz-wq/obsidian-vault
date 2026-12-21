package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;

import java.util.List;

/**
 * Shows a different time of day on your screen only. The server's time, mob spawning and
 * everything else are unaffected; only the client world's visual time is replaced.
 */
public final class TimeChanger extends Module {
    private static final long[] PRESETS = {23200L, 6000L, 12500L, 18000L};

    private final NumberSetting time = addSetting(new NumberSetting("Time", "Time of day in ticks (6000 = noon)", 6000, 0, 23999, 50));
    private final BooleanSetting lock = addSetting(new BooleanSetting("Lock", "Freeze the time; off lets it run from the chosen time", true));
    private final NumberSetting speed = addSetting(new NumberSetting("Speed", "Day cycle speed while unlocked", 1, 0.1, 60, 0.1)
            .suffix("x").visibleWhen(() -> !lock.get()));
    private final ActionSetting preset = addSetting(new ActionSetting("Preset", "Jump to a time",
            List.of("Sunrise", "Noon", "Sunset", "Midnight"), "Set", index -> time.set((double) PRESETS[index])));
    private double progress;

    public TimeChanger() {
        super("Time Changer", "Pick a visual time of day, with lock", Category.VISUALS);
    }

    @Override
    protected void onEnable() {
        progress = 0;
    }

    @Override
    public void onTick() {
        if (!lock.get()) {
            progress = (progress + speed.get()) % 24000.0;
        }
    }

    public long timeOfDay() {
        return lock.get() ? time.get().longValue() : (long) (time.get() + progress);
    }
}
