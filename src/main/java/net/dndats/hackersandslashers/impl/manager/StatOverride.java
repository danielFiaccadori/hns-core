package net.dndats.hackersandslashers.impl.manager;

import com.google.gson.JsonObject;

public class StatOverride {

    public Float criticalMultiplier = null;
    public Float armorPenetration = null;
    public Float lethality = null;
    public Integer stagger = null;
    public Integer parryCooldown = null;
    public Boolean isRanged = null;
    public Boolean isMelee = null;

    public static StatOverride fromJson(JsonObject json) {
        StatOverride override = new StatOverride();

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

        if (json.has("isRanged")) {
            override.isRanged = json.get("isRanged").getAsBoolean();
        }

        if (json.has("isMelee")) {
            override.isMelee = json.get("isMelee").getAsBoolean();
        }

        return override;
    }


}