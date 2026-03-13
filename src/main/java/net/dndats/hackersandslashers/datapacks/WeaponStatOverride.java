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
    public String sheatheAnimation = null;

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

        if (json.has("sheatheAnimation")) {
            override.sheatheAnimation = json.get("sheatheAnimation").getAsString();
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
        if (obj.has("single_handed_charge")) powerAttackData.singleHandedCharge = obj.get("single_handed_charge").getAsString();
        if (obj.has("double_handed_charge")) powerAttackData.doubleHandedCharge = obj.get("double_handed_charge").getAsString();
        if (obj.has("single_handed_attack")) powerAttackData.singleHandedAttack = obj.get("single_handed_attack").getAsString();
        if (obj.has("double_handed_attack")) powerAttackData.doubleHandedAttack = obj.get("double_handed_attack").getAsString();
        if (obj.has("frame_hit")) powerAttackData.frameHit = obj.get("frame_hit").getAsInt();
        if (obj.has("used_hand")) powerAttackData.usedHand = UsedHand.valueOf(obj.get("used_hand").getAsString().toUpperCase());
        if (obj.has("charge_sound")) powerAttackData.chargeSound = obj.get("charge_sound").getAsString();
        if (obj.has("release_sound")) powerAttackData.releaseSound = obj.get("release_sound").getAsString();
        if (obj.has("max_damage_multiplier")) powerAttackData.maxDamageMultiplier = obj.get("max_damage_multiplier").getAsFloat();
        if (obj.has("release_movespeed_boost")) powerAttackData.releaseMovespeedBoost = obj.get("release_movespeed_boost").getAsFloat();
        if (obj.has("boost_duration")) powerAttackData.boostDuration = obj.get("boost_duration").getAsFloat();
        return powerAttackData;
    }

    private static WeaponComboStep parseComboStep(JsonObject obj) {
        WeaponComboStep step = new WeaponComboStep();
        if (obj.has("attack")) step.attack = obj.get("attack").getAsString();
        if (obj.has("attack_sound")) step.attackSound = obj.get("attack_sound").getAsString();
        if (obj.has("used_hand")) step.usedHand = UsedHand.valueOf(obj.get("used_hand").getAsString().toUpperCase());
        if (obj.has("damage_multiplier")) step.damageMultiplier = obj.get("damage_multiplier").getAsFloat();
        if (obj.has("haste")) step.haste = obj.get("haste").getAsFloat();
        if (obj.has("frame_hit")) step.frameHit = obj.get("frame_hit").getAsInt();
        return step;
    }

}