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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;


/**
 * Represents the root data structure of a weapon preset and override JSON file.
 * These files are usually located under {@code data/<modid>/weapon_stats/} or {@code data/<modid>/presets/}.
 *
 * <p><b>Complete JSON Example:</b></p>
 * <pre>{@code
 * {
 *   "criticalMultiplier": 1.5,
 *   "armorPenetration": 0.2,
 *   "attackRange": 3.0,
 *   "lethality": 1.0,
 *   "scale_override": [1.0, 1.0, 1.0],
 *   "offset_x": 0.0,
 *   "offset_y": -0.1,
 *   "offset_z": 0.0,
 *   "weaponCategory": "MELEE",
 *   "weaponStyle": "DAGGER",
 *   "handedness": "ONE_HANDED",
 *   "weaponDisplayIcon": "hackersandslashers:textures/gui/icons/dagger.png",
 *   "attackSound": "hackersandslashers:base_whoosh",
 *   "stances": {
 *     "onIdle": "hackersandslashers:hns_one_handed_idle",
 *     "onWalk": "hackersandslashers:one_handed_walk",
 *     "onSprint": "hackersandslashers:one_handed_sprint",
 *     "onSneak": "hackersandslashers:one_handed_sneak",
 *     "onRoll": "hackersandslashers:one_handed_roll",
 *     "onDash": "hackersandslashers:one_handed_dash",
 *     "onKickOff": "hackersandslashers:one_handed_kick_off",
 *     "onAirDash": "hackersandslashers:one_handed_air_dash",
 *     "onAirRoll": "hackersandslashers:one_handed_air_roll",
 *     "onVault": "hackersandslashers:one_handed_vault",
 *     "onBash": "hackersandslashers:one_handed_bash",
 *     "onGrappleHold": "hackersandslashers:hns_one_handed_grapple",
 *     "onPowerChargeOneHanded": "hackersandslashers:charge_slicer",
 *     "onPowerChargeDualHanded": "hackersandslashers:charge_slicer"
 *   },
 *   "hitboxData": {
 *     "hitboxStart": [0.0, 0.0, 0.0],
 *     "hitboxEnd": [0.0, 1.0, 0.0],
 *     "rangeMultiplier": 1.0,
 *     "visuals": {
 *       "trailStart": [0.0, 0.0, 0.0],
 *       "trailEnd": [0.0, 1.0, 0.0]
 *     }
 *   },
 *   "moveset": {
 *     "onBasicAttack": {
 *       "oneHanded": [
 *         {
 *           "attack": "hackersandslashers:hnsattack_one_handed_light_leftswing",
 *           "attack_crit": "hackersandslashers:hnsattack_one_handed_light_leftswing_crit",
 *           "damage_multiplier": 1.0,
 *           "haste": 1.5,
 *           "used_hand": "RIGHT",
 *           "trailParticle": "hackersandslashers:trail_slash",
 *           "impact_sound": "hackersandslashers:blade_impact",
 *           "sounds": [
 *             {
 *               "sound": "hackersandslashers:base_whoosh",
 *               "pitch": 1.0,
 *               "volume": 1.0
 *             }
 *           ]
 *         }
 *       ],
 *       "dualHanded": []
 *     },
 *     "onPowerAttack": {
 *       "oneHanded": [
 *         {
 *           "attack": "hackersandslashers:hnsattack_one_handed_strong_rightswing",
 *           "used_hand": "RIGHT",
 *           "damage_multiplier": 2.0,
 *           "haste": 1.0,
 *           "chargeSound": "hackersandslashers:power_attack_charge",
 *           "releaseSound": "hackersandslashers:power_attack_swing",
 *           "dashImpulseStrength": 1.2,
 *           "jumpImpulseStrength": 0.0,
 *           "chargeMovespeedReduction": 0.25,
 *           "autoKickoff": false,
 *           "energyCost": 20.0
 *         }
 *       ],
 *       "dualHanded": []
 *     },
 *     "onGrappleAttack": {
 *       "oneHanded": [],
 *       "dualHanded": []
 *     }
 *   },
 *   "tooltipData": {
 *     "tooltipItemCategory": "Dagger / Light Weapon",
 *     "tooltipItemDescription": "A swift and deadly short blade.",
 *     "tooltipItemLore": "Forged in the shadows of the ancient citadel.",
 *     "tooltipItemAbilities": [
 *       {
 *         "abilityTitle": "Shadow Flurry",
 *         "abilityDescription": "Striking repeatedly increases attack haste by 10%."
 *       }
 *     ]
 *   }
 * }
 * }</pre>
 */
