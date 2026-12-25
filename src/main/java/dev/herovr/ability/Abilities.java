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
