package dev.herovr.ability;

import dev.herovr.HeroVR;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Every ability there is. Other mods can add theirs with {@link #register} in their constructor. */
public final class Abilities {
    private Abilities() {}

    private static final Map<ResourceLocation, Ability> ALL = new LinkedHashMap<>();

    // web shooters: swinging and zipping move you, so the work is in client/swing
    public static final Ability WEB_SWING = register(new Ability(HeroVR.id("web_swing"), Ability.Kind.HOLD, 0));
    public static final Ability WEB_ZIP = register(new Ability(HeroVR.id("web_zip"), Ability.Kind.TAP, 6));
    public static final Ability WEB_SHOT = register(new WebAbilities.Shot());
    public static final Ability WEB_YANK = register(new WebAbilities.Yank());
    // repulsor gauntlets
    public static final Ability REPULSOR_BLAST = register(new RepulsorAbilities.Blast());
    public static final Ability REPULSOR_THRUST = register(new RepulsorAbilities.Thrust());
    public static final Ability SHIELD_THROW = register(new ShieldAbility());
    // strength bracers and gravity glove
    public static final Ability POWER_PUNCH = register(new StrengthAbilities.Punch());
    public static final Ability THUNDERCLAP = register(new StrengthAbilities.Clap());
    public static final Ability TELEKINESIS = register(new TelekinesisAbility());
    // spell tome: the drawing is in client/magic, the spells are in magic/Spells. Reading only opens a screen.
    public static final Ability CAST = register(new Ability(HeroVR.id("cast"), Ability.Kind.HOLD, 0));
    public static final Ability READ_TOME = register(new Ability(HeroVR.id("read_tome"), Ability.Kind.TOGGLE, 0) {
        @Override public boolean canToggle(net.minecraft.server.level.ServerPlayer p, boolean on) { return false; }
    });
    // super suit
    public static final Ability SUIT_UP = register(new SuitUp());
    // back
    public static final Ability LEVITATE = register(new BodyAbilities.Levitate());
    // head
    public static final Ability HERO_VISION = register(new BodyAbilities.HeroVision());
    // belt
    public static final Ability SHRINK = register(new SizeAbility(HeroVR.id("shrink"), 0.3f));
    public static final Ability GROW = register(new SizeAbility(HeroVR.id("grow"), 2.5f));

    // umbral gauntlet
    public static final Ability ENGULF = register(new UmbralAbilities.Engulf());
    public static final Ability RELEASE_SHADOWS = register(new UmbralAbilities.Release());
    public static final Ability SHADE_FORM = register(new UmbralAbilities.Shade());
    // frost gauntlet, photon bracer, rift bracer, chrono gauntlet
    public static final Ability ICE_BEAM = register(new FrostAbilities.Beam());
    public static final Ability FROST_BURST = register(new FrostAbilities.Burst());
    public static final Ability FROST_PATH = register(new FrostAbilities.Path());
    public static final Ability PHOTON_BLADE = register(new PhotonAbilities.Blade());
    public static final Ability PHOTON_LANCE = register(new PhotonAbilities.Lance());
    public static final Ability RIFT = register(new RiftAbilities.Open());
    public static final Ability CLOSE_RIFTS = register(new RiftAbilities.Close());
    public static final Ability TIME_LOCK = register(new ChronoAbilities.Lock());
    public static final Ability REWIND = register(new ChronoAbilities.Rewind());
    // jet pack, missile rack, helper arms, storm cape
    public static final Ability JET_FLIGHT = register(new BackAbilities.Jet());
    public static final Ability AFTERBURNER = register(new BackAbilities.Afterburner());
    public static final Ability MISSILE_SWARM = register(new BackAbilities.Swarm());
    public static final Ability AUTO_TURRET = register(new BackAbilities.Turret());
    public static final Ability HELPER_ARMS = register(new BackAbilities.Arms());
    public static final Ability UPDRAFT = register(new BackAbilities.Updraft());
    public static final Ability TEMPEST = register(new BackAbilities.Tempest());
    // ---- the gear sets
    public static final Ability CHAIN_LIGHTNING = register(new VoltageAbilities.Chain());
    public static final Ability VOLT_DASH = register(new VoltageAbilities.Dash());
    public static final Ability SUPER_SPEED = register(new VoltageAbilities.SuperSpeed());
    public static final Ability OVERCLOCK = register(new VoltageAbilities.Overclock());
    public static final Ability FLAME_STREAM = register(new EmberAbilities.Stream());
    public static final Ability FLAME_NOVA = register(new EmberAbilities.Nova());
    public static final Ability BLAZE_GLIDE = register(new EmberAbilities.Glide());
    public static final Ability FLAME_AURA = register(new EmberAbilities.Aura());
    public static final Ability WATER_JET = register(new RiptideAbilities.Jet());
    public static final Ability TIDAL_WAVE = register(new RiptideAbilities.Wave());
    public static final Ability TORRENT = register(new RiptideAbilities.Torrent());
    public static final Ability SONAR = register(new RiptideAbilities.Sonar());
    public static final Ability MOON_DISC = register(new DuskAbilities.Disc());
    public static final Ability SMOKE_BOMB = register(new DuskAbilities.Smoke());
    public static final Ability SHADOW_STEP = register(new DuskAbilities.Step());
    public static final Ability VANISH = register(new DuskAbilities.Vanish());
    public static final Ability BARRIER = register(new BulwarkAbilities.Barrier());
    public static final Ability FISSURE = register(new BulwarkAbilities.Fissure());
    public static final Ability ROCKET_LEAP = register(new BulwarkAbilities.Leap());
    public static final Ability FORTIFY = register(new BulwarkAbilities.Fortify());
    public static final Ability STAR_SHOT = register(new StardustAbilities.StarShot());
    public static final Ability GRAVITY_WELL = register(new StardustAbilities.Well());
    public static final Ability COMET_FLIGHT = register(new StardustAbilities.Comet());
    public static final Ability STARFALL = register(new StardustAbilities.Starfall());

    // ---- all kinds of heroes
    public static final Ability LASER_EYES = register(new HeroAbilities.LaserEyes());
    public static final Ability OPTIC_BLAST = register(new HeroAbilities.OpticBlast());
    public static final Ability SPIRIT_WAVE = register(new HeroAbilities.SpiritWave());
    public static final Ability SPIRIT_FLURRY = register(new HeroAbilities.SpiritFlurry());
    public static final Ability LONG_PUNCH = register(new HeroAbilities.LongPunch());
    public static final Ability SLINGSHOT = register(new HeroAbilities.Slingshot());
    public static final Ability CLAW_SLASH = register(new HeroAbilities.ClawSlash());
    public static final Ability POUNCE = register(new HeroAbilities.Pounce());
    public static final Ability THROWING_STARS = register(new HeroAbilities.ThrowingStars());
    public static final Ability SHADOW_CLONES = register(new HeroAbilities.ShadowClones());
    public static final Ability LIGHT_FIST = register(new HeroAbilities.LightFist());
    public static final Ability LIGHT_DOME = register(new HeroAbilities.LightDome());
    public static final Ability STICKY_BOMB = register(new HeroAbilities.StickyBomb());
    /** Like a web zip, so the pulling is in client/swing. */
    public static final Ability GRAPPLE = register(new Ability(HeroVR.id("grapple"), Ability.Kind.TAP, 6));
    // ---- the second power of gadgets that would have only one
    public static final Ability SHIELD_CHARGE = register(new SecondAbilities.ShieldCharge());
    public static final Ability FORCE_PUSH = register(new SecondAbilities.ForcePush());
    public static final Ability CLOAK_SWEEP = register(new SecondAbilities.CloakSweep());
    public static final Ability GRAB_TOSS = register(new SecondAbilities.GrabToss());
    public static final Ability EMBER_FEATHERS = register(new SecondAbilities.EmberFeathers());
    public static final Ability SHADOW_BIND = register(new SecondAbilities.ShadowBind());
    public static final Ability GROUND_POUND = register(new SecondAbilities.GroundPound());
    public static final Ability SUPERNOVA = register(new SecondAbilities.Supernova());
    public static final Ability QUICK_DODGE = register(new SecondAbilities.QuickDodge());
    public static final Ability STATIC_GAZE = register(new SecondAbilities.StaticGaze());
    public static final Ability FIRE_BREATH = register(new SecondAbilities.FireBreath());
    public static final Ability BUBBLE_TRAP = register(new SecondAbilities.BubbleTrap());
    public static final Ability DREAD = register(new SecondAbilities.Dread());
    public static final Ability BATTLE_CRY = register(new SecondAbilities.BattleCry());
    public static final Ability HEALING_LIGHT = register(new SecondAbilities.HealingLight());
    public static final Ability DISCHARGE = register(new SecondAbilities.Discharge());
    public static final Ability GEYSER = register(new SecondAbilities.Geyser());
    // ---- holograms and other tech
    public static final Ability RADAR = register(new TechAbilities.Screen("radar"));
    public static final Ability HOLO_MAP = register(new TechAbilities.Screen("holo_map"));
    public static final Ability TARGET_SCAN = register(new TechAbilities.Screen("target_scan"));
    public static final Ability VISOR_HUD = register(new TechAbilities.Screen("visor_hud"));
    public static final Ability WAYPOINT = register(new TechAbilities.Waypoint());
    public static final Ability DRONE = register(new TechAbilities.Drone());
    public static final Ability DRONE_STRIKE = register(new TechAbilities.DroneStrike());
    public static final Ability DRILL = register(new TechAbilities.Drill());
    public static final Ability ORE_SCAN = register(new TechAbilities.OreScan());
    public static final Ability SONIC_WAVE = register(new TechAbilities.SonicWave());
    public static final Ability BASS_DROP = register(new TechAbilities.BassDrop());
    public static final Ability LOW_GRAVITY = register(new TechAbilities.LowGravity());
    public static final Ability GRAVITY_CRUSH = register(new TechAbilities.GravityCrush());
    public static final Ability ARROW_RAIN = register(new TechAbilities.ArrowRain());
    public static final Ability BLAST_ARROW = register(new TechAbilities.BlastArrow());
    public static final Ability HOVERBOARD = register(new TechAbilities.Hoverboard());
    public static final Ability KICKFLIP = register(new TechAbilities.Kickflip());
    public static final Ability HEAL_FIELD = register(new TechAbilities.HealField());
    public static final Ability ADRENALINE = register(new TechAbilities.Adrenaline());
    public static final Ability DECOY = register(new TechAbilities.Decoy());
    public static final Ability FLASHBANG = register(new TechAbilities.Flashbang());
    public static final Ability WHIP_CRACK = register(new TechAbilities.WhipCrack());
    public static final Ability WHIP_GRAB = register(new TechAbilities.WhipGrab());
    public static final Ability VENOM_SPIT = register(new TechAbilities.VenomSpit());
    public static final Ability TOXIC_CLOUD = register(new TechAbilities.ToxicCloud());

    // ---- mechanical suits
    public static final Ability CHEST_BEAM = register(new MechAbilities.ChestBeam());
    public static final Ability FACEPLATE = register(new MechAbilities.Faceplate());
    public static final Ability TENDRILS = register(new SuitAbilities.Tendrils());
    public static final Ability DEVOUR = register(new SuitAbilities.Devour());
    public static final Ability PISTON_FIST = register(new SuitAbilities.PistonFist());
    public static final Ability TITAN_SLAM = register(new SuitAbilities.TitanSlam());
    public static final Ability PHASE_STRIKE = register(new SuitAbilities.PhaseStrike());
    public static final Ability EMP_PULSE = register(new SuitAbilities.EmpPulse());
    public static final Ability ERUPTION = register(new SuitAbilities.Eruption());
    public static final Ability HEAT_WAVE = register(new SuitAbilities.HeatWave());
    public static final Ability SKY_STRIKE = register(new SuitAbilities.SkyStrike());
    public static final Ability BOLT_RIDE = register(new SuitAbilities.BoltRide());
    public static final Ability CRYSTAL_SPIKES = register(new SuitAbilities.CrystalSpikes());
    public static final Ability CRYSTAL_PRISON = register(new SuitAbilities.CrystalPrison());
    public static final Ability LEG_FLURRY = register(new SuitAbilities.LegFlurry());
    public static final Ability WEB_TRAP = register(new SuitAbilities.WebTrap());
    public static final Ability BLADE_STORM = register(new SuitAbilities.BladeStorm());
    public static final Ability COUNTER = register(new SuitAbilities.Counter());
    public static final Ability MINIGUN = register(new MachineAbilities.Minigun());
    public static final Ability BARRAGE = register(new MachineAbilities.Barrage());
    public static final Ability AIRSTRIKE = register(new MachineAbilities.Airstrike());
    public static final Ability SONIC_DASH = register(new MachineAbilities.SonicDash());
    public static final Ability HARPOON = register(new MachineAbilities.Harpoon());
    public static final Ability DEPTH_CHARGE = register(new MachineAbilities.DepthCharge());
    public static final Ability TUNNEL_BORE = register(new MachineAbilities.TunnelBore());
    public static final Ability ROCK_BREAKER = register(new MachineAbilities.RockBreaker());
    public static final Ability RAILGUN = register(new MachineAbilities.Railgun());
    public static final Ability MAGNET_STORM = register(new MachineAbilities.MagnetStorm());
    public static final Ability STEAM_BURST = register(new MachineAbilities.SteamBurst());
    public static final Ability STOP_CLOCK = register(new MachineAbilities.StopClock());
    public static final Ability BLADE_ARMS = register(new SymbioteAbilities.BladeArms());
    public static final Ability SPIKE_BURST = register(new SymbioteAbilities.SpikeBurst());
    public static final Ability ACID_SPIT = register(new SymbioteAbilities.AcidSpit());
    public static final Ability CORRODE = register(new SymbioteAbilities.Corrode());
    public static final Ability HAMMER_ARMS = register(new SymbioteAbilities.HammerArms());
    public static final Ability GOO_SHIELD = register(new SymbioteAbilities.GooShield());
    public static final Ability INFECT = register(new SymbioteAbilities.Infect());
    public static final Ability CALL_SPAWN = register(new SymbioteAbilities.CallSpawn());
    public static final Ability CLEANSE = register(new SymbioteAbilities.Cleanse());
    public static final Ability PURGE = register(new SymbioteAbilities.Purge());
    public static final Ability LIGHT_BRIDGE = register(new GadgetAbilities.LightBridge());
    public static final Ability LIGHT_HAMMER = register(new GadgetAbilities.LightHammer());
    public static final Ability SHRINK_RAY = register(new GadgetAbilities.ShrinkRay());
    public static final Ability GROW_RAY = register(new GadgetAbilities.GrowRay());
    public static final Ability METAL_PULL = register(new GadgetAbilities.MetalPull());
    public static final Ability SCRAP_SHOT = register(new GadgetAbilities.ScrapShot());
    public static final Ability VINE_SNARE = register(new GadgetAbilities.VineSnare());
    public static final Ability THORN_WALL = register(new GadgetAbilities.ThornWall());
    public static final Ability SAND_BLAST = register(new GadgetAbilities.SandBlast());
    public static final Ability SANDSTORM = register(new GadgetAbilities.Sandstorm());
    public static final Ability MIND_BLAST = register(new GadgetAbilities.MindBlast());
    public static final Ability MIND_CONTROL = register(new GadgetAbilities.MindControl());
    public static final Ability TETHER_STEP = register(new CoreAbilities.TetherStep());
    public static final Ability TETHER_ORBIT = register(new CoreAbilities.TetherOrbit());
    public static final Ability ECHO_STRIKE = register(new CoreAbilities.EchoStrike());
    public static final Ability ECHO_FIELD = register(new CoreAbilities.EchoField());
    public static final Ability MIRAGE_SWAP = register(new CoreAbilities.MirageSwap());
    public static final Ability MIRAGE_MORPH = register(new CoreAbilities.MirageMorph());
    public static final Ability FORGE_BEAM = register(new CoreAbilities.ForgeBeam());
    public static final Ability FORGE_SHATTER = register(new CoreAbilities.ForgeShatter());
    public static final Ability DREAM_SLEEP = register(new CoreAbilities.DreamSleep());
    public static final Ability DREAM_FRIGHT = register(new CoreAbilities.DreamFright());
    public static final Ability BLOOM_BURST = register(new CoreAbilities.BloomBurst());
    public static final Ability BLOOM_DRAIN = register(new CoreAbilities.BloomDrain());
    public static final Ability NOVA_ORB = register(new CoreAbilities.NovaOrb());
    public static final Ability NOVA_HALO = register(new CoreAbilities.NovaHalo());
    public static final Ability CORE_BOLT = register(new CoreAbilities.CoreBolt());
    public static final Ability STAFF_SLAM = register(new CoreAbilities.StaffSlam());
    public static final Ability CORE_ORBIT = register(new CoreAbilities.CoreOrbit());
    public static final Ability CONVERGENCE = register(new CoreAbilities.Convergence());
    public static final Ability AXE_THROW = register(new AxeAbilities.Throw());
    public static final Ability AXE_STRIKE = register(new AxeAbilities.Strike());
    public static final Ability AXE_RIDE = register(new AxeAbilities.Ride());
    public static final Ability HAMMER_THROW = register(new Hammer.Throw());
    public static final Ability HAMMER_STRIKE = register(new Hammer.Strike());
    public static final Ability HALLOW = register(new Hammer.Hallow());
    public static final Ability HAMMER_TUCK = register(new Hammer.Tuck());
    public static final Ability THUNDER_CALL = register(new Hammer.Call());
    public static final Ability GODS_MIGHT = register(new Hammer.Might());
    public static final Ability BIFROST = register(new NorseAbilities.Bifrost());
    public static final Ability RAINBOW_ROAD = register(new NorseAbilities.RainbowRoad());
    public static final Ability HORN_CALL = register(new NorseAbilities.HornCall());
    public static final Ability RAVEN_SCOUT = register(new NorseAbilities.RavenScout());
    public static final Ability RAVEN_HARRY = register(new NorseAbilities.RavenHarry());
    public static final Ability NINE_RINGS = register(new NorseAbilities.NineRings());
    public static final Ability RING_BIND = register(new NorseAbilities.RingBind());
    public static final Ability GRAVE_GRIP = register(new BoneAbilities.GraveGrip());
    public static final Ability RAISE_DEAD = register(new BoneAbilities.RaiseDead());
    public static final Ability BONE_THROW = register(new BoneAbilities.BoneThrow());
    public static final Ability OSSUARY = register(new BoneAbilities.Ossuary());
    public static final Ability BEND_LIGHT = register(new LightAbilities.BendLight());
    public static final Ability DAZZLE = register(new LightAbilities.Dazzle());
    public static final Ability FOLLOW_LIGHTS = register(new LightAbilities.FollowLights());
    public static final Ability HANG_LIGHT = register(new LightAbilities.HangLight());
    public static final Ability REVEAL = register(new LightAbilities.Reveal());
    public static final Ability BOUNCE_FIRE = register(new LeaperAbilities.BounceFire());
    public static final Ability SPIN_DISC = register(new LeaperAbilities.SpinDisc());
    public static final Ability CAP_TOSS = register(new LeaperAbilities.CapToss());
    public static final Ability WHIRL_UP = register(new LeaperAbilities.WhirlUp());
    public static final Ability JUMP_CHAIN = register(new LeaperAbilities.JumpChain());
    public static final Ability GIANT_RUSH = register(new LeaperAbilities.GiantRush());
    public static final Ability RAINBOW_RUSH = register(new LeaperAbilities.RainbowRush());
    public static final Ability CLOUD_STEP = register(new LeaperAbilities.CloudStep());
    public static final Ability PRIZE_BOX = register(new LeaperAbilities.PrizeBoxes());
    public static final Ability MECH_SENTRY = register(new MechAbilities.Call("sentry"));
    public static final Ability MECH_CASE = register(new MechAbilities.Call("case"));
    public static final Ability MECH_PARTS = register(new MechAbilities.Call("parts"));
    public static final Ability MECH_NANO = register(new MechAbilities.Call("nano"));

    public static synchronized <T extends Ability> T register(T a) {
        if (ALL.putIfAbsent(a.id, a) != null) throw new IllegalStateException("Ability registered twice: " + a.id);
        return a;
    }

    @Nullable
    public static Ability get(ResourceLocation id) { return ALL.get(id); }

    public static Collection<Ability> all() { return Collections.unmodifiableCollection(ALL.values()); }

    /** Just loads the class. */
    public static void init() {}
}
