package dev.herovr.gear;

/** What goes into the upgrade trees; gear/Tree makes them. Both are read once, on first use. */
final class Trees {
    private Trees() {}

    /** Power, and what can be improved about it, the most useful first: P force, R reach, W area, Q recharge, S speed, L how long it lasts. A power that isn't here gets no branch. */
    static final String POWERS = """
        web_swing RS web_zip RS web_shot RP web_yank RQ repulsor_blast PR repulsor_thrust S
        shield_throw P shield_charge PSQ levitate S cloak_sweep PWQ quick_dodge SQ shrink W
        grow W power_punch PQ thunderclap PRQ telekinesis R force_push PRQ cast PWR
        engulf WQ release_shadows Q ice_beam PR frost_burst PWQ photon_blade P photon_lance PRQ
        rift Q time_lock RLQ rewind Q jet_flight S afterburner SPQ missile_swarm PRQ
        auto_turret PW helper_arms PW grab_toss PRQ updraft SQ tempest PWQ laser_eyes PR
        optic_blast PRQ spirit_wave PRQ spirit_flurry P long_punch PR slingshot PSQ claw_slash PW
        pounce PSQ throwing_stars P shadow_clones Q light_fist PRQ light_dome W grapple RS
        sticky_bomb PWQ drone PW drone_strike PRQ drill PR ore_scan WQ sonic_wave PR
        bass_drop PWQ gravity_crush PWQ blast_arrow PWQ arrow_rain PQ hoverboard S kickflip SPQ
        heal_field WQ adrenaline LQ decoy RQ flashbang WLQ whip_crack PR whip_grab PRQ
        venom_spit PL toxic_cloud PWQ light_bridge Q light_hammer PWQ shrink_ray RQ grow_ray RQ
        metal_pull WQ scrap_shot PR vine_snare RLQ thorn_wall PWQ sand_blast PLR sandstorm PWQ
        mind_blast PWQ mind_control RQ hammer_throw P hammer_strike PWQ hallow WQ gods_might LQ
        ground_pound PWQ battle_cry WLQ core_bolt PRQ convergence PWQ staff_slam PWQ core_orbit P
        axe_throw P axe_strike PWQ axe_ride SP overclock WL static_gaze PLQ super_speed SP
        discharge PWQ chain_lightning PRQ volt_dash SPQ flame_aura PW fire_breath PWQ blaze_glide S
        ember_feathers PRQ flame_stream PW flame_nova PWQ sonar WLQ bubble_trap RLQ torrent S
        geyser PRQ water_jet PR tidal_wave PWQ dread WLQ shadow_step RQ shadow_bind RLQ
        moon_disc P smoke_bomb WLQ rocket_leap SQ barrier W fissure PWQ starfall PRQ
        healing_light WQ comet_flight S supernova PWQ star_shot P gravity_well PWQ chest_beam PR
        tendrils PR devour PQ piston_fist PWQ titan_slam PQ phase_strike PRQ emp_pulse WQ
        eruption PWQ heat_wave PWQ sky_strike PWQ bolt_ride SPQ crystal_spikes PWQ crystal_prison RLQ
        leg_flurry PW web_trap WQ blade_storm PWQ counter Q minigun PR barrage PRQ
        airstrike PWQ sonic_dash SPQ harpoon PRQ depth_charge PWQ tunnel_bore PQ rock_breaker PWQ
        railgun PR magnet_storm PWQ steam_burst PWQ stop_clock WLQ blade_arms PW spike_burst PWQ
        acid_spit PQ corrode PWQ hammer_arms PW goo_shield Q infect Q call_spawn Q
        cleanse WQ purge PRQ
        bifrost QR horn_call WLQ rainbow_road S raven_scout WLQ raven_harry PRQ nine_rings PQ ring_bind RLQ
        bounce_fire PQ spin_disc PQ cap_toss RPQ whirl_up SQP jump_chain P giant_rush PQ rainbow_rush PQ cloud_step Q
        grave_grip RWPL raise_dead LQ bone_throw P bend_light W dazzle LRQ reveal WLQ hang_light R
        """;

