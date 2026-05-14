package net.dndats.hackersandslashers.config;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@Config(name = "client")
public class ClientConfig implements ConfigData {

    // --- ABA: INTERFACE (UI) ---
    @ConfigEntry.Category("ui")
    @ConfigEntry.Gui.Tooltip
    public StealthoMeterStyle stealtho_meter_style = StealthoMeterStyle.CROSSHAIR;

    // --- ABA: VISUAIS DE COMBATE ---
    @ConfigEntry.Category("visuals")
    @ConfigEntry.Gui.Tooltip
    public boolean enable_custom_damage_flash = true;

    @ConfigEntry.Category("visuals")
    @ConfigEntry.Gui.CollapsibleObject
    public DamageFlashColors damage_flash_colors = new DamageFlashColors();

    @ConfigEntry.Category("visuals")
    @ConfigEntry.Gui.CollapsibleObject
    public CombatParticles combat_particles = new CombatParticles();

    // --- ABA: DEBUG ---
    @ConfigEntry.Category("debug")
    @ConfigEntry.Gui.Tooltip
    public boolean debug_mob_detection = false;

    // =========================================
    // CLASSES AGRUPADORAS (COLLAPSIBLE OBJECTS)
    // =========================================

    public static class DamageFlashColors {
        @ConfigEntry.Gui.Tooltip
        @ConfigEntry.ColorPicker(allowAlpha = false)
        public int CRITICAL_HIT = 0xDFD7FC;

        @ConfigEntry.Gui.Tooltip
        @ConfigEntry.ColorPicker(allowAlpha = false)
        public int FIRE = 0xFF7C17;

        @ConfigEntry.Gui.Tooltip
        @ConfigEntry.ColorPicker(allowAlpha = false)
        public int MAGIC = 0xF833FF;

        @ConfigEntry.Gui.Tooltip
        @ConfigEntry.ColorPicker(allowAlpha = false)
        public int DEFAULT = 0xFFE97D;
    }

    public static class CombatParticles {
        @ConfigEntry.Gui.Tooltip
        public boolean enable_attack_particles = true;

        @ConfigEntry.Gui.Tooltip
        public boolean enable_critical_burst = true;
    }
}