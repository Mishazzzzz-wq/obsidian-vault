package dev.voidvisuals.module;

import dev.voidvisuals.module.impl.pvp.CartVisuals;
import dev.voidvisuals.module.impl.pvp.ClearView;
import dev.voidvisuals.module.impl.pvp.CrystalVisuals;
import dev.voidvisuals.module.impl.pvp.CustomCrosshair;
import dev.voidvisuals.module.impl.pvp.DamageTint;
import dev.voidvisuals.module.impl.pvp.PvpOverlay;
import dev.voidvisuals.module.impl.utility.AutoReconnect;
import dev.voidvisuals.module.impl.utility.Freecam;
import dev.voidvisuals.module.impl.utility.StaffAlert;
import dev.voidvisuals.module.impl.pvp.HitColor;
import dev.voidvisuals.module.impl.pvp.LowFire;
import dev.voidvisuals.module.impl.pvp.LowShield;
import dev.voidvisuals.module.impl.pvp.TotemPopVisuals;
import dev.voidvisuals.module.impl.visuals.AmbientParticles;
import dev.voidvisuals.module.impl.visuals.Atmosphere;
import dev.voidvisuals.module.impl.visuals.Chams;
import dev.voidvisuals.module.impl.visuals.Cosmetics;
import dev.voidvisuals.module.impl.visuals.CustomSky;
import dev.voidvisuals.module.impl.visuals.GlassHands;
import dev.voidvisuals.module.impl.visuals.ItemView;
import dev.voidvisuals.module.impl.visuals.Pale;
import dev.voidvisuals.module.impl.visuals.ShaderSkies;
import dev.voidvisuals.module.impl.visuals.Shockwave;
import dev.voidvisuals.module.impl.visuals.TimeChanger;
import dev.voidvisuals.module.impl.visuals.Vibrant;
import dev.voidvisuals.module.impl.visuals.WeatherChanger;
import dev.voidvisuals.module.impl.visuals.WorldCubes;

import java.util.List;

/** Typed handles to every module, for render hooks and mixins. Registered by {@link ModuleManager}. */
public final class Modules {
    public static final CustomSky CUSTOM_SKY = new CustomSky();
    public static final Atmosphere ATMOSPHERE = new Atmosphere();
    public static final AmbientParticles AMBIENT_PARTICLES = new AmbientParticles();
    public static final TimeChanger TIME_CHANGER = new TimeChanger();
    public static final WeatherChanger WEATHER_CHANGER = new WeatherChanger();
    public static final ShaderSkies SHADER_SKIES = new ShaderSkies();
    public static final GlassHands GLASS_HANDS = new GlassHands();
    public static final ItemView ITEM_VIEW = new ItemView();
    public static final Chams CHAMS = new Chams();
    public static final dev.voidvisuals.module.impl.visuals.PlayerEsp PLAYER_ESP = new dev.voidvisuals.module.impl.visuals.PlayerEsp();
    public static final dev.voidvisuals.module.impl.visuals.Nametags NAMETAGS = new dev.voidvisuals.module.impl.visuals.Nametags();
    public static final dev.voidvisuals.module.impl.visuals.Tracers TRACERS = new dev.voidvisuals.module.impl.visuals.Tracers();
    public static final Cosmetics COSMETICS = new Cosmetics();
    public static final WorldCubes WORLD_CUBES = new WorldCubes();
    public static final Vibrant VIBRANT = new Vibrant();
    public static final Pale PALE = new Pale();
    public static final Shockwave SHOCKWAVE = new Shockwave();

