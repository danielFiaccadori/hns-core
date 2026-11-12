package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the root data structure of a combat item or weapon configuration.
 * Loaded from datapacks under {@code data/<namespace>/combat_items/} (with fallback to {@code combat_scripts/}).
 */
public class CombatItem extends ItemScriptableObject {

    public static class WeaponAttributes {
        /**
         * Critical strike damage multiplier.
         * <p><b>Example:</b> {@code "criticalMultiplier": 1.5}</p>
         */
        public Float criticalMultiplier = null;

        /**
         * Percentage of target's armor ignored on hit (ranging from 0.0 to 1.0).
         * <p><b>Example:</b> {@code "armorPenetration": 0.2}</p>
         */
        public Float armorPenetration = null;

        /**
         * Base melee reach / attack distance in blocks.
         * <p><b>Example:</b> {@code "attackRange": 3.0}</p>
         */
        public Float attackRange = null;

        /**
         * Flat lethality bonus applied during armor calculation.
         * <p><b>Example:</b> {@code "lethality": 1.0}</p>
         */
        public Float lethality = null;

        /**
         * Multiplier for bash knockback strength.
         * <p><b>Example:</b> {@code "bashKnockbackMultiplier": 0.3}</p>
         */
        public Float bashKnockbackMultiplier = null;
    }

    public static class ProgressionScalingData {
        public static class AttributeScalingConfig {
            public float incrementPerLevel = 0.0f;
            public float cap = 0.0f;

            public static AttributeScalingConfig fromJson(JsonObject json) {
                AttributeScalingConfig config = new AttributeScalingConfig();
                if (json.has("increment_per_level")) config.incrementPerLevel = json.get("increment_per_level").getAsFloat();
                if (json.has("cap")) config.cap = json.get("cap").getAsFloat();
                return config;
            }
        }

        public String experienceCurve = "linear";
        public Map<String, AttributeScalingConfig> attributes = new HashMap<>();

        public static ProgressionScalingData fromJson(JsonObject json) {
            ProgressionScalingData data = new ProgressionScalingData();
            if (json.has("experience_curve")) data.experienceCurve = json.get("experience_curve").getAsString();
            if (json.has("attributes")) {
                JsonObject attrJson = json.getAsJsonObject("attributes");
                for (String key : attrJson.keySet()) {
                    data.attributes.put(key, AttributeScalingConfig.fromJson(attrJson.getAsJsonObject(key)));
                }
            }
            return data;
        }
    }

    /**
     * Nested combat attributes (crit, range, penetration).
     */
    public WeaponAttributes weaponAttributes = null;

    /**
     * Scaling configuration for attributes based on the weapon's level.
     */
    public ProgressionScalingData progressionScaling = null;

    /**
     * Model scale override. Can be defined as a single float or a 3D scale vector [x, y, z].
     */
    public List<Float> scale_override = null;

    /**
     * Visual model rendering offset along the X axis.
     */
    public Float offset_x = null;

    /**
     * Visual model rendering offset along the Y axis.
     */
    public Float offset_y = null;

    /**
     * Visual model rendering offset along the Z axis.
     */
    public Float offset_z = null;

    /**
     * Optional combat fight style referenced by this item (e.g. {@code "hackersandslashers:sword"}).
     * Inherits moveset combos and stance animations from the associated {@link FightStyle}.
     */
    public String fightstyle = null;
    public ResourceLocation ultimateId = null;

    /**
     * Category of the weapon: {@code MELEE} or {@code RANGED}.
     */
    public WeaponCategory weaponCategory = null;

    /**
     * Weapon combat style / archetype (e.g., {@code DAGGER}, {@code SWORD}, {@code KATANA}, {@code KNIFE}, etc.).
     */
    public String weaponStyle = null;

    /**
     * Optional list of targets for this override to apply to.
     * Can contain exact item registry names (e.g. "minecraft:iron_sword") or tags (e.g. "#irons_spellbooks:staffs").
     * Kept for backwards compatibility; maps to {@link #byIdentifier}.
     */
    public List<String> target = null;

    /**
     * Explicit item identifiers or item tags (starting with '#') that this combat item applies to.
     */
    public List<String> byIdentifier = null;

    /**
     * Auto-detection keywords used to match against item registry names.
     */
    public List<String> byKeywords = null;

    /**
     * Handedness requirement: {@code ONE_HANDED} or {@code TWO_HANDED}.
     */
    public WeaponHandedness handedness = null;

    /**
     * Texture icon resource path or identifier used in the HUD/GUI.
     */
    public String weaponDisplayIcon = null;

    /**
     * Moveset definitions containing attacks, animations, damage multipliers, and sound layers.
     */
    public MovesetData moveset = new MovesetData();

    /**
     * Global fallback attack sound when an attack step does not specify its own sound.
     */
    public String attackSound = null;

    /**
     * Camera handling parameters (momentum, sway, tilt) for first-person view.
     */
    public WeaponHandlingData handling = new WeaponHandlingData();

    /** Stance animation mappings for player actions with this weapon. */
    public StancesData stances = null;

    /** Hitbox and visual trail override configuration. */
    public WeaponHitboxData hitboxData = null;

    /** Parry particle trail override configuration. */
    public WeaponTrailOverride parryParticle = null;

    /** Optional motion and spin trail override configuration. */
    public WeaponTrailOverride spinTrail = null;

    public CombatItem() {
        super();
    }

    public CombatItem(ResourceLocation id) {
        super(id);
    }

    /**
     * Merges this combat item configuration with a base fallback configuration, filling in unset properties.
     *
     * @param fallback the default configuration to supply missing fields
     * @return a new merged {@link CombatItem} instance
     */
    public CombatItem mergeWith(CombatItem fallback) {
        CombatItem merged = new CombatItem();
        merged.itemCategory = this.itemCategory != null ? this.itemCategory : fallback.itemCategory;
        if (this.weaponAttributes != null || fallback.weaponAttributes != null) {
            merged.weaponAttributes = new WeaponAttributes();
            merged.weaponAttributes.criticalMultiplier = (this.weaponAttributes != null && this.weaponAttributes.criticalMultiplier != null) ? this.weaponAttributes.criticalMultiplier : (fallback.weaponAttributes != null ? fallback.weaponAttributes.criticalMultiplier : null);
            merged.weaponAttributes.armorPenetration = (this.weaponAttributes != null && this.weaponAttributes.armorPenetration != null) ? this.weaponAttributes.armorPenetration : (fallback.weaponAttributes != null ? fallback.weaponAttributes.armorPenetration : null);
            merged.weaponAttributes.attackRange = (this.weaponAttributes != null && this.weaponAttributes.attackRange != null) ? this.weaponAttributes.attackRange : (fallback.weaponAttributes != null ? fallback.weaponAttributes.attackRange : null);
            merged.weaponAttributes.lethality = (this.weaponAttributes != null && this.weaponAttributes.lethality != null) ? this.weaponAttributes.lethality : (fallback.weaponAttributes != null ? fallback.weaponAttributes.lethality : null);
            merged.weaponAttributes.bashKnockbackMultiplier = (this.weaponAttributes != null && this.weaponAttributes.bashKnockbackMultiplier != null) ? this.weaponAttributes.bashKnockbackMultiplier : (fallback.weaponAttributes != null ? fallback.weaponAttributes.bashKnockbackMultiplier : null);
        }

        if (!this.attributes.isEmpty() || !fallback.attributes.isEmpty()) {
            Map<String, ScriptAttributeModifier> mergedAttrs = new LinkedHashMap<>();
            for (ScriptAttributeModifier mod : fallback.attributes) {
                mergedAttrs.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            for (ScriptAttributeModifier mod : this.attributes) {
                mergedAttrs.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            merged.attributes = new ArrayList<>(mergedAttrs.values());
        }

        merged.scale_override = this.scale_override != null ? this.scale_override : fallback.scale_override;
        merged.offset_x = this.offset_x != null ? this.offset_x : fallback.offset_x;
        merged.offset_y = this.offset_y != null ? this.offset_y : fallback.offset_y;
        merged.offset_z = this.offset_z != null ? this.offset_z : fallback.offset_z;

        merged.fightstyle = this.fightstyle != null ? this.fightstyle : fallback.fightstyle;
        merged.ultimateId = this.ultimateId != null ? this.ultimateId : fallback.ultimateId;
        merged.weaponCategory = this.weaponCategory != null ? this.weaponCategory : fallback.weaponCategory;
        merged.weaponStyle = this.weaponStyle != null ? this.weaponStyle : fallback.weaponStyle;
        merged.byIdentifier = this.byIdentifier != null ? this.byIdentifier : fallback.byIdentifier;
        merged.byKeywords = this.byKeywords != null ? this.byKeywords : fallback.byKeywords;
        merged.target = this.target != null ? this.target : fallback.target;
        if (merged.byIdentifier != null && merged.target == null) {
            merged.target = merged.byIdentifier;
        } else if (merged.target != null && merged.byIdentifier == null) {
            merged.byIdentifier = merged.target;
        }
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
        merged.spinTrail = this.spinTrail != null ? this.spinTrail : fallback.spinTrail;

        if (this.handling != null) {
            merged.handling = this.handling.mergeWith(fallback.handling);
        } else {
            merged.handling = fallback.handling;
        }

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

        if (!this.events.isEmpty() || !fallback.events.isEmpty()) {
            merged.events.putAll(fallback.events);
            merged.events.putAll(this.events);
        }

        return merged;
    }

    /**
     * Data object defining camera handling parameters (momentum, sway, tilt).
     */
    public static class WeaponHandlingData {
        public float weight = 1.0f;
        public float inertia_tilt = 0.0f;
        public float weapon_inertia_tilt = 0.0f;
        public float hand_inertia_tilt = 0.0f;
        public float momentum_speed = 0.85f;
        public float sway_amplitude = 0.15f;
        public float sway_speed = 1.0f;
        public float crouch_drop = -1.5f;

        /** Optional weapon motion trail override configured for movement/handling flourishes. */
        public WeaponTrailOverride trailParticle = null;

        public WeaponHandlingData mergeWith(WeaponHandlingData fallback) {
            if (fallback == null) return this;
            WeaponHandlingData merged = new WeaponHandlingData();
            merged.weight = this.weight;
            merged.inertia_tilt = this.inertia_tilt;
            merged.weapon_inertia_tilt = this.weapon_inertia_tilt;
            merged.hand_inertia_tilt = this.hand_inertia_tilt;
            merged.momentum_speed = this.momentum_speed;
            merged.sway_amplitude = this.sway_amplitude;
            merged.sway_speed = this.sway_speed;
            merged.crouch_drop = this.crouch_drop;
            merged.trailParticle = this.trailParticle != null ? this.trailParticle : fallback.trailParticle;
            return merged;
        }

        public static WeaponHandlingData fromJson(JsonObject json) {
            WeaponHandlingData data = new WeaponHandlingData();
            if (json.has("weight")) data.weight = json.get("weight").getAsFloat();
            if (json.has("inertia_tilt")) {
                data.inertia_tilt = json.get("inertia_tilt").getAsFloat();
                data.weapon_inertia_tilt = data.inertia_tilt;
                data.hand_inertia_tilt = data.inertia_tilt;
            }
            if (json.has("weapon_inertia_tilt")) data.weapon_inertia_tilt = json.get("weapon_inertia_tilt").getAsFloat();
            if (json.has("hand_inertia_tilt")) data.hand_inertia_tilt = json.get("hand_inertia_tilt").getAsFloat();
            if (json.has("momentum_speed")) data.momentum_speed = json.get("momentum_speed").getAsFloat();
            if (json.has("sway_amplitude")) data.sway_amplitude = json.get("sway_amplitude").getAsFloat();
            if (json.has("sway_speed")) data.sway_speed = json.get("sway_speed").getAsFloat();
            if (json.has("crouch_drop")) data.crouch_drop = json.get("crouch_drop").getAsFloat();
            if (json.has("trailParticle")) {
                data.trailParticle = WeaponTrailOverride.fromJson(json.get("trailParticle"));
            } else if (json.has("trail_particle")) {
                data.trailParticle = WeaponTrailOverride.fromJson(json.get("trail_particle"));
            } else if (json.has("motionTrail")) {
                data.trailParticle = WeaponTrailOverride.fromJson(json.get("motionTrail"));
            } else if (json.has("spinTrail")) {
                data.trailParticle = WeaponTrailOverride.fromJson(json.get("spinTrail"));
            }
            return data;
        }
    }

    /**
     * Returns true if this combat item defines level progression or level-locked moves.
     */
    public boolean hasProgressionRequirements() {
        if (this.progressionScaling != null) return true;
        if (this.moveset != null && this.moveset.actions != null) {
            for (MovesetActionData actionData : this.moveset.actions.values()) {
                if (actionData == null) continue;
                if (actionData.oneHanded != null) {
                    for (WeaponComboStep step : actionData.oneHanded) {
                        if (step != null && (step.requiredLevel > 0 || (step.onPowerAttack != null && step.onPowerAttack.requiredLevel > 0))) return true;
                    }
                }
                if (actionData.dualHanded != null) {
                    for (WeaponComboStep step : actionData.dualHanded) {
                        if (step != null && (step.requiredLevel > 0 || (step.onPowerAttack != null && step.onPowerAttack.requiredLevel > 0))) return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Deserializes a {@link CombatItem} instance from a JSON object.
     *
     * @param json the root JSON object
     * @return the deserialized {@link CombatItem}
     */
    public static CombatItem fromJson(JsonObject json) {
        CombatItem item = new CombatItem();

        if (json.has("handling")) {
            item.handling = WeaponHandlingData.fromJson(json.getAsJsonObject("handling"));
        }

        if (json.has("fightstyle")) {
            item.fightstyle = json.get("fightstyle").getAsString();
        }
        if (json.has("ultimate")) {
            item.ultimateId = ResourceLocation.tryParse(json.get("ultimate").getAsString().trim());
        } else if (json.has("ultimate_ability")) {
            item.ultimateId = ResourceLocation.tryParse(json.get("ultimate_ability").getAsString().trim());
        }

        if (json.has("attributes")) {
            JsonElement attrElem = json.get("attributes");
            if (attrElem.isJsonObject()) {
                JsonObject attrObj = attrElem.getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                    ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(entry.getKey(), entry.getValue());
                    if (mod != null) {
                        item.attributes.add(mod);
                    }
                }
            } else if (attrElem.isJsonArray()) {
                for (JsonElement itemElem : attrElem.getAsJsonArray()) {
                    if (itemElem.isJsonObject()) {
                        ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(itemElem.getAsJsonObject());
                        if (mod != null) {
                            item.attributes.add(mod);
                        }
                    }
                }
            }
        }

        if (json.has("weaponAttributes")) {
            JsonObject attrJson = json.getAsJsonObject("weaponAttributes");
            item.weaponAttributes = new WeaponAttributes();
            if (attrJson.has("criticalMultiplier")) {
                float val = attrJson.get("criticalMultiplier").getAsFloat();
                item.weaponAttributes.criticalMultiplier = val;
                item.attributes.add(new ScriptAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "critical_multiplier"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("attackRange")) {
                float val = attrJson.get("attackRange").getAsFloat();
                item.weaponAttributes.attackRange = val;
                item.attributes.add(new ScriptAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_reach"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("armorPenetration")) {
                float val = attrJson.get("armorPenetration").getAsFloat();
                item.weaponAttributes.armorPenetration = val;
                item.attributes.add(new ScriptAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "armor_penetration"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("lethality")) {
                float val = attrJson.get("lethality").getAsFloat();
                item.weaponAttributes.lethality = val;
                item.attributes.add(new ScriptAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "lethality"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("bashKnockbackMultiplier")) {
                item.weaponAttributes.bashKnockbackMultiplier = attrJson.get("bashKnockbackMultiplier").getAsFloat();
            }
        }

        if (json.has("scale_override")) {
            JsonElement scaleElement = json.get("scale_override");
            if (scaleElement.isJsonArray()) {
                List<Float> scales = new ArrayList<>();
                for (JsonElement e : scaleElement.getAsJsonArray()) {
                    scales.add(e.getAsFloat());
                }
                item.scale_override = scales;
            } else {
                float s = scaleElement.getAsFloat();
                item.scale_override = List.of(s);
            }
        }

        if (json.has("offset_x")) {
            item.offset_x = json.get("offset_x").getAsFloat();
        }

        if (json.has("offset_y")) {
            item.offset_y = json.get("offset_y").getAsFloat();
        }

        if (json.has("offset_z")) {
            item.offset_z = json.get("offset_z").getAsFloat();
        }

        if (json.has("weaponStyle")) {
            item.weaponStyle = json.get("weaponStyle").getAsString().trim();
        }

        if (json.has("applyTo") && json.get("applyTo").isJsonObject()) {
            JsonObject applyToJson = json.getAsJsonObject("applyTo");

            String idKey = applyToJson.has("byIdentifier") ? "byIdentifier"
                    : (applyToJson.has("byIdentifiers") ? "byIdentifiers" : null);
            if (idKey != null) {
                JsonElement elem = applyToJson.get(idKey);
                List<String> list = new ArrayList<>();
                if (elem.isJsonArray()) {
                    for (JsonElement e : elem.getAsJsonArray()) {
                        list.add(e.getAsString());
                    }
                } else if (elem.isJsonPrimitive()) {
                    list.add(elem.getAsString());
                }
                item.byIdentifier = list;
            }

            String kwKey = applyToJson.has("byKeywords") ? "byKeywords"
                    : (applyToJson.has("byKeyword") ? "byKeyword" : null);
            if (kwKey != null) {
                JsonElement elem = applyToJson.get(kwKey);
                List<String> list = new ArrayList<>();
                if (elem.isJsonArray()) {
                    for (JsonElement e : elem.getAsJsonArray()) {
                        list.add(e.getAsString().toLowerCase());
                    }
                } else if (elem.isJsonPrimitive()) {
                    list.add(elem.getAsString().toLowerCase());
                }
                item.byKeywords = list;
            }
        }

        if (json.has("target")) {
            JsonElement targetElement = json.get("target");
            List<String> targets = new ArrayList<>();
            if (targetElement.isJsonArray()) {
                for (JsonElement e : targetElement.getAsJsonArray()) {
                    targets.add(e.getAsString());
                }
            } else if (targetElement.isJsonPrimitive()) {
                targets.add(targetElement.getAsString());
            }
            if (item.byIdentifier == null) {
                item.byIdentifier = targets;
            } else {
                item.byIdentifier.addAll(targets);
            }
        }

        if (item.byIdentifier != null && item.target == null) {
            item.target = item.byIdentifier;
        } else if (item.target != null && item.byIdentifier == null) {
            item.byIdentifier = item.target;
        }

        if (json.has("weaponCategory")) {
            String categoryName = json.get("weaponCategory").getAsString().toUpperCase();
            try {
                item.weaponCategory = WeaponCategory.valueOf(categoryName);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid weapon category found in datapack: {}", categoryName);
            }
        }

        if (json.has("itemCategory")) {
            String categoryName = json.get("itemCategory").getAsString().toUpperCase();
            try {
                item.itemCategory = ItemCategory.valueOf(categoryName);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid item category found in datapack: {}", categoryName);
            }
        }

        if (json.has("weaponDisplayIcon")) {
            item.weaponDisplayIcon = String.valueOf(json.get("weaponDisplayIcon"));
        }

        if (json.has("handedness")) {
            try {
                String handStr = json.get("handedness").getAsString().toUpperCase();
                item.handedness = WeaponHandedness.valueOf(handStr);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid handedness in datapack: {}", json.get("handedness").getAsString());
            }
        }

        if (json.has("moveset")) {
            item.moveset = MovesetData.fromJson(json.getAsJsonObject("moveset"));
        }

        if (json.has("stances")) {
            item.stances = StancesData.fromJson(json.getAsJsonObject("stances"));
        } else {
            if (json.has("idleAnimation")) {
                StancesData sd = new StancesData();
                sd.onIdle = new StancesData.StanceAnimation(json.get("idleAnimation").getAsString());
                item.stances = sd;
            }
        }

        if (json.has("hitboxData")) {
            item.hitboxData = WeaponHitboxData.fromJson(json.getAsJsonObject("hitboxData"));
        } else if (json.has("visuals")) {
            item.hitboxData = WeaponHitboxData.fromLegacyVisualsJson(json.getAsJsonObject("visuals"));
        }

        if (json.has("tooltipData")) {
            item.tooltipData = TooltipData.fromJson(json.getAsJsonObject("tooltipData"));
        }

        if (json.has("progression_scaling")) {
            item.progressionScaling = ProgressionScalingData.fromJson(json.getAsJsonObject("progression_scaling"));
        }

        if (json.has("parryParticle")) {
            item.parryParticle = WeaponTrailOverride.fromJson(json.get("parryParticle"));
        } else if (json.has("parryTrail")) {
            item.parryParticle = WeaponTrailOverride.fromJson(json.get("parryTrail"));
        }

        if (json.has("spinTrail")) {
            item.spinTrail = WeaponTrailOverride.fromJson(json.get("spinTrail"));
        } else if (json.has("motionTrail")) {
            item.spinTrail = WeaponTrailOverride.fromJson(json.get("motionTrail"));
        }

        item.parseEventsFromJson(json);

        return item;
    }
}