public class WeaponStatOverride {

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

    /**
     * Represents an attribute modifier entry defined in presets or item overrides.
     * Supports flat values, percentage modifiers, and custom equipment slots.
     */
    public static class PresetAttributeModifier {
        public ResourceLocation attribute;
        public double amount;
        public AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
        public EquipmentSlotGroup slot = EquipmentSlotGroup.MAINHAND;

        public PresetAttributeModifier(ResourceLocation attribute, double amount, AttributeModifier.Operation operation, EquipmentSlotGroup slot) {
            this.attribute = attribute;
            this.amount = amount;
            this.operation = operation;
            this.slot = slot;
        }

        public static PresetAttributeModifier fromJson(String key, JsonElement element) {
            ResourceLocation attrId = ResourceLocation.parse(key);
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
                return new PresetAttributeModifier(attrId, element.getAsDouble(), AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND);
            } else if (element.isJsonObject()) {
                JsonObject obj = element.getAsJsonObject();
                double amount = obj.has("amount") ? obj.get("amount").getAsDouble() : 0.0;
                AttributeModifier.Operation op = parseOperation(obj.has("operation") ? obj.get("operation").getAsString() : "add_value");
                EquipmentSlotGroup slot = parseSlot(obj.has("slot") ? obj.get("slot").getAsString() : "mainhand");
                return new PresetAttributeModifier(attrId, amount, op, slot);
            }
            return null;
        }

        public static PresetAttributeModifier fromJson(JsonObject obj) {
            if (!obj.has("attribute")) return null;
            ResourceLocation attrId = ResourceLocation.parse(obj.get("attribute").getAsString());
            double amount = obj.has("amount") ? obj.get("amount").getAsDouble() : 0.0;
            AttributeModifier.Operation op = parseOperation(obj.has("operation") ? obj.get("operation").getAsString() : "add_value");
            EquipmentSlotGroup slot = parseSlot(obj.has("slot") ? obj.get("slot").getAsString() : "mainhand");
            return new PresetAttributeModifier(attrId, amount, op, slot);
        }

        public static AttributeModifier.Operation parseOperation(String op) {
            if (op == null) return AttributeModifier.Operation.ADD_VALUE;
            return switch (op.toLowerCase()) {
                case "add_multiplied_base", "multiply_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                case "add_multiplied_total", "multiply_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                default -> AttributeModifier.Operation.ADD_VALUE;
            };
        }

        public static EquipmentSlotGroup parseSlot(String slot) {
            if (slot == null) return EquipmentSlotGroup.MAINHAND;
            return switch (slot.toLowerCase()) {
                case "offhand" -> EquipmentSlotGroup.OFFHAND;
                case "hand" -> EquipmentSlotGroup.HAND;
                case "head" -> EquipmentSlotGroup.HEAD;
                case "chest" -> EquipmentSlotGroup.CHEST;
                case "legs" -> EquipmentSlotGroup.LEGS;
                case "feet" -> EquipmentSlotGroup.FEET;
                case "armor" -> EquipmentSlotGroup.ARMOR;
                case "any" -> EquipmentSlotGroup.ANY;
                default -> EquipmentSlotGroup.MAINHAND;
            };
        }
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
        public java.util.Map<String, AttributeScalingConfig> attributes = new java.util.HashMap<>();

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
     * Configured attribute modifiers applied to weapons using this preset or override.
     */
    public List<PresetAttributeModifier> attributes = new ArrayList<>();

    public Double getAttributeAmount(ResourceLocation attrId) {
        for (PresetAttributeModifier mod : attributes) {
            if (mod.attribute.equals(attrId)) {
                return mod.amount;
            }
        }
        return null;
    }

    /**
     * Scaling configuration for attributes based on the weapon's level.
     */
    public ProgressionScalingData progressionScaling = null;

    /**
     * Model scale override. Can be defined as a single float or a 3D scale vector [x, y, z].
     * <p><b>Example (scalar):</b> {@code "scale_override": 0.8}</p>
     * <p><b>Example (vector):</b> {@code "scale_override": [1.0, 1.2, 1.0]}</p>
     */
    public List<Float> scale_override = null;