    /** Gadget, what its upgrades are made with, and the three perks of its signature branch (the first comes in two steps, then it's one of the others). */
    static final String GEAR = """
        web_shooter string STUN POISON MARK
        repulsor_gauntlet copper_ingot STUN BURN BLAST
        ricochet_shield slime_ball STUN CHAIN BLAST
        levitation_cloak feather JUMP FEATHER REGEN
        sense_mask glowstone_dust HASTE FEATHER REGEN
        size_belt brown_mushroom HASTE FEATHER JUMP
        strength_bracer blaze_powder KNOCK STUN BLAST
        gravity_glove ender_pearl PULL KNOCK WEAKEN
        spell_tome lapis_lazuli LEECH CHAIN FREEZE
        umbral_gauntlet ink_sac WEAKEN LEECH REGEN
        frost_gauntlet snowball FREEZE WEAKEN BLAST
        photon_bracer glowstone_dust MARK BURN CHAIN
        rift_bracer ender_pearl JUMP FEATHER HASTE
        chrono_gauntlet amethyst_shard HASTE REGEN FEATHER
        jet_pack blaze_powder BURN FEATHER FIREPROOF
        missile_rack gunpowder BLAST BURN MARK
        helper_arms iron_ingot STUN HASTE KNOCK
        storm_cape phantom_membrane CHAIN FEATHER STUN
        laser_visor redstone BURN MARK WEAKEN
        spirit_gauntlet amethyst_shard KNOCK LEECH BLAST
        elastic_gauntlet slime_ball KNOCK STUN JUMP
        beast_claws bone LEECH POISON JUMP
        ninja_bracer flint POISON WEAKEN HASTE
        light_ring emerald KNOCK MARK REGEN
        grapple_launcher tripwire_hook BLAST FEATHER JUMP
        tactical_visor redstone HASTE REGEN GILLS
        holo_watch gold_ingot HASTE REGEN JUMP
        drone_pack redstone MARK BURN STUN
        drill_gauntlet iron_ingot HASTE FIREPROOF KNOCK
        sonic_cannon note_block KNOCK STUN WEAKEN
        gravity_belt ender_pearl PULL FEATHER JUMP
        arrow_launcher arrow POISON BURN BLAST
        hoverboard phantom_membrane JUMP FEATHER HASTE
        medic_belt glistering_melon_slice REGEN HASTE GILLS
        holo_projector glowstone_dust HASTE REGEN FEATHER
        energy_whip blaze_powder BURN PULL STUN
        venom_gauntlet spider_eye POISON WEAKEN LEECH
        construct_gauntlet amethyst_shard KNOCK STUN BLAST
        size_blaster brown_mushroom HASTE JUMP REGEN
        magnet_gauntlet iron_ingot PULL KNOCK CHAIN
        vine_bracer vine POISON LEECH REGEN
        sand_gauntlet sand WEAKEN KNOCK STUN
        psychic_crown amethyst_shard WEAKEN PULL MARK
        mjolnir lightning_rod CHAIN STUN BLAST
        megingjord gold_ingot KNOCK HASTE REGEN
        jarngreipr iron_ingot KNOCK CHAIN STUN
        gjallarhorn gold_ingot HASTE FEATHER REGEN
        raven_mantle feather MARK FEATHER WEAKEN
        draupnir gold_ingot PULL STUN MARK
        thunder_armor lightning_rod CHAIN REGEN KNOCK
        orrery_bracer amethyst_shard MARK PULL BLAST
        core_staff amethyst_shard BLAST LEECH KNOCK
        star_diadem amethyst_shard MARK REGEN WEAKEN
        orbit_mantle amethyst_shard PULL FEATHER CHAIN
        storm_axe lightning_rod CHAIN KNOCK FEATHER
        volt_goggles copper_ingot CHAIN MARK HASTE
        dynamo_belt sugar CHAIN HASTE STUN
        shock_gauntlet copper_ingot CHAIN STUN BLAST
        ember_mask coal BURN FIREPROOF WEAKEN
        blaze_wings blaze_powder BURN FIREPROOF FEATHER
        flame_gauntlet blaze_powder BURN FIREPROOF BLAST
        tide_mask prismarine_crystals HASTE GILLS REGEN
        current_belt prismarine_shard KNOCK GILLS HASTE
        tide_gauntlet prismarine_shard KNOCK FREEZE GILLS
        dusk_hood phantom_membrane HASTE FEATHER REGEN
        shadow_cape phantom_membrane WEAKEN FEATHER JUMP
        moon_launcher flint MARK POISON WEAKEN
        bulwark_helm iron_ingot REGEN FIREPROOF HASTE
        jump_pack gunpowder JUMP FEATHER BLAST
        barrier_gauntlet emerald KNOCK STUN REGEN
        star_circlet amethyst_shard MARK REGEN BURN
        comet_mantle amethyst_shard BURN FEATHER FIREPROOF
        nebula_glove amethyst_shard PULL CHAIN MARK
        mech_sentry iron_ingot STUN FIREPROOF BLAST
        mech_case iron_ingot STUN HASTE KNOCK
        mech_parts iron_ingot CHAIN HASTE FEATHER
        mech_nano amethyst_shard REGEN LEECH GILLS
        symbiote_suit ink_sac LEECH REGEN WEAKEN
        titan_suit iron_ingot KNOCK STUN FIREPROOF
        phantom_suit phantom_membrane WEAKEN FEATHER LEECH
        magma_suit magma_cream BURN BLAST GILLS
        storm_suit copper_ingot CHAIN STUN FEATHER
        crystal_suit amethyst_shard FREEZE MARK REGEN
        weaver_suit string POISON STUN JUMP
        ronin_suit iron_ingot LEECH KNOCK HASTE
        arsenal_suit gunpowder BLAST BURN MARK
        skyhawk_suit feather MARK FEATHER BLAST
        leviathan_suit prismarine_shard PULL GILLS FREEZE
        excavator_suit iron_ingot HASTE FIREPROOF KNOCK
        railgun_suit redstone MARK CHAIN PULL
        clockwork_suit copper_ingot BURN HASTE STUN
        rampage_symbiote redstone LEECH WEAKEN REGEN
        blight_symbiote slime_ball POISON WEAKEN LEECH
        brute_symbiote slime_ball KNOCK STUN REGEN
        hive_symbiote honeycomb REGEN HASTE JUMP
        bone_suit bone LEECH WEAKEN KNOCK
        prism_halo glowstone_dust MARK REGEN HASTE
        pinwheel_cap feather FEATHER HASTE JUMP
        jumper_belt slime_ball JUMP KNOCK REGEN
        bounce_glove blaze_powder BURN KNOCK BLAST
        cloud_pack feather FEATHER JUMP REGEN
        remedy_symbiote ghast_tear REGEN LEECH GILLS
        """;
}
