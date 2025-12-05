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
    public WeaponHandedness handedness = null;
    public String weaponDisplayIcon = null;

    public WeaponComboData comboData = null;
    public String critAttack = null;
    public String attackSound = null;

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
            override.weaponDisplayIcon = String.valueOf(json.get("weaponDisplayIcon"));
        }

        if (json.has("handedness")) {
            try {
                String handStr = json.get("handedness").getAsString().toUpperCase();
                override.handedness = WeaponHandedness.valueOf(handStr);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid handedness in datapack: {}", json.get("handedness").getAsString());
            }
        }

        if (json.has("combos")) {
            WeaponComboData comboData = new WeaponComboData();

            for (var element : json.getAsJsonArray("combos")) {
                JsonObject obj = element.getAsJsonObject();
                WeaponComboStep step = new WeaponComboStep();

                if (obj.has("attack"))
                    step.attack = obj.get("attack").getAsString();
                if (obj.has("attackSound"))
                    step.attackSound = obj.get("attackSound").getAsString();
                if (obj.has("damageMultiplier"))
                    step.damageMultiplier = obj.get("damageMultiplier").getAsFloat();
                if (obj.has("haste"))
                    step.haste = obj.get("haste").getAsFloat();

                comboData.combos.add(step);
            }

            override.comboData = comboData;
        }

        if (json.has("critAttack")) {
            override.critAttack = String.valueOf(json.get("critAttack"));
        }

        return override;
    }

}