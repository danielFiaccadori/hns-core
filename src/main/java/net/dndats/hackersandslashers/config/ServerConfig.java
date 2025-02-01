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

    @Comment("Changes the base riposte critical multiplier:")
    public float base_riposte_multiplier = 1.25F;

    @Comment("Changes the base sneaky attack critical multiplier:")
    public float base_sneaky_attack_multiplier = 1.5F;

    @Comment("Changes the base headshot critical multiplier:")
    public float base_headshot_multiplier = 1.75F;

    @Comment("\nDisables the weapon type based critical modifier:")
    public boolean enable_additional_multipliers = true;

    @Comment("\nSets mobs field of view: ")
    public int mob_fov = 90;

    @Comment("\nShould armor impact in stealthiness?")
    public boolean armor_impact_stealthiness = true;

    @Comment("Should mobs patrol when detect suspicious action? (also baiting system)")
    public boolean should_mobs_patrol = true;

    // Used to validate the stealth blacklist
    public boolean isPatrolBlacklisted(Entity entity) {
        String mobRegistry = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        Set<String> blacklist = Arrays.stream(patrol_blacklist.split("\\s*,\\s*"))
                .collect(Collectors.toSet());
        return blacklist.contains(mobRegistry);
    }

    @Comment("Mob patrol blacklist(format = 'mod_id:mob_id, '):")

    public String patrol_blacklist = "minecraft:enderman";
    @Comment("\nStealth system difficulty(DEFAULT, MEDIUM, HARD)")
    public String stealth_difficulty = "DEFAULT";

    // Used to validate the stealth blacklist
    public boolean isStealthBlacklisted(Entity entity) {
        String mobRegistry = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        Set<String> blacklist = Arrays.stream(stealth_blacklist.split("\\s*,\\s*"))
                .collect(Collectors.toSet());
        return blacklist.contains(mobRegistry);
    }

    @Comment("\nMob stealth blacklist(format = 'mod_id:mob_id, '):")
    public String stealth_blacklist = "minecraft:enderman, minecraft:warden, minecraft:spider";

}
