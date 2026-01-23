package net.dndats.hackersandslashers.datapacks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;

import java.util.ArrayList;
import java.util.List;

public class WeaponStatOverride {

    public Float criticalMultiplier = null;
    public Float armorPenetration = null;
    public Float attackRange = null;
    public Float lethality = null;
    public Integer stagger = null;
    public Integer parryCooldown = null;

    public WeaponCategory weaponCategory = null;
    public WeaponStyle weaponStyle = null;
    public WeaponHandedness handedness = null;
    public String weaponDisplayIcon = null;

    public WeaponComboData comboData = null;
    public WeaponComboData dualComboData = null;
    public String attackSound = null;
    public String idleAnimation = null;

    public PowerAttackData powerAttack = null;

    public WeaponVisualData visuals = null;

    public static WeaponStatOverride fromJson(JsonObject json) {
        WeaponStatOverride override = new WeaponStatOverride();

        if (json.has("criticalMultiplier")) {
            override.criticalMultiplier = json.get("criticalMultiplier").getAsFloat();
        }

        if (json.has("attackRange")) {
            override.attackRange = json.get("attackRange").getAsFloat();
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

        if (json.has("weaponStyle")) {
            String styleName = json.get("weaponStyle").getAsString().toUpperCase();
            try {
                override.weaponStyle = WeaponStyle.valueOf(styleName);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid weapon style found in datapack: {}", styleName);
            }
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
                comboData.combos.add(parseComboStep(element.getAsJsonObject()));
            }
            override.comboData = comboData;
        }

        if (json.has("dualCombos")) {
            WeaponComboData dualData = new WeaponComboData();
            for (var element : json.getAsJsonArray("dualCombos")) {
                dualData.combos.add(parseComboStep(element.getAsJsonObject()));
            }
            override.dualComboData = dualData;
        }

        if (json.has("powerAttack")) {
            override.powerAttack = parsePowerAttackData(json.getAsJsonObject("powerAttack"));
        }

        if (json.has("idleAnimation")) {
            override.idleAnimation = json.get("idleAnimation").getAsString();
        }

        if (json.has("visuals")) {
            override.visuals = parseVisualData(json.getAsJsonObject("visuals"));
        }

        return override;
    }

    private static WeaponVisualData parseVisualData(JsonObject obj) {
        WeaponVisualData visualData = new WeaponVisualData();

        if (obj.has("trailStart")) {
            visualData.trailStart = jsonArrayToFloatList(obj.getAsJsonArray("trailStart"));
        }

        if (obj.has("trailEnd")) {
            visualData.trailEnd = jsonArrayToFloatList(obj.getAsJsonArray("trailEnd"));
        }

        return visualData;
    }

    private static List<Float> jsonArrayToFloatList(JsonArray array) {
        List<Float> list = new ArrayList<>();
        for (JsonElement element : array) {
            list.add(element.getAsFloat());
        }
        return list;
    }

    private static PowerAttackData parsePowerAttackData(JsonObject obj) {
        PowerAttackData powerAttackData = new PowerAttackData();
        if (obj.has("oh_charge")) powerAttackData.ohCharge = obj.get("oh_charge").getAsString();
        if (obj.has("dh_charge")) powerAttackData.dhCharge = obj.get("dh_charge").getAsString();
        if (obj.has("oh_attack")) powerAttackData.ohAttack = obj.get("oh_attack").getAsString();
        if (obj.has("dh_attack")) powerAttackData.dhAttack = obj.get("dh_attack").getAsString();
        if (obj.has("chargeSound")) powerAttackData.chargeSound = obj.get("chargeSound").getAsString();
        if (obj.has("releaseSound")) powerAttackData.releaseSound = obj.get("releaseSound").getAsString();
        if (obj.has("maxDamageMultiplier")) powerAttackData.maxDamageMultiplier = obj.get("maxDamageMultiplier").getAsFloat();
        if (obj.has("releaseMovespeedBoost")) powerAttackData.releaseMovespeedBoost = obj.get("releaseMovespeedBoost").getAsFloat();
        if (obj.has("boostDuration")) powerAttackData.boostDuration = obj.get("boostDuration").getAsFloat();
        return powerAttackData;
    }

    private static WeaponComboStep parseComboStep(JsonObject obj) {
        WeaponComboStep step = new WeaponComboStep();
        if (obj.has("attack")) step.attack = obj.get("attack").getAsString();
        if (obj.has("attackSound")) step.attackSound = obj.get("attackSound").getAsString();
        if (obj.has("damageMultiplier")) step.damageMultiplier = obj.get("damageMultiplier").getAsFloat();
        if (obj.has("haste")) step.haste = obj.get("haste").getAsFloat();
        if (obj.has("dualHit")) step.dualHit = obj.get("dualHit").getAsBoolean();
        return step;
    }

}