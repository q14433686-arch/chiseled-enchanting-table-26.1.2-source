package enchantment_fusion.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side bounds for known integer-valued signature parameters, including one
 * optional datapack field. Keep in sync with signatureInt call-site clamps; exact
 * signature IDs avoid changing unrelated datapack fields with the same leaf name.
 */
final class SignatureConfigBounds {
    record Bounds(int min, int max) {}
    private static final Map<String, Bounds> BOUNDS = build();

    private SignatureConfigBounds() {}

    static Bounds forPath(List<String> path) {
        if (path.size() != 3 || !path.get(0).equals("signatures")) return null;
        return BOUNDS.get(path.get(1) + ":" + path.get(2));
    }

    private static Map<String, Bounds> build() {
        Map<String, Bounds> map = new HashMap<>();
        register(map, 0, 2,
            "armor_shatter:crater_radius");
        register(map, 0, 10,
            "overdraw_snipe:draw_ticks_per_level", "bamboo_split_momentum:reload_ticks_per_enemy_per_level");
        register(map, 0, 19,
            "overdraw_snipe:maximum_draw_credit_ticks");
        register(map, 0, 20,
            "pyro_thorns:retaliation_wear", "bamboo_split_momentum:reload_credit_cap");
        register(map, 0, 25,
            "raging_hook:school_reduction_per_level_percent");
        register(map, 0, 50,
            "swift_draw_burst:arrow_bonus_percent_per_stack_and_level", "midas_cleave:chance_per_level_percent");
        register(map, 0, 75,
            "raging_hook:school_base_reduction_percent", "raging_hook:school_max_reduction_percent");
        register(map, 0, 90,
            "midas_cleave:chance_base_percent");
        register(map, 0, 100,
            "overflow_plating:growth_chance_percent", "furnace_aegis:fire_conversion_percent",
            "reactive_plate:protection_conversion_percent", "kinetic_payback:knockback_per_level_percent",
            "tidal_double_catch:bite_extension_ticks");
        register(map, 1, 3,
            "armor_shatter:crater_depth");
        register(map, 1, 10,
            "swift_draw_burst:load_capacity", "tenacious_reserve:charge_capacity");
        register(map, 1, 20,
            "soul_cocoon:pressure_hits", "wildfire_arc:ignition_seconds",
            "soulburn_detonate:step_delay_ticks", "soulburn_detonate:ignition_seconds",
            "pyro_thorns:ignition_seconds", "cinder_backlash:ignition_seconds");
        register(map, 1, 30,
            "cinder_backlash:contact_reach_tenths");
        register(map, 1, 32,
            "vein_peel:slice_extra_per_level", "velvet_shear:line_blocks_per_level");
        register(map, 1, 40,
            "soulburn_detonate:first_delay_ticks");
        register(map, 1, 50,
            "cyclone_repulse:pull_force_hundredths", "gale_vortex:pull_force_hundredths",
            "overflow_plating:growth_per_thousand", "eternal_bowstring:echo_wear_cost");
        register(map, 1, 64,
            "smelt_fortune:payout_per_break", "tenacious_reserve:saved_wear_per_charge");
        register(map, 1, 100,
            "self_healing_lattice:rescue_percent", "armor_shatter:crater_min_impact",
            "furnace_aegis:wear_per_damage");
        register(map, 1, 128,
            "kinetic_payback:counter_radius_cap");
        register(map, 1, 200,
            "meteor_streak:vortex_lifetime_ticks", "searing_counter:heat_cap",
            "searing_counter:heat_required", "crystal_snare:control_ticks",
            "eternal_bowstring:echo_damage_percent", "momentum_vault:control_ticks");
        register(map, 1, 256,
            "smelt_fortune:bank_cap_per_item", "vein_peel:slice_extra_cap",
            "velvet_shear:line_blocks_cap", "self_healing_lattice:conversion_xp_cap");
        register(map, 1, 400,
            "threading_needle:repeat_window_ticks", "momentum_vault:candidate_ticks",
            "crystal_snare:candidate_ticks");
        register(map, 1, 1_000,
            "armor_shatter:crater_min_damage", "kinetic_payback:counter_threshold_health",
            "kinetic_payback:counter_radius_tenths", "kinetic_payback:counter_damage_tenths",
            "kinetic_payback:counter_damage_cap");
        register(map, 1, 1_024,
            "kinetic_payback:counter_target_cap");
        register(map, 1, 1_200,
            "kinetic_payback:counter_window_ticks", "phantom_assassin_step:energy_capacity_ticks",
            "midas_cleave:stance_cooldown_ticks");
        register(map, 1, 10_000,
            "self_healing_lattice:rescue_durability_cap");
        register(map, 5, 40,
            "explosive_flare_arrow:barrier_radius_tenths");
        register(map, 5, 60,
            "wildfire_arc:half_length_tenths");
        register(map, 5, 200,
            "cinder_backlash:target_cooldown_ticks");
        register(map, 10, 60,
            "blight_halo:web_range_tenths", "soul_cocoon:burst_range_tenths",
            "cyclone_repulse:radius_tenths", "gale_vortex:radius_tenths");
        register(map, 10, 100,
            "soulburn_detonate:link_range_tenths");
        register(map, 10, 120,
            "searing_counter:wave_range_tenths");
        register(map, 10, 200,
            "gale_vortex:burst_force_hundredths", "meteor_streak:landing_wait_ticks");
        register(map, 10, 300,
            "hamstring_rend:opening_ticks");
        register(map, 10, 400,
            "cyclone_repulse:lifetime_ticks", "gale_vortex:lifetime_ticks");
        register(map, 20, 160,
            "radiant_shockwave:blade_range_tenths");
        register(map, 20, 400,
            "neurotoxin_bleed:thread_ticks", "blight_halo:web_lifetime_ticks",
            "wildfire_arc:lifetime_ticks");
        register(map, 20, 600,
            "hamstring_rend:mark_ticks", "cinder_backlash:curtain_lifetime_ticks");
        register(map, 20, 1_200,
            "sanctified_execute:weakness_ticks", "radiant_shockwave:charge_ticks",
            "soul_cocoon:cocoon_lifetime_ticks", "soulburn_detonate:fuse_lifetime_ticks",
            "swift_draw_burst:load_lifetime_ticks", "overdraw_snipe:draw_credit_lifetime_ticks",
            "searing_counter:heat_lifetime_ticks", "pyro_thorns:mark_lifetime_ticks",
            "soul_crawl_slip:form_window_ticks", "soul_crawl_slip:crawl_duration_ticks",
            "raging_hook:school_lifetime_ticks", "midas_cleave:stance_ticks",
            "eternal_bowstring:echo_lifetime_ticks", "bamboo_split_momentum:reload_credit_lifetime_ticks");
        register(map, 20, 12_000,
            "tenacious_reserve:reserve_lifetime_ticks");
        register(map, 20, 72_000,
            "phantom_assassin_step:energy_lifetime_ticks");
        register(map, 30, 120,
            "neurotoxin_bleed:thread_range_tenths");
        register(map, 100, 500,
            "overflow_plating:growth_cap_percent");
        return Map.copyOf(map);
    }

    private static void register(Map<String, Bounds> map, int min, int max, String... keys) {
        if (min > max) throw new IllegalArgumentException("Inverted signature bounds");
        Bounds value = new Bounds(min, max);
        for (String key : keys) {
            if (map.putIfAbsent(key, value) != null) throw new IllegalArgumentException("Duplicate signature bounds: " + key);
        }
    }
}