    /**
     * Visual model rendering offset along the X axis.
     * <p><b>Example:</b> {@code "offset_x": 0.0}</p>
     */
    public Float offset_x = null;

    /**
     * Visual model rendering offset along the Y axis.
     * <p><b>Example:</b> {@code "offset_y": -0.1}</p>
     */
    public Float offset_y = null;

    /**
     * Visual model rendering offset along the Z axis.
     * <p><b>Example:</b> {@code "offset_z": 0.0}</p>
     */
    public Float offset_z = null;

    /**
     * Category of the weapon: {@code MELEE} or {@code RANGED}.
     * <p><b>Example:</b> {@code "weaponCategory": "MELEE"}</p>
     */
    public WeaponCategory weaponCategory = null;

    /**
     * Category of the item: {@code WEAPON}, {@code WEAPON_TOOL}, or {@code TOOL}.
     * <p><b>Example:</b> {@code "itemCategory": "WEAPON_TOOL"}</p>
     */
    public net.dndats.hackersandslashers.datapacks.enums.ItemCategory itemCategory = null;

    /**
     * Weapon combat style / archetype (e.g., {@code DAGGER}, {@code SWORD}, {@code KATANA}, {@code GREATSWORD}, etc.).
     * <p><b>Example:</b> {@code "weaponStyle": "DAGGER"}</p>
     */
    public WeaponStyle weaponStyle = null;

    /**
     * Optional list of targets for this override to apply to.
     * Can contain exact item registry names (e.g. "minecraft:iron_sword") or tags (e.g. "#irons_spellbooks:staffs").
     */
    public List<String> target = null;

    /**
     * Handedness requirement: {@code ONE_HANDED} or {@code TWO_HANDED}.
     * <p><b>Example:</b> {@code "handedness": "ONE_HANDED"}</p>
     */
    public WeaponHandedness handedness = null;

    /**
     * Texture icon resource path or identifier used in the HUD/GUI.
     * <p><b>Example:</b> {@code "weaponDisplayIcon": "hackersandslashers:textures/gui/icons/dagger.png"}</p>
     */
    public String weaponDisplayIcon = null;

    /**
     * Moveset definitions containing attacks, animations, damage multipliers, and sound layers.
     * <p><b>Example:</b> See {@link MovesetData}.</p>
     */
    public MovesetData moveset = new MovesetData();

    /**
     * Global fallback attack sound when an attack step does not specify its own sound.
     * <p><b>Example:</b> {@code "attackSound": "hackersandslashers:base_whoosh"}</p>
     */
    public String attackSound = null;

    /**
     * Camera handling parameters (momentum, sway, tilt) for first-person view.
     */
    public WeaponHandlingData handling = new WeaponHandlingData();

    /**
     * Holds player animation mappings for various movement states and stances when holding this weapon.
     *
     * <p><b>JSON Example:</b></p>
     * <pre>{@code
     * "stances": {
     *   "onIdle": "hackersandslashers:hns_one_handed_idle",
     *   "onWalk": "hackersandslashers:one_handed_walk",
     *   "onSprint": "hackersandslashers:one_handed_sprint",
     *   "onSneak": "hackersandslashers:one_handed_sneak",
     *   "onRoll": "hackersandslashers:one_handed_roll",
     *   "onDash": "hackersandslashers:one_handed_dash",
     *   "onKickOff": "hackersandslashers:one_handed_kick_off",
     *   "onAirDash": "hackersandslashers:one_handed_air_dash",
     *   "onAirRoll": "hackersandslashers:one_handed_air_roll",
     *   "onVault": "hackersandslashers:one_handed_vault",
     *   "onBash": "hackersandslashers:one_handed_bash",
     *   "onGrappleHold": "hackersandslashers:hns_one_handed_grapple",
     *   "onPowerChargeOneHanded": "hackersandslashers:charge_slicer",
     *   "onPowerChargeDualHanded": "hackersandslashers:charge_slicer"
     * }
     * }</pre>
     */


    /** Stance animation mappings for player actions with this weapon. */
    public StancesData stances = null;

    /** Hitbox and visual trail override configuration. */
    public WeaponHitboxData hitboxData = null;

    /** Parry particle trail override configuration. */
    public WeaponTrailOverride parryParticle = null;

    /**
     * Represents a single unique ability or passive effect displayed in the weapon tooltip.
     *
     * <p><b>JSON Example:</b></p>
     * <pre>{@code
     * {
     *   "abilityTitle": "Shadow Flurry",
     *   "abilityDescription": "Striking repeatedly increases attack haste by 10%."
     * }
     * }</pre>
     */
    public static class TooltipAbility {
        /** Title or name of the ability. */
        public String abilityTitle;
        /** Detailed description of the ability effect. */
        public String abilityDescription;
        
        /**
         * Deserializes a {@link TooltipAbility} from a JSON object.
         *
         * <p><b>Example:</b></p>
         * <pre>{@code
         * TooltipAbility ability = TooltipAbility.fromJson(abilityJsonObject);
         * }</pre>
         *
         * @param json the JSON object representing the ability
         * @return the parsed {@link TooltipAbility}
         */
        public static TooltipAbility fromJson(JsonObject json) {
            TooltipAbility ability = new TooltipAbility();
            if (json.has("abilityTitle")) ability.abilityTitle = json.get("abilityTitle").getAsString();
            if (json.has("abilityDescription")) ability.abilityDescription = json.get("abilityDescription").getAsString();
            return ability;
        }
    }

    /**
     * Custom tooltip metadata, lore, category titles, and special abilities for item tooltips.
     *
     * <p><b>JSON Example:</b></p>
     * <pre>{@code
     * "tooltipData": {
     *   "tooltipItemCategory": "Dagger / Light Weapon",
     *   "tooltipItemDescription": "A swift and deadly short blade.",
     *   "tooltipItemLore": "Forged in the shadows of the ancient citadel.",
     *   "tooltipItemAbilities": [
     *     {
     *       "abilityTitle": "Shadow Flurry",
     *       "abilityDescription": "Striking repeatedly increases attack haste by 10%."
     *     }
     *   ]
     * }
     * }</pre>
     */
    public static class TooltipData {
        /** Display category shown in the tooltip header (e.g. "Dagger / Light Weapon"). */
        public String tooltipItemCategory = null;
        /** Short summary or flavor text of the weapon. */
        public String tooltipItemDescription = null;
        /** Lore description displayed in the item tooltip. */
        public String tooltipItemLore = null;
        /** List of unique abilities and passives displayed in the tooltip. */
        public List<TooltipAbility> tooltipItemAbilities = new ArrayList<>();
        
        /**
         * Deserializes a {@link TooltipData} instance from a JSON object.
         *
         * <p><b>Example:</b></p>
         * <pre>{@code
         * JsonObject tooltipJson = json.getAsJsonObject("tooltipData");
         * TooltipData data = TooltipData.fromJson(tooltipJson);
         * }</pre>
         *
         * @param json the JSON object containing tooltip fields
         * @return the parsed {@link TooltipData}
         */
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

    /** Custom tooltip styling and lore definitions. */
    public TooltipData tooltipData = null;

    /**
     * Merges this override configuration with a base fallback preset, filling in any unset (null) properties.
     *
     * <p><b>Example:</b></p>
     * <pre>{@code
     * WeaponStatOverride customOverride = WeaponStatOverride.fromJson(customJson);
     * WeaponStatOverride fallbackPreset = WeaponStatOverride.fromJson(presetJson);
     * WeaponStatOverride effectiveStats = customOverride.mergeWith(fallbackPreset);
     * }</pre>
     *
     * @param fallback the default or preset configuration to supply missing fields
     * @return a new merged {@link WeaponStatOverride} instance
     */
    public WeaponStatOverride mergeWith(WeaponStatOverride fallback) {
        WeaponStatOverride merged = new WeaponStatOverride();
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
            Map<String, PresetAttributeModifier> mergedAttrs = new LinkedHashMap<>();
            for (PresetAttributeModifier mod : fallback.attributes) {
                mergedAttrs.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            for (PresetAttributeModifier mod : this.attributes) {
                mergedAttrs.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            merged.attributes = new ArrayList<>(mergedAttrs.values());
        }

        merged.scale_override = this.scale_override != null ? this.scale_override : fallback.scale_override;
        merged.offset_x = this.offset_x != null ? this.offset_x : fallback.offset_x;
        merged.offset_y = this.offset_y != null ? this.offset_y : fallback.offset_y;
        merged.offset_z = this.offset_z != null ? this.offset_z : fallback.offset_z;

        merged.weaponCategory = this.weaponCategory != null ? this.weaponCategory : fallback.weaponCategory;
        merged.weaponStyle = this.weaponStyle != null ? this.weaponStyle : fallback.weaponStyle;
        merged.target = this.target != null ? this.target : fallback.target;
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
            return data;
        }
    }

    /**
     * Parses a {@link WeaponStatOverride} model from a JSON object with backward-compatibility support.
     *
     * <p><b>Example:</b></p>
     * <pre>{@code
     * JsonObject json = GsonHelper.parse(reader);
     * WeaponStatOverride override = WeaponStatOverride.fromJson(json);
     * }</pre>
     *
     * @param json the root JSON object
     * @return the deserialized {@link WeaponStatOverride}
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

    public static WeaponStatOverride fromJson(JsonObject json) {
        WeaponStatOverride override = new WeaponStatOverride();

        if (json.has("handling")) {
            override.handling = WeaponHandlingData.fromJson(json.getAsJsonObject("handling"));
        }

        if (json.has("attributes")) {
            JsonElement attrElem = json.get("attributes");
            if (attrElem.isJsonObject()) {
                JsonObject attrObj = attrElem.getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                    PresetAttributeModifier mod = PresetAttributeModifier.fromJson(entry.getKey(), entry.getValue());
                    if (mod != null) {
                        override.attributes.add(mod);
                    }
                }
            } else if (attrElem.isJsonArray()) {
                for (JsonElement itemElem : attrElem.getAsJsonArray()) {
                    if (itemElem.isJsonObject()) {
                        PresetAttributeModifier mod = PresetAttributeModifier.fromJson(itemElem.getAsJsonObject());
                        if (mod != null) {
                            override.attributes.add(mod);
                        }
                    }
                }
            }
        }

        if (json.has("weaponAttributes")) {
            JsonObject attrJson = json.getAsJsonObject("weaponAttributes");
            override.weaponAttributes = new WeaponAttributes();
            if (attrJson.has("criticalMultiplier")) {
                float val = attrJson.get("criticalMultiplier").getAsFloat();
                override.weaponAttributes.criticalMultiplier = val;
                override.attributes.add(new PresetAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "critical_multiplier"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("attackRange")) {
                float val = attrJson.get("attackRange").getAsFloat();
                override.weaponAttributes.attackRange = val;
                override.attributes.add(new PresetAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_reach"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("armorPenetration")) {
                float val = attrJson.get("armorPenetration").getAsFloat();
                override.weaponAttributes.armorPenetration = val;
                override.attributes.add(new PresetAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "armor_penetration"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("lethality")) {
                float val = attrJson.get("lethality").getAsFloat();
                override.weaponAttributes.lethality = val;
                override.attributes.add(new PresetAttributeModifier(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "lethality"), val, AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND));
            }
            if (attrJson.has("bashKnockbackMultiplier")) {
                override.weaponAttributes.bashKnockbackMultiplier = attrJson.get("bashKnockbackMultiplier").getAsFloat();
            }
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

        if (json.has("target")) {
            JsonElement targetElement = json.get("target");
            if (targetElement.isJsonArray()) {
                List<String> targets = new ArrayList<>();
                for (JsonElement e : targetElement.getAsJsonArray()) {
                    targets.add(e.getAsString());
                }
                override.target = targets;
            } else {
                override.target = List.of(targetElement.getAsString());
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

        if (json.has("itemCategory")) {
            String categoryName = json.get("itemCategory").getAsString().toUpperCase();
            try {
                override.itemCategory = net.dndats.hackersandslashers.datapacks.enums.ItemCategory.valueOf(categoryName);
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.warn("Invalid item category found in datapack: {}", categoryName);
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
            override.moveset = MovesetData.fromJson(json.getAsJsonObject("moveset"));
        }

        if (json.has("stances")) {
            override.stances = StancesData.fromJson(json.getAsJsonObject("stances"));
        } else {
            // Backward compatibility for idleAnimation
            if (json.has("idleAnimation")) {
                StancesData sd = new StancesData();
                sd.onIdle = new StancesData.StanceAnimation(json.get("idleAnimation").getAsString());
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

        if (json.has("progression_scaling")) {
            override.progressionScaling = ProgressionScalingData.fromJson(json.getAsJsonObject("progression_scaling"));
        }

        if (json.has("parryParticle")) {
            override.parryParticle = WeaponTrailOverride.fromJson(json.get("parryParticle"));
        } else if (json.has("parryTrail")) {
            override.parryParticle = WeaponTrailOverride.fromJson(json.get("parryTrail"));
        }

        return override;
    }
}
