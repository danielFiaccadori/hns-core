package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.enums.UsedHand;
import net.dndats.hackersandslashers.datapacks.enums.WeaponCategory;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents the root data structure of a weapon preset JSON file.
 * These files are usually located under data/modid/weapon_stats.
 *
 * <p><b>JSON Example:</b></p>
 * <pre>
 * {
 *   "weaponCategory": "MEDIUM",
 *   "weaponStyle": "SWORD",
 *   "handedness": "ONE_HANDED",
 *   "attackRange": 3.0,
 *   "criticalMultiplier": 1.5,
 *   "armorPenetration": 0.2,
 *   "lethality": 1.0,
 *   "idleAnimation": "hackersandslashers:hnsidle_one_handed",
 *   "combos": [ ... ],
 *   "dualCombos": [ ... ],
 *   "powerAttack": { ... },
 *   "visuals": { ... }
 * }
 * </pre>
 */
public class WeaponStatOverride {

    public Float criticalMultiplier = null;
    public Float armorPenetration = null;
    public Float attackRange = null;
    public Float lethality = null;

    public List<Float> scale_override = null;
    public Float offset_x = null;
    public Float offset_y = null;
    public Float offset_z = null;

    public WeaponCategory weaponCategory = null;
    public WeaponStyle weaponStyle = null;
    public WeaponHandedness handedness = null;
    public String weaponDisplayIcon = null;

    public WeaponMovesetData moveset = new WeaponMovesetData();
    public String attackSound = null;

    public static class WeaponStancesData {
        public String onIdle;
        public String onWalk;
        public String onSprint;
        public String onSneak;
        public String onRoll;
        public String onDash;
        public String onKickOff;
        public String onAirDash;
        public String onAirRoll;
        public String onVault;
        public String onBash;
        
        public String onGrappleHold;
        public String onPowerChargeOneHanded;
        public String onPowerChargeDualHanded;

        public String getOnIdle() { return onIdle; }
        public String getOnWalk() { return onWalk != null && !onWalk.isEmpty() ? onWalk : "idle"; }
        public String getOnSprint() { return onSprint != null && !onSprint.isEmpty() ? onSprint : getOnWalk(); }
        public String getOnSneak() { return onSneak != null && !onSneak.isEmpty() ? onSneak : "idle"; }

        public static WeaponStancesData fromJson(JsonObject json) {
            WeaponStancesData stances = new WeaponStancesData();
            if (json.has("onIdle")) stances.onIdle = json.get("onIdle").getAsString();
            if (json.has("onWalk")) stances.onWalk = json.get("onWalk").getAsString();
            if (json.has("onSprint")) stances.onSprint = json.get("onSprint").getAsString();
            if (json.has("onSneak")) stances.onSneak = json.get("onSneak").getAsString();
            if (json.has("onRoll")) stances.onRoll = json.get("onRoll").getAsString();
            if (json.has("onDash")) stances.onDash = json.get("onDash").getAsString();
            if (json.has("onKickOff")) stances.onKickOff = json.get("onKickOff").getAsString();
            if (json.has("onAirDash")) stances.onAirDash = json.get("onAirDash").getAsString();
            if (json.has("onAirRoll")) stances.onAirRoll = json.get("onAirRoll").getAsString();
            if (json.has("onVault")) stances.onVault = json.get("onVault").getAsString();
            if (json.has("onBash")) stances.onBash = json.get("onBash").getAsString();
            
            if (json.has("onGrappleHold")) stances.onGrappleHold = json.get("onGrappleHold").getAsString();
            if (json.has("onPowerChargeOneHanded")) stances.onPowerChargeOneHanded = json.get("onPowerChargeOneHanded").getAsString();
            if (json.has("onPowerChargeDualHanded")) stances.onPowerChargeDualHanded = json.get("onPowerChargeDualHanded").getAsString();
            
            return stances;
        }

