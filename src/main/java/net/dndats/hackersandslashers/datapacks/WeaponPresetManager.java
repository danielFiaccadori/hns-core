package net.dndats.hackersandslashers.datapacks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.EnumMap;
import java.util.Map;

public class WeaponPresetManager {

    private static final Map<WeaponStyle, WeaponStatOverride> PRESETS = new EnumMap<>(WeaponStyle.class);
    private static final Gson GSON = new Gson();

    public static void loadPresets(ResourceManager manager) throws IOException {
        PRESETS.clear();
        HackersAndSlashers.LOGGER.info("Loading Weapon Presets...");

        for (WeaponStyle style : WeaponStyle.values()) {
            if (style == WeaponStyle.UNKNOWN) continue;

            String path = "presets/" + style.getPresetJsonName() + ".json";
            ResourceLocation location = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, path);
            var resource = manager.getResource(location);

            if (resource.isPresent()) {
                try (var reader = new InputStreamReader(resource.get().open())) {
                    JsonObject json = GSON.fromJson(reader, JsonObject.class);
                    WeaponStatOverride stats = WeaponStatOverride.fromJson(json);
                    PRESETS.put(style, stats);
                }
            } else {
                HackersAndSlashers.LOGGER.warn("Missing preset file for style {}: {}", style, path);
            }
        }

        if (PRESETS.containsKey(WeaponStyle.SWORD)) {
            PRESETS.put(WeaponStyle.UNKNOWN, PRESETS.get(WeaponStyle.SWORD));
        }
    }

    public static WeaponStatOverride getPreset(WeaponStyle style) {
        return PRESETS.get(style);
    }

}