    public static final LowFire LOW_FIRE = new LowFire();
    public static final LowShield LOW_SHIELD = new LowShield();
    public static final ClearView CLEAR_VIEW = new ClearView();
    public static final HitColor HIT_COLOR = new HitColor();
    public static final dev.voidvisuals.module.impl.pvp.HitEffects HIT_EFFECTS = new dev.voidvisuals.module.impl.pvp.HitEffects();
    public static final dev.voidvisuals.module.impl.pvp.NoHurtCam NO_HURT_CAM = new dev.voidvisuals.module.impl.pvp.NoHurtCam();
    public static final TotemPopVisuals TOTEM_POPS = new TotemPopVisuals();
    public static final CartVisuals CART_VISUALS = new CartVisuals();
    public static final CrystalVisuals CRYSTAL_VISUALS = new CrystalVisuals();
    public static final CustomCrosshair CROSSHAIR = new CustomCrosshair();
    public static final DamageTint DAMAGE_TINT = new DamageTint();
    public static final PvpOverlay PVP_OVERLAY = new PvpOverlay(LOW_FIRE, LOW_SHIELD, CLEAR_VIEW, HIT_COLOR, HIT_EFFECTS, NO_HURT_CAM,
            TOTEM_POPS, CART_VISUALS, CRYSTAL_VISUALS, CROSSHAIR, DAMAGE_TINT);
    public static final dev.voidvisuals.module.impl.pvp.AutoTotem AUTO_TOTEM = new dev.voidvisuals.module.impl.pvp.AutoTotem();
    public static final dev.voidvisuals.module.impl.pvp.FastCrystal FAST_CRYSTAL = new dev.voidvisuals.module.impl.pvp.FastCrystal();
    public static final dev.voidvisuals.module.impl.pvp.AutoAnchor AUTO_ANCHOR = new dev.voidvisuals.module.impl.pvp.AutoAnchor();
    public static final dev.voidvisuals.module.impl.pvp.Shieldbreaker SHIELDBREAKER = new dev.voidvisuals.module.impl.pvp.Shieldbreaker();
    public static final dev.voidvisuals.module.impl.pvp.AutoStunSlam AUTO_STUN_SLAM = new dev.voidvisuals.module.impl.pvp.AutoStunSlam();
    public static final dev.voidvisuals.module.impl.pvp.AttackAura ATTACK_AURA = new dev.voidvisuals.module.impl.pvp.AttackAura();

    public static final Freecam FREECAM = new Freecam();
    public static final AutoReconnect AUTO_RECONNECT = new AutoReconnect();
    public static final StaffAlert STAFF_ALERT = new StaffAlert();
    public static final dev.voidvisuals.module.impl.utility.GeodeFinder GEODE_FINDER = new dev.voidvisuals.module.impl.utility.GeodeFinder();
    public static final dev.voidvisuals.module.impl.utility.StorageEsp STORAGE_ESP = new dev.voidvisuals.module.impl.utility.StorageEsp();
    public static final dev.voidvisuals.module.impl.utility.BlockEsp BLOCK_ESP = new dev.voidvisuals.module.impl.utility.BlockEsp();
    public static final dev.voidvisuals.module.impl.utility.AutoMiner AUTO_MINER = new dev.voidvisuals.module.impl.utility.AutoMiner();
    public static final dev.voidvisuals.module.impl.utility.BaseHunter BASE_HUNTER = new dev.voidvisuals.module.impl.utility.BaseHunter();
    public static final dev.voidvisuals.module.impl.utility.SchematicBuilder SCHEMATIC_BUILDER = new dev.voidvisuals.module.impl.utility.SchematicBuilder();
    public static final dev.voidvisuals.module.impl.utility.SusChunkFinder SUS_CHUNK_FINDER = new dev.voidvisuals.module.impl.utility.SusChunkFinder();
    public static final dev.voidvisuals.module.impl.utility.PrimeChunkFinder PRIME_CHUNK_FINDER = new dev.voidvisuals.module.impl.utility.PrimeChunkFinder();
    public static final dev.voidvisuals.module.impl.utility.Spotify SPOTIFY = new dev.voidvisuals.module.impl.utility.Spotify();
    public static final dev.voidvisuals.module.impl.utility.HudWidgets HUD_WIDGETS = new dev.voidvisuals.module.impl.utility.HudWidgets();

    private Modules() {
    }

    /** Every module in menu order. A module comes after its parts, so theirs are loaded when it turns on. */
    public static List<Module> all() {
        return List.of(CUSTOM_SKY, ATMOSPHERE, AMBIENT_PARTICLES, TIME_CHANGER, WEATHER_CHANGER, SHADER_SKIES,
                GLASS_HANDS, ITEM_VIEW, CHAMS, PLAYER_ESP, TRACERS, NAMETAGS, COSMETICS, WORLD_CUBES, VIBRANT, PALE, SHOCKWAVE,
                LOW_FIRE, LOW_SHIELD, CLEAR_VIEW, HIT_COLOR, HIT_EFFECTS, NO_HURT_CAM, TOTEM_POPS, CART_VISUALS, CRYSTAL_VISUALS,
                CROSSHAIR, DAMAGE_TINT, PVP_OVERLAY, AUTO_TOTEM, FAST_CRYSTAL, AUTO_ANCHOR, SHIELDBREAKER, AUTO_STUN_SLAM, ATTACK_AURA, FREECAM, GEODE_FINDER, STORAGE_ESP, BLOCK_ESP, AUTO_MINER, BASE_HUNTER, SCHEMATIC_BUILDER, SUS_CHUNK_FINDER, PRIME_CHUNK_FINDER, AUTO_RECONNECT, STAFF_ALERT, SPOTIFY, HUD_WIDGETS);
    }
}
