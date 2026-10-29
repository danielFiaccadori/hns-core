package net.dndats.hackersandslashers.config;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ServerConfig {
    public static final ModConfigSpec SPEC;

    // Module Toggles
    public static final ModConfigSpec.BooleanValue ENABLE_STEALTH_SYSTEM;
    public static final ModConfigSpec.BooleanValue ENABLE_PARRY_SYSTEM;
    public static final ModConfigSpec.BooleanValue ENABLE_BASH_SYSTEM;
    public static final ModConfigSpec.BooleanValue ENABLE_EXPERIMENTAL_MOB_COMBAT;

    // Critical Hit Settings
    public static final ModConfigSpec.BooleanValue DISABLE_DEFAULT_CRITICAL;
    public static final ModConfigSpec.BooleanValue ENABLE_HEADSHOT;
    public static final ModConfigSpec.BooleanValue ENABLE_RIPOSTE;
    public static final ModConfigSpec.BooleanValue ENABLE_SNEAK_ATTACK;


    // Aggro Settings
    public static final ModConfigSpec.DoubleValue AGGRO_LEADER_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue TAUNT_APPLIED_WEIGHT;
    public static final ModConfigSpec.DoubleValue DAMAGE_ABSORBED_WEIGHT;
    public static final ModConfigSpec.DoubleValue DAMAGE_DEALT_WEIGHT;
    public static final ModConfigSpec.DoubleValue HEALING_DONE_WEIGHT;
    public static final ModConfigSpec.DoubleValue EFFECT_APPLIED_WEIGHT;
    public static final ModConfigSpec.DoubleValue DEFAULT_PER_TICK_THREAT_DECAY;

    // AI Settings
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ATTRACTIVE_SOUNDS;
    
    // Parry System
    public static final ModConfigSpec.ConfigValue<String> PARRY_STAGGER_MODE;
    public static final ModConfigSpec.IntValue BASE_PARRY_COOLDOWN_REDUCTION;
    public static final ModConfigSpec.BooleanValue SHOULD_PARRY_OVERRIDE_USABLE_ITEMS;
    public static final ModConfigSpec.BooleanValue SHOULD_PARRY_DEFLECT_PROJECTILES;
    public static final ModConfigSpec.BooleanValue SHOULD_PARRY_FAIL;

    // Bash System
    public static final ModConfigSpec.DoubleValue BASE_BASH_STRENGTH;
    public static final ModConfigSpec.IntValue BASH_SLOWNESS_DURATION_TICKS;
    public static final ModConfigSpec.BooleanValue SHOULD_BASH_APPLY_SLOWNESS;
    public static final ModConfigSpec.BooleanValue SHOULD_BASH_DEAL_DAMAGE;

    // Miscellaneous
    public static final ModConfigSpec.BooleanValue ENABLE_CUSTOM_CRITICAL_SOUNDS;

    public static Set<String> mobSoundWhitelistSet = Set.of();

    static {
        ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        BUILDER.comment("Hey there :D Having balancement issues?\n" +
                        "Join our Discord for help:\n\n" +
                        "https://discord.gg/fvCuvYsB6C\n\n" +
                        "Additional configs for better and modular\n" +
                        "features will be added in the future, with\n" +
                        "many configs for modpack creators!\n\n" +
                        "🔹 HACKERS 'N SLASHERS CONFIGS 🔹\n\n" +
                        "⚙ Module Toggles")
               .push("Module Toggles");
        
        ENABLE_STEALTH_SYSTEM = BUILDER.define("enable_stealth_system", true);
        ENABLE_PARRY_SYSTEM = BUILDER.define("enable_parry_system", true);
        ENABLE_BASH_SYSTEM = BUILDER.define("enable_bash_system", true);
        ENABLE_EXPERIMENTAL_MOB_COMBAT = BUILDER.define("enable_experimental_mob_combat", false);
        BUILDER.pop();

        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "⚔ Critical Hit Settings")
               .push("Critical Hit Settings");
        DISABLE_DEFAULT_CRITICAL = BUILDER.define("disable_default_critical", true);
        ENABLE_HEADSHOT = BUILDER.define("enable_headshot", true);
        ENABLE_RIPOSTE = BUILDER.define("enable_riposte", true);
        ENABLE_SNEAK_ATTACK = BUILDER.define("enable_sneak_attack", true);
        BUILDER.pop();


        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "⚔ Aggro Settings\n\n" +
                        "• Damage dealt/status/absorbed = threat weights\n" +
                        "• Aggro leader = initial attacker bonus\n\n" +
                        "The higher the value, the more this parameter will be effective in\n" +
                        "pulling a mob aggro\n\n" +
                        "⚠ Healing done applies to each HP restored")
               .push("Aggro Settings");
        AGGRO_LEADER_MULTIPLIER = BUILDER.defineInRange("aggro_leader_multiplier", 2.0, 0.0, 100.0);
        TAUNT_APPLIED_WEIGHT = BUILDER.defineInRange("taunt_applied_weight", 5.0, 0.0, 100.0);
        DAMAGE_ABSORBED_WEIGHT = BUILDER.defineInRange("damage_absorbed_weight", 0.5, 0.0, 100.0);
        DAMAGE_DEALT_WEIGHT = BUILDER.defineInRange("damage_dealt_weight", 1.0, 0.0, 100.0);
        HEALING_DONE_WEIGHT = BUILDER.defineInRange("healing_done_weight", 0.25, 0.0, 100.0);
        EFFECT_APPLIED_WEIGHT = BUILDER.defineInRange("effect_applied_weight", 1.0, 0.0, 100.0);
        
        BUILDER.comment("⚔ Threat generation values\n\n" +
                        "• Tick decay = threat fade rate")
               .push("Threat generation values");
        DEFAULT_PER_TICK_THREAT_DECAY = BUILDER.defineInRange("default_per_tick_threat_decay", 0.01, 0.0, 1.0);
        BUILDER.pop(2);

        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "👁 AI Settings")
               .push("AI Settings");
        ATTRACTIVE_SOUNDS = BUILDER.defineList("attractive_sounds", List.of(
                "minecraft:block.wooden_door.open",
                "minecraft:block.wooden_door.close",
                "minecraft:block.iron_door.open",
                "minecraft:block.iron_door.close",
                "minecraft:block.trapdoor.open",
                "minecraft:block.trapdoor.close",
                "minecraft:block.fence_gate.open",
                "minecraft:block.fence_gate.close",
                "minecraft:block.lever.click",
                "minecraft:block.stone_button.click_on",
                "minecraft:block.stone_button.click_off",
                "minecraft:block.wooden_button.click_on",
                "minecraft:block.wooden_button.click_off",
                "minecraft:block.chest.open",
                "minecraft:block.chest.close",
                "minecraft:block.ender_chest.open",
                "minecraft:block.ender_chest.close"
        ), obj -> obj instanceof String);
        BUILDER.pop();

        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "🛡️ Parry System\n\n" +
                        "Modes: (DEFAULT, MISSING-HEALTH, DISABLED)\n" +
                        "⚠ DISABLED disables stun and riposte")
               .push("Parry System");
        PARRY_STAGGER_MODE = BUILDER.define("parry_stagger_mode", "DEFAULT");
        BASE_PARRY_COOLDOWN_REDUCTION = BUILDER.defineInRange("base_parry_cooldown_reduction", 0, 0, 1000);
        SHOULD_PARRY_OVERRIDE_USABLE_ITEMS = BUILDER.define("should_parry_override_usable_items", false);
        SHOULD_PARRY_DEFLECT_PROJECTILES = BUILDER.define("should_parry_deflect_projectiles", true);
        SHOULD_PARRY_FAIL = BUILDER.define("should_parry_fail", true);
        BUILDER.pop();

        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "🛡️ Bash System\n" +
                        "(cooldown ≥ 10 ticks)")
               .push("Bash System");
        BASE_BASH_STRENGTH = BUILDER.defineInRange("base_bash_strength", 0.25, 0.0, 10.0);
        BASH_SLOWNESS_DURATION_TICKS = BUILDER.defineInRange("bash_slowness_duration_ticks", 60, 0, 1200);
        SHOULD_BASH_APPLY_SLOWNESS = BUILDER.define("should_bash_apply_slowness", true);
        SHOULD_BASH_DEAL_DAMAGE = BUILDER.define("should_bash_deal_damage", true);
        BUILDER.pop();

        BUILDER.comment("────────────────────────────────────────────────────────────────\n\n" +
                        "⚙ Miscellaneous")
               .push("Miscellaneous");
        ENABLE_CUSTOM_CRITICAL_SOUNDS = BUILDER.define("enable_custom_critical_sounds", true);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private static String getSoundKey(SoundEvent soundEvent) {
        ResourceLocation location = BuiltInRegistries.SOUND_EVENT.getKey(soundEvent);
        if (location == null) return "";
        return location.toString();
    }

    public static boolean isSoundAllowed(SoundEvent soundEvent) {
        return mobSoundWhitelistSet.contains(getSoundKey(soundEvent));
    }

    public static void bake() {
        mobSoundWhitelistSet = new HashSet<>((List<String>) ATTRACTIVE_SOUNDS.get());
    }
}
