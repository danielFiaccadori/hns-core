package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.CombatSoundComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.ProgressionScalingComponent;
import net.dndats.hnscript.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponAttributesComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponDisplayIconComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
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

        if (this.id != null) {
            merged.setId(this.id);
        } else if (fallback.id != null) {
            merged.setId(fallback.id);
        }

        if (!fallback.getStaticVariables().isEmpty() || !this.getStaticVariables().isEmpty()) {
            merged.getStaticVariables().putAll(fallback.getStaticVariables());
            merged.getStaticVariables().putAll(this.getStaticVariables());
        }
        if (!fallback.getInitialLocalVariables().isEmpty() || !this.getInitialLocalVariables().isEmpty()) {
            merged.getInitialLocalVariables().putAll(fallback.getInitialLocalVariables());
            merged.getInitialLocalVariables().putAll(this.getInitialLocalVariables());
        }
        if (!fallback.getPersistentVariables().isEmpty() || !this.getPersistentVariables().isEmpty()) {
            merged.getPersistentVariables().putAll(fallback.getPersistentVariables());
            merged.getPersistentVariables().putAll(this.getPersistentVariables());
        }
        if (!fallback.getEventBlocks().isEmpty() || !this.getEventBlocks().isEmpty()) {
            merged.getEventBlocks().putAll(fallback.getEventBlocks());
            merged.getEventBlocks().putAll(this.getEventBlocks());
        }

        merged.copyComponentsFrom(fallback);
        merged.copyComponentsFrom(this);
        AbilitiesComponent fallbackAbilities = fallback.getComponent(AbilitiesComponent.class);
        AbilitiesComponent selfAbilities = this.getComponent(AbilitiesComponent.class);
        if (fallbackAbilities != null && selfAbilities != null) {
            merged.addComponent(selfAbilities.mergeWith(fallbackAbilities));
        }
        merged.rebuildComponents();

        return merged;
    }

    /**
     * Reconstructs transient {@link net.dndats.hackersandslashers.scripting.components.ScriptComponent}
     * attachments from populated fields (e.g., after Gson network deserialization).
     */
    public void rebuildComponents() {
        if (this.attributes != null && !this.attributes.isEmpty()) {
            addComponent(new AttributesComponent(this.attributes));
        }
        if (this.weaponAttributes != null) {
            addComponent(new WeaponAttributesComponent(this.weaponAttributes));
        }
        if (this.tooltipData != null) {
            addComponent(new TooltipComponent(this.tooltipData));
        }
        if (this.handling != null) {
            addComponent(new WeaponHandlingComponent(this.handling));
        }
        if (this.hitboxData != null) {
            addComponent(new HitboxComponent(this.hitboxData));
        }
        if (this.progressionScaling != null) {
            addComponent(new ProgressionScalingComponent(this.progressionScaling));
        }
        if (this.weaponDisplayIcon != null) {
            addComponent(new WeaponDisplayIconComponent(this.weaponDisplayIcon));
        }
        if (this.attackSound != null) {
            addComponent(new CombatSoundComponent(this.attackSound));
        }
        if (this.scale_override != null || this.offset_x != null || this.offset_y != null || this.offset_z != null) {
            addComponent(new VisualTransformComponent(this.scale_override, this.offset_x, this.offset_y, this.offset_z));
        }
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

        /** Optional weapon motion VFX override configured for movement/handling flourishes. */
        public WeaponTrailOverride weaponVfx = null;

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
            merged.weaponVfx = this.weaponVfx != null ? this.weaponVfx : fallback.weaponVfx;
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
            if (json.has("weaponVfx")) {
                data.weaponVfx = WeaponTrailOverride.fromJson(json.get("weaponVfx"));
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
        JsonObject setup = SetupValidator.requireSetupBlock(json, "combat_item");
        CombatItem item = new CombatItem();

        parseTargets(setup, item);
        boolean hasTargets = (item.byIdentifier != null && !item.byIdentifier.isEmpty())
                || (item.byKeywords != null && !item.byKeywords.isEmpty());
        if (!hasTargets) {
            throw new IllegalArgumentException(
                    "Missing required non-empty 'applyTo' (or 'target') inside 'setup' of combat_item."
            );
        }

        item.itemCategory = ItemCategory.valueOf(
                SetupValidator.requireNonBlankString(setup, "itemCategory", "combat_item").toUpperCase()
        );
        item.handedness = WeaponHandedness.valueOf(
                SetupValidator.requireNonBlankString(setup, "handedness", "combat_item").toUpperCase()
        );

        if (item.itemCategory == ItemCategory.WEAPON) {
            ResourceLocation resolvedStyle = ScriptIdHelper.resolveScriptId(
                    SetupValidator.requireNonBlankString(setup, "fightstyle", "combat_item")
            );
            item.fightstyle = resolvedStyle != null ? resolvedStyle.toString() : null;
        } else if (setup.has("fightstyle") && !setup.get("fightstyle").isJsonNull()) {
            ResourceLocation resolvedStyle = ScriptIdHelper.resolveScriptId(setup.get("fightstyle").getAsString());
            if (resolvedStyle != null) {
                item.fightstyle = resolvedStyle.toString();
            }
        }

        parseOptionalSetupFields(setup, json, item);
        item.populateLooseComponents(json);
        item.parseEventsFromJson(json);

        return item;
    }

    private static void parseTargets(JsonObject setup, CombatItem item) {
        if (setup.has("applyTo") && setup.get("applyTo").isJsonObject()) {
            JsonObject applyToJson = setup.getAsJsonObject("applyTo");

            String idKey = applyToJson.has("byIdentifier") ? "byIdentifier"
                    : (applyToJson.has("byIdentifiers") ? "byIdentifiers" : null);
            if (idKey != null && !applyToJson.get(idKey).isJsonNull()) {
                item.byIdentifier = readStringOrList(applyToJson.get(idKey), false);
            }

            String kwKey = applyToJson.has("byKeywords") ? "byKeywords"
                    : (applyToJson.has("byKeyword") ? "byKeyword" : null);
            if (kwKey != null && !applyToJson.get(kwKey).isJsonNull()) {
                item.byKeywords = readStringOrList(applyToJson.get(kwKey), true);
            }
        }

        if (setup.has("target") && !setup.get("target").isJsonNull()) {
            List<String> targets = readStringOrList(setup.get("target"), false);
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
    }

    private static List<String> readStringOrList(JsonElement elem, boolean lowercase) {
        List<String> list = new ArrayList<>();
        if (elem.isJsonArray()) {
            for (JsonElement entry : elem.getAsJsonArray()) {
                if (!entry.isJsonNull()) {
                    String val = entry.getAsString().trim();
                    if (!val.isEmpty()) {
                        list.add(lowercase ? val.toLowerCase() : val);
                    }
                }
            }
        } else if (elem.isJsonPrimitive()) {
            String val = elem.getAsString().trim();
            if (!val.isEmpty()) {
                list.add(lowercase ? val.toLowerCase() : val);
            }
        }
        return list;
    }

    private static void parseOptionalSetupFields(JsonObject setup, JsonObject rootJson, CombatItem item) {
        String weaponCatStr = getOptionalString(setup, rootJson, "weaponCategory");
        if (weaponCatStr != null) {
            item.weaponCategory = WeaponCategory.valueOf(weaponCatStr.toUpperCase());
        }

        String weaponStyleStr = getOptionalString(setup, rootJson, "weaponStyle");
        if (weaponStyleStr != null) {
            item.weaponStyle = weaponStyleStr;
        }

        String rawUltimate = getOptionalString(setup, rootJson, "ultimate");
        if (rawUltimate == null) {
            rawUltimate = getOptionalString(setup, rootJson, "ultimate_ability");
        }
        if (rawUltimate != null) {
            item.ultimateId = ScriptIdHelper.resolveScriptId(rawUltimate);
        }

        JsonObject movesetObj = getOptionalObject(setup, rootJson, "moveset");
        if (movesetObj != null) {
            item.moveset = MovesetData.fromJson(movesetObj);
        }

        JsonObject stancesObj = getOptionalObject(setup, rootJson, "stances");
        if (stancesObj != null) {
            item.stances = StancesData.fromJson(stancesObj);
        }
    }

    private static String getOptionalString(JsonObject primary, JsonObject fallback, String key) {
        JsonObject source = primary.has(key) ? primary : (fallback.has(key) ? fallback : null);
        if (source == null || source.get(key).isJsonNull()) {
            return null;
        }
        String value = source.get(key).getAsString().trim();
        return value.isEmpty() ? null : value;
    }

    private static JsonObject getOptionalObject(JsonObject primary, JsonObject fallback, String key) {
        JsonObject source = primary.has(key) ? primary : (fallback.has(key) ? fallback : null);
        if (source == null || !source.get(key).isJsonObject()) {
            return null;
        }
        return source.getAsJsonObject(key);
    }
}
