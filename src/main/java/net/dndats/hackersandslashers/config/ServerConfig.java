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

    @Comment("\nHow many ticks does takes for the server update the stealth level (low numbers can cause performance issues):")
    public int scheduled_tracker_timing= 5;

    @Comment("\nChanges the Stealth system environmental weights:")
    public int IS_INVISIBLE_WEIGHT = 80;
    public int IS_BEHIND_WEIGHT = 70;
    public int SPRINTING_WEIGHT = 60;
    public int ON_BUSH_WEIGHT = 60;
    public int LAST_ATTACKER_WEIGHT = 50;
    public int IN_SIGHT_WEIGHT = 40;
    public int RAINING_WEIGHT = 20;
    public int MOVING_WEIGHT = 10;
    public int CROUCHING_WEIGHT = 25;

    // Used to validate the stealth blacklist
    public boolean isBlacklisted(Entity entity) {
        String mobRegistry = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        Set<String> blacklist = Arrays.stream(stealth_blacklist.split("\\s*,\\s*"))
                .collect(Collectors.toSet());
        return blacklist.contains(mobRegistry);
    }

    @Comment("\nMob stealth blacklist(format = 'mod_id:mob_id, '):")
    public String stealth_blacklist = "minecraft:enderman, minecraft:warden, minecraft:spider";

}
