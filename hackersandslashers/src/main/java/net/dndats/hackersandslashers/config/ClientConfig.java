package net.dndats.hackersandslashers.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class ClientConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.EnumValue<StealthoMeterStyle> STEALTHO_METER_STYLE;
    public static final ModConfigSpec.BooleanValue ENABLE_HEALTH_BAR;
    public static final ModConfigSpec.BooleanValue ENABLE_DAMAGE_NUMBERS;
    public static final ModConfigSpec.BooleanValue ENABLE_COMBAT_HUD;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HUD_ELEMENT_OFFSETS;

    public static final ModConfigSpec.BooleanValue ENABLE_CUSTOM_DAMAGE_FLASH;

    public static final ModConfigSpec.IntValue DAMAGE_FLASH_CRITICAL_HIT;
    public static final ModConfigSpec.IntValue DAMAGE_FLASH_FIRE;
    public static final ModConfigSpec.IntValue DAMAGE_FLASH_MAGIC;
    public static final ModConfigSpec.IntValue DAMAGE_FLASH_DEFAULT;

    public static final ModConfigSpec.BooleanValue ENABLE_CRITICAL_BURST;
    public static final ModConfigSpec.BooleanValue ENABLE_SPEEDLINES;

    public static final ModConfigSpec.DoubleValue FIRST_PERSON_ANIMATION_FOV;

    public static final ModConfigSpec.BooleanValue DEBUG_MOB_DETECTION;

    static {
        ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

        BUILDER.push("UI");
        STEALTHO_METER_STYLE = BUILDER.defineEnum("stealtho_meter_style", StealthoMeterStyle.CROSSHAIR);
        ENABLE_HEALTH_BAR = BUILDER.define("enable_health_bar", false);
        ENABLE_DAMAGE_NUMBERS = BUILDER.define("enable_damage_numbers", true);
        ENABLE_COMBAT_HUD = BUILDER
                .comment("Whether to display the weapon Combat HUD when holding a combat item.")
                .define("enable_combat_hud", true);
        HUD_ELEMENT_OFFSETS = BUILDER
                .comment("Per-element HUD layout offsets formatted as 'namespace:id=x,y' relative to screen center/bottom.")
                .defineListAllowEmpty(
                        "hud_element_offsets",
                        List.of(),
                        () -> "",
                        entry -> entry instanceof String s && s.contains("=")
                );
        BUILDER.pop();

        BUILDER.push("Visuals");
        ENABLE_CUSTOM_DAMAGE_FLASH = BUILDER.define("enable_custom_damage_flash", true);
        FIRST_PERSON_ANIMATION_FOV = BUILDER
                .comment("Field of View used when rendering player model during first-person animations.")
                .defineInRange("first_person_animation_fov", 100.0D, 30.0D, 150.0D);

        BUILDER.push("Damage Flash Colors");
        DAMAGE_FLASH_CRITICAL_HIT = BUILDER.defineInRange("critical_hit", 0xDFD7FC, 0x000000, 0xFFFFFF);
        DAMAGE_FLASH_FIRE = BUILDER.defineInRange("fire", 0xFF7C17, 0x000000, 0xFFFFFF);
        DAMAGE_FLASH_MAGIC = BUILDER.defineInRange("magic", 0xF833FF, 0x000000, 0xFFFFFF);
        DAMAGE_FLASH_DEFAULT = BUILDER.defineInRange("default", 0xFFE97D, 0x000000, 0xFFFFFF);
        BUILDER.pop();

        BUILDER.push("Combat Particles");
        ENABLE_CRITICAL_BURST = BUILDER.define("enable_critical_burst", true);
        ENABLE_SPEEDLINES = BUILDER.define("enable_speedlines", true);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.push("Debug");
        DEBUG_MOB_DETECTION = BUILDER.define("debug_mob_detection", false);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }
}