        public WeaponStancesData mergeWith(WeaponStancesData fallback) {
            if (fallback == null) return this;
            WeaponStancesData merged = new WeaponStancesData();
            merged.onIdle = this.onIdle != null ? this.onIdle : fallback.onIdle;
            merged.onWalk = this.onWalk != null ? this.onWalk : fallback.onWalk;
            merged.onSprint = this.onSprint != null ? this.onSprint : fallback.onSprint;
            merged.onSneak = this.onSneak != null ? this.onSneak : fallback.onSneak;
            merged.onRoll = this.onRoll != null ? this.onRoll : fallback.onRoll;
            merged.onDash = this.onDash != null ? this.onDash : fallback.onDash;
            merged.onKickOff = this.onKickOff != null ? this.onKickOff : fallback.onKickOff;
            merged.onAirDash = this.onAirDash != null ? this.onAirDash : fallback.onAirDash;
            merged.onAirRoll = this.onAirRoll != null ? this.onAirRoll : fallback.onAirRoll;
            merged.onVault = this.onVault != null ? this.onVault : fallback.onVault;
            merged.onBash = this.onBash != null ? this.onBash : fallback.onBash;
            
            merged.onGrappleHold = this.onGrappleHold != null ? this.onGrappleHold : fallback.onGrappleHold;
            merged.onPowerChargeOneHanded = this.onPowerChargeOneHanded != null ? this.onPowerChargeOneHanded : fallback.onPowerChargeOneHanded;
            merged.onPowerChargeDualHanded = this.onPowerChargeDualHanded != null ? this.onPowerChargeDualHanded : fallback.onPowerChargeDualHanded;
            
            return merged;
        }
    }

    public WeaponStancesData stances = null;

    public WeaponHitboxData hitboxData = null;

    public static class TooltipAbility {
        public String abilityTitle;
        public String abilityDescription;
        
        public static TooltipAbility fromJson(JsonObject json) {
            TooltipAbility ability = new TooltipAbility();
            if (json.has("abilityTitle")) ability.abilityTitle = json.get("abilityTitle").getAsString();
            if (json.has("abilityDescription")) ability.abilityDescription = json.get("abilityDescription").getAsString();
            return ability;
        }
    }

    public static class TooltipData {
        public String tooltipItemCategory = null;
        public String tooltipItemDescription = null;
        public String tooltipItemLore = null;
        public List<TooltipAbility> tooltipItemAbilities = new ArrayList<>();
        
        public static TooltipData fromJson(JsonObject json) {
            TooltipData data = new TooltipData();
            if (json.has("tooltipItemCategory")) data.tooltipItemCategory = json.get("tooltipItemCategory").getAsString();
            if (json.has("tooltipItemDescription")) data.tooltipItemDescription = json.get("tooltipItemDescription").getAsString();
            if (json.has("tooltipItemLore")) data.tooltipItemLore = json.get("tooltipItemLore").getAsString();
            if (json.has("tooltipItemAbilities")) {
                for (JsonElement elem : json.getAsJsonArray("tooltipItemAbilities")) {
                    data.tooltipItemAbilities.add(TooltipAbility.fromJson(elem.getAsJsonObject()));
                }
            }
            return data;
        }
    }

    public TooltipData tooltipData = null;

