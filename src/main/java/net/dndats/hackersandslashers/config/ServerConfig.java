package net.dndats.hackersandslashers.config;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.cloth.clothconfig.shadowed.blue.endless.jankson.Comment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Config(name = "server")
public class ServerConfig implements ConfigData {

    @Comment("""
            
            Hey there :D are you having problems with balancement?
            If those configs aren't sufficient, feel free to 
            report your issue on our Discord!
            
            https://discord.gg/fvCuvYsB6C
            
            
                                                   ===============================
                                                    ⚙ INDIVIDUAL MODULES SETTINGS
                                                   ===============================
            
                                        >> HERE, YOU CAN DISABLE EACH MOD'S SYSTEM AS YOU WISH <<
                                        
                                        
            The mod should work properly with individual systems disabled,
            this makes it modular, and customizable for each type of modpack.
            
            ⚠ Dynamic Targeting and Improved AI is currently part of the STEALTH SYSTEM,
             so it needs to be active in order to work properly(working on it)!
             
            ⚠ Critical system depends on some systems to work
            
            """)

    public boolean enable_stealth_system = true;
    public boolean enable_parry_system = true;
    public boolean enable_bash_system = true;
    public boolean enable_custom_critical_system = true;

    @Comment("""
          
                                                      =========================
                                                       ⚔ Critical Hit Settings
                                                      =========================
            
            """)

    public boolean enable_headshot = true;
    public boolean enable_riposte = true;
    public boolean enable_sneaky_attack = true;
    public float base_riposte_multiplier = 1.25F;
    public float base_sneaky_attack_multiplier = 1.5F;
    public float base_headshot_multiplier = 1.75F;

    @Comment("Enables weapon type-based critical multipliers")
    public boolean enable_additional_multipliers = true;

    @Comment("""
            
            
                                                    ============================
                                                     👁 Stealth System settings 
                                                    ============================
            
            
            Allowed difficulties -> (DEFAULT, MEDIUM, HARD)
            """)

    public String stealth_difficulty = "DEFAULT";
    public boolean armor_impact_stealthiness = true;
    public boolean invisibility_impact_stealthiness = true;

    @Comment("""
             (format: 'mod_id:mob_id, ...')
             
             True vision mobs: mobs that can see the player even if they are stealthy (you can use this for balancement/playability purposes)
             """)
    public String true_vision_mobs = "minecraft:enderman, minecraft:warden, minecraft:spider, minecraft:wither, minecraft:ender_dragon";

    /**
     * Checks if a given entity is blacklisted from stealth interactions.
     *
     * @param entity The entity to check.
     * @return True if the entity is in the stealth blacklist, false otherwise.
     */

    public boolean hasTrueVision(Entity entity) {
        return parseBlacklist(true_vision_mobs).contains(getEntityRegistryKey(entity));
    }

    @Comment(value = """
            
                                                        ==================
                                                         ⚔ Aggro settings
                                                        ==================
                                                        
                        
            • Damage dealt weight: increases the aggro priority of damaging players
            • Status effect applied weight: increase the aggro priority of players applying debuffs
            • Damage absorbed weight: increase the aggro priority of the passive player armor damage absorption threat generation
            
            Aggro leader: the person that attacked the mob initially, that generates bonus threat
            (setting to 1 will remove the aggro leader multiplier and also will make the aggro system
            to be based on the highest threat generated)
            
            Multipliers/weights:
            """)

    public double aggro_leader_multiplier = 1.25;
    public double status_effect_applied_weight = 1.25;
    public double damage_dealt_weight = 1;
    public double damage_absorbed_weight = 0.25;

    @Comment(value = """
            
            Those numbers are the amount of threat generated per action or interaction
            
            • Player interaction base value: base amount of threat generated by player interactions with other players
            • Player action base value: base amount of threat generated by player actions, like blocking, parrying or bashing
            • Player action bonus value multiplier: bonus value based on player max health and armor
            • Default tick threat decay: amount of threat decay per tick
            
            The "action value" has a bonus value based on this formula:
            (Player max health + Player armor) * Player action bonus value multiplier
            
            Values:
            """)

    public double player_interaction_base_value = 5;
    public double player_action_base_value = 5;
    public double player_action_bonus_value_multiplier = 0.25;
    public double default_per_tick_threat_decay = 0.1;

    @Comment("""
            
                                                        ================
                                                         👁 AI settings
                                                        ================
            
            """)

    public boolean should_mobs_patrol = true;
    public boolean should_mobs_listen_player_actions = true;
    public boolean should_mobs_listen_player_interactions = true;
    public boolean should_mobs_alert_others = true;

    public int mobs_listening_radius = 6;
    public int mobs_alert_others_radius = 12;

    @Comment("(format: 'mod_id:mob_id, ...')")
    public String patrol_blacklist = "minecraft:enderman, minecraft:warden";

    /**
     * Checks if a given entity is blacklisted from patrolling.
     *
     * @param entity The entity to check.
     * @return True if the entity is in the patrol blacklist, false otherwise.
     */
    public boolean isPatrolBlacklisted(Entity entity) {
        return parseBlacklist(patrol_blacklist).contains(getEntityRegistryKey(entity));
    }

    @Comment("""
            
                                                    =========================
                                                     ⚔ Parry System settings
                                                    =========================
            
            (cooldown has a min value of 10 ticks)
            
            Allowed modes -> (DEFAULT, MISSING-HEALTH, DISABLED)
            Warning! Setting to "Disabled" will make the parry not to stun anymore, also disabling the Riposte critical
            """)

    public String parry_stun_mode = "DEFAULT";
    public int base_parry_cooldown = 40;
    public int stun_duration_ticks = 12;
    public boolean should_parry_override_usable_items = false;
    public boolean should_parry_deflect_projectiles = true;

    @Comment("""
            
                                                    ========================
                                                     ⚔ Bash System settings
                                                    ========================
            
            (cooldown has a min value of 10 ticks)
            """)

    public int base_bash_cooldown = 20;
    public float base_bash_strength = 0.25F;
    public int bash_slowness_duration = 60;
    public boolean should_bash_apply_slowness = true;
    public boolean should_bash_deal_damage = true;

    @Comment("""
            
                                                        =================
                                                         ⚙ Miscellaneous
                                                        =================
            
            """)

    public int mob_fov = 90;
    public boolean enable_custom_critical_sounds = true;

    // ==========================
    // Helper Methods
    // ==========================

    /**
     * Parses a comma-separated blacklist string into a Set of registry keys.
     *
     * @param blacklistStr The blacklist string to parse.
     * @return A Set of entity registry keys.
     */
    private Set<String> parseBlacklist(String blacklistStr) {
        return Arrays.stream(blacklistStr.split("\\s*,\\s*"))
                .collect(Collectors.toSet());
    }

    /**
     * Retrieves the registry key for a given entity.
     *
     * @param entity The entity to retrieve the registry key for.
     * @return The entity's registry key as a string.
     */
    private String getEntityRegistryKey(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
    }
}
