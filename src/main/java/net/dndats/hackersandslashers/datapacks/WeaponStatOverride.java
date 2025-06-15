package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;

public class WeaponStatOverride {

    public Float criticalMultiplier = null;
    public Float armorPenetration = null;
    public Float lethality = null;
    public Integer stagger = null;
    public Integer parryCooldown = null;

    public WeaponCategory weaponCategory = null;
    public String weaponDisplayIcon = null;

    public static WeaponStatOverride fromJson(JsonObject json) {
        WeaponStatOverride override = new WeaponStatOverride();

        if (json.has("criticalMultiplier")) {
            override.criticalMultiplier = json.get("criticalMultiplier").getAsFloat();
        }

        if (json.has("armorPenetration")) {
            override.armorPenetration = json.get("armorPenetration").getAsFloat();
        }

        if (json.has("lethality")) {
            override.lethality = json.get("lethality").getAsFloat();
        }

        if (json.has("stagger")) {
            override.stagger = json.get("stagger").getAsInt();
        }

        if (json.has("parryCooldown")) {
            override.parryCooldown = json.get("parryCooldown").getAsInt();
        }

        if (json.has("weaponCategory")) {
            String categoryName = json.get("weaponCategory").getAsString().toUpperCase();
            try {
                override.weaponCategory = WeaponCategory.valueOf(categoryName);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid weapon category found in datapack: {}", categoryName);
            }
        }

        if (json.has("weaponDisplayIcon")) {
            override.weaponDisplayIcon = String.valueOf(json.get("parryDisplayIcon"));
        }

        return override;
    }

}