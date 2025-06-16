package net.dndats.hackersandslashers.config;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@Config(name = "client")
public class ClientConfig implements ConfigData {

    @ConfigEntry.Gui.Tooltip
    public StealthoMeterStyle stealtho_meter_style = StealthoMeterStyle.CROSSHAIR;

    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.ColorPicker
    public int critical_effect_color = 0xFFD9D9FF;

    @ConfigEntry.Gui.Tooltip
    public boolean enable_critical_burst = true;

    @ConfigEntry.Gui.Tooltip
    public boolean debug_mob_detection = false;

}