    // Fallback for weapons that not specify certain stats
    public WeaponStatOverride mergeWith(WeaponStatOverride fallback) {
        WeaponStatOverride merged = new WeaponStatOverride();
        merged.criticalMultiplier = this.criticalMultiplier != null ? this.criticalMultiplier : fallback.criticalMultiplier;
        merged.armorPenetration = this.armorPenetration != null ? this.armorPenetration : fallback.armorPenetration;
        merged.attackRange = this.attackRange != null ? this.attackRange : fallback.attackRange;
        merged.lethality = this.lethality != null ? this.lethality : fallback.lethality;

        merged.scale_override = this.scale_override != null ? this.scale_override : fallback.scale_override;
        merged.offset_x = this.offset_x != null ? this.offset_x : fallback.offset_x;
        merged.offset_y = this.offset_y != null ? this.offset_y : fallback.offset_y;
        merged.offset_z = this.offset_z != null ? this.offset_z : fallback.offset_z;

        merged.weaponCategory = this.weaponCategory != null ? this.weaponCategory : fallback.weaponCategory;
        merged.weaponStyle = this.weaponStyle != null ? this.weaponStyle : fallback.weaponStyle;
        merged.handedness = this.handedness != null ? this.handedness : fallback.handedness;
        merged.weaponDisplayIcon = this.weaponDisplayIcon != null ? this.weaponDisplayIcon : fallback.weaponDisplayIcon;

        merged.moveset = this.moveset != null ? this.moveset : fallback.moveset;
        merged.attackSound = this.attackSound != null ? this.attackSound : fallback.attackSound;
        
        if (this.stances != null) {
            merged.stances = this.stances.mergeWith(fallback.stances);
        } else {
            merged.stances = fallback.stances;
        }

        merged.hitboxData = this.hitboxData != null ? this.hitboxData : fallback.hitboxData;
        
        if (this.tooltipData != null || fallback.tooltipData != null) {
            merged.tooltipData = new TooltipData();
            if (this.tooltipData != null) {
                merged.tooltipData.tooltipItemCategory = this.tooltipData.tooltipItemCategory != null ? this.tooltipData.tooltipItemCategory : (fallback.tooltipData != null ? fallback.tooltipData.tooltipItemCategory : null);
                merged.tooltipData.tooltipItemDescription = this.tooltipData.tooltipItemDescription != null ? this.tooltipData.tooltipItemDescription : (fallback.tooltipData != null ? fallback.tooltipData.tooltipItemDescription : null);
                merged.tooltipData.tooltipItemLore = this.tooltipData.tooltipItemLore != null ? this.tooltipData.tooltipItemLore : (fallback.tooltipData != null ? fallback.tooltipData.tooltipItemLore : null);
                
                if (this.tooltipData.tooltipItemAbilities != null && !this.tooltipData.tooltipItemAbilities.isEmpty()) {
                    merged.tooltipData.tooltipItemAbilities = this.tooltipData.tooltipItemAbilities;
                } else if (fallback.tooltipData != null && fallback.tooltipData.tooltipItemAbilities != null) {
                    merged.tooltipData.tooltipItemAbilities = fallback.tooltipData.tooltipItemAbilities;
                }
            } else {
                merged.tooltipData.tooltipItemCategory = fallback.tooltipData.tooltipItemCategory;
                merged.tooltipData.tooltipItemDescription = fallback.tooltipData.tooltipItemDescription;
                merged.tooltipData.tooltipItemLore = fallback.tooltipData.tooltipItemLore;
                merged.tooltipData.tooltipItemAbilities = fallback.tooltipData.tooltipItemAbilities;
            }
        }

        return merged;
    }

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

        if (json.has("scale_override")) {
            JsonElement scaleElement = json.get("scale_override");
            if (scaleElement.isJsonArray()) {
                List<Float> scales = new ArrayList<>();
                for (JsonElement e : scaleElement.getAsJsonArray()) {
                    scales.add(e.getAsFloat());
                }
                override.scale_override = scales;
            } else {
                float s = scaleElement.getAsFloat();
                override.scale_override = List.of(s);
            }
        }

        if (json.has("offset_x")) {
            override.offset_x = json.get("offset_x").getAsFloat();
        }

        if (json.has("offset_y")) {
            override.offset_y = json.get("offset_y").getAsFloat();
        }

        if (json.has("offset_z")) {
            override.offset_z = json.get("offset_z").getAsFloat();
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

        if (json.has("moveset")) {
            override.moveset = WeaponMovesetData.fromJson(json.getAsJsonObject("moveset"));
        }

        if (json.has("stances")) {
            override.stances = WeaponStancesData.fromJson(json.getAsJsonObject("stances"));
        } else {
            // Backward compatibility for idleAnimation
            if (json.has("idleAnimation")) {
                WeaponStancesData sd = new WeaponStancesData();
                sd.onIdle = json.get("idleAnimation").getAsString();
                override.stances = sd;
            }
        }

        if (json.has("hitboxData")) {
            override.hitboxData = WeaponHitboxData.fromJson(json.getAsJsonObject("hitboxData"));
        } else if (json.has("visuals")) {
            // Backward compatibility: old JSONs used "visuals" with trailStart/trailEnd at root
            override.hitboxData = WeaponHitboxData.fromLegacyVisualsJson(json.getAsJsonObject("visuals"));
        }

        if (json.has("tooltipData")) {
            override.tooltipData = TooltipData.fromJson(json.getAsJsonObject("tooltipData"));
        }

        return override;
    }
}