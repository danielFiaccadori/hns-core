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
            report your issue on Discord!
            
            https://discord.gg/fvCuvYsB6C
            
            ============================
             ⚔ Critical Hit Multipliers
            ============================
            
            """)

    public boolean enable_headshot = true;

    public boolean enable_riposte = true;

    public boolean enable_sneaky_attack = true;

    public float base_riposte_multiplier = 1.25F;

    public float base_sneaky_attack_multiplier = 1.85F;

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

    @Comment("(format: 'mod_id:mob_id, ...')")
    public String true_vision_mobs = "minecraft:enderman, minecraft:warden, minecraft:spider";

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
            
            • Damage dealt: increases the aggro priority of damaging players
            • Status effects: increase the aggro priority of applied debuffs
            • Player action: increase the aggro priority of player interactions (example: using a healing spellbook :D)
            • Damage absorbed: increase the aggro passively of player armor damage absorption
            
            Aggro leader: the person that attacked the mob initially, that generates bonus threat
            (setting to 1 will remove the aggro leader multiplier)
            
            """)

    public double aggro_leader_bonus_multiplier = 1.25;
    public double damage_dealt_weight = 1.5;
    public double status_effect_applied_weight = 1.25;
    public double player_action_weight = 1;
    public double damage_absorbed_weight = 0.25;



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
            """)

    public int base_parry_cooldown = 10;
    public boolean should_parry_override_usable_items = false;

    @Comment("""
            
            ========================
             ⚔ Bash System settings
            ========================
            
            (cooldown has a min value of 10 ticks)
            """)

    public int base_bash_cooldown = 20;
    public float base_bash_strength = 0.25F;
    public boolean should_bash_deal_damage = true;

    @Comment("""
            
            =================
             ⚙ Miscellaneous
            =================
            
            """)

    public int mob_fov = 90;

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
