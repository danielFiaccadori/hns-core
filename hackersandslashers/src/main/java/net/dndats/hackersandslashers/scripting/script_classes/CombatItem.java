package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.HitboxComponent;
import net.dndats.hackersandslashers.scripting.components.ProgressionScalingComponent;
import net.dndats.hackersandslashers.scripting.components.SynergiesComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.components.WeaponHandlingComponent;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@HnsObject(value = "combat_item", syncOrder = 30)
public class CombatItem extends ItemScriptableObject {

    public static class ApplyToConfig {
        @HnsProperty("byIdentifier")
        public List<String> byIdentifier = new ArrayList<>();

        @HnsProperty("byKeywords")
        public List<String> byKeywords = new ArrayList<>();
    }

    public static class ProgressionScalingData {
        public static class AttributeScalingConfig {
            @HnsProperty("incrementPerLevel")
            public float incrementPerLevel = 0.0f;

            @HnsProperty("cap")
            public float cap = 0.0f;
        }

        @HnsProperty("experienceCurve")
        public String experienceCurve = "linear";

        @HnsProperty("attributes")
        public Map<String, AttributeScalingConfig> attributes = new HashMap<>();
    }

    public ProgressionScalingData progressionScaling = null;
    public List<Float> scale = null;
    public List<Float> offset = null;

    @HnsProperty(value = "fightstyle", scope = PropertyScope.SETUP_ONLY, scriptRef = true)
    public String fightstyle = null;

    @HnsProperty(value = "weaponCategory", scope = PropertyScope.SETUP_ONLY, required = true)
    public WeaponCategory weaponCategory = null;

    @HnsProperty(value = "weaponStyle", scope = PropertyScope.SETUP_ONLY)
    public String weaponStyle = null;

    /**
     * Item targeting block inside {@code setup { ... }} ({@code byIdentifier} and {@code byKeywords}).
     */
    @HnsComponent(value = "applyTo", scope = PropertyScope.SETUP_ONLY)
    public ApplyToConfig applyTo = null;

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
    @HnsProperty(value = "handedness", scope = PropertyScope.SETUP_ONLY, required = true)
    public WeaponHandedness handedness = null;

    /**
     * Whether this item can execute independent attacks/actions while held in the offhand
     * (even when the main hand is empty or holds a non-weapon item).
     */
    @HnsProperty(value = "canOffhandAttack", scope = PropertyScope.SETUP_ONLY)
    public boolean canOffhandAttack = false;

    /**
     * Camera handling parameters (momentum, sway, tilt) for first-person view.
     */
    public WeaponHandlingData handling = new WeaponHandlingData();

    /** Hitbox and visual trail override configuration. */
    public WeaponHitboxData hitboxData = null;

    /**
     * Runtime moveset resolved from the referenced {@link FightStyle}.
     */
    public MovesetData moveset = new MovesetData();

    /**
     * Runtime stance animations resolved from the referenced {@link FightStyle}.
     */
    public StancesData stances = null;

    public Map<String, SynergyData> synergies = new LinkedHashMap<>();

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

        merged.scale = this.scale != null ? this.scale : fallback.scale;
        merged.offset = this.offset != null ? this.offset : fallback.offset;

        merged.fightstyle = this.fightstyle != null ? this.fightstyle : fallback.fightstyle;
        merged.weaponCategory = this.weaponCategory != null ? this.weaponCategory : fallback.weaponCategory;
        merged.weaponStyle = this.weaponStyle != null ? this.weaponStyle : fallback.weaponStyle;
        merged.byIdentifier = this.byIdentifier != null ? this.byIdentifier : fallback.byIdentifier;
        merged.byKeywords = this.byKeywords != null ? this.byKeywords : fallback.byKeywords;
        merged.handedness = this.handedness != null ? this.handedness : fallback.handedness;
        merged.canOffhandAttack = this.canOffhandAttack || fallback.canOffhandAttack;

        merged.moveset = this.moveset != null ? this.moveset : fallback.moveset;

        if (this.stances != null) {
            merged.stances = this.stances.mergeWith(fallback.stances);
        } else {
            merged.stances = fallback.stances;
        }

        if (fallback.synergies != null && !fallback.synergies.isEmpty()) {
            merged.synergies.putAll(fallback.synergies);
        }
        if (this.synergies != null && !this.synergies.isEmpty()) {
            merged.synergies.putAll(this.synergies);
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
        if (!fallback.getPublicVariables().isEmpty() || !this.getPublicVariables().isEmpty()) {
            merged.getPublicVariables().addAll(fallback.getPublicVariables());
            merged.getPublicVariables().addAll(this.getPublicVariables());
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
        if (this.scale != null || this.offset != null) {
            addComponent(new VisualTransformComponent(this.scale, this.offset));
        }
        if (this.synergies != null && !this.synergies.isEmpty()) {
            addComponent(new SynergiesComponent(this.synergies));
        }
    }

    /**
     * Data object defining camera handling parameters (momentum, sway, tilt).
     */
    public static class WeaponHandlingData {
        @HnsProperty("weight")
        public float weight = 1.0f;
        @HnsProperty("inertiaTilt")
        public float inertia_tilt = 0.0f;
        @HnsProperty("weaponInertiaTilt")
        public float weapon_inertia_tilt = 0.0f;
        @HnsProperty("handInertiaTilt")
        public float hand_inertia_tilt = 0.0f;
        @HnsProperty("momentumSpeed")
        public float momentum_speed = 0.85f;
        @HnsProperty("swayAmplitude")
        public float sway_amplitude = 0.15f;
        @HnsProperty("swaySpeed")
        public float sway_speed = 1.0f;
        @HnsProperty("crouchDrop")
        public float crouch_drop = -1.5f;

        /** Optional weapon motion VFX override configured for movement/handling flourishes. */
        @HnsProperty("weaponVfx")
        public WeaponTrailOverride weaponVfx = null;

        public transient Set<String> definedFields = new HashSet<>();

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

        public WeaponHandlingData mergePresentWith(WeaponHandlingData fallback) {
            if (fallback == null || this.definedFields.isEmpty()) {
                return mergeWith(fallback);
            }
            WeaponHandlingData merged = new WeaponHandlingData();
            merged.weight = this.definedFields.contains("weight") ? this.weight : fallback.weight;
            merged.inertia_tilt = this.definedFields.contains("inertiaTilt") ? this.inertia_tilt : fallback.inertia_tilt;
            boolean hasInertia = this.definedFields.contains("inertiaTilt");
            merged.weapon_inertia_tilt = (this.definedFields.contains("weaponInertiaTilt") || hasInertia)
                    ? this.weapon_inertia_tilt : fallback.weapon_inertia_tilt;
            merged.hand_inertia_tilt = (this.definedFields.contains("handInertiaTilt") || hasInertia)
                    ? this.hand_inertia_tilt : fallback.hand_inertia_tilt;
            merged.momentum_speed = this.definedFields.contains("momentumSpeed") ? this.momentum_speed : fallback.momentum_speed;
            merged.sway_amplitude = this.definedFields.contains("swayAmplitude") ? this.sway_amplitude : fallback.sway_amplitude;
            merged.sway_speed = this.definedFields.contains("swaySpeed") ? this.sway_speed : fallback.sway_speed;
            merged.crouch_drop = this.definedFields.contains("crouchDrop") ? this.crouch_drop : fallback.crouch_drop;
            merged.weaponVfx = this.weaponVfx != null ? this.weaponVfx : fallback.weaponVfx;
            return merged;
        }

        @HnsPostLoad
        private void applyInertiaTiltDefaults(JsonObject json) {
            if (json != null) {
                this.definedFields.addAll(json.keySet());
                if (json.has("inertiaTilt")) {
                    if (!json.has("weaponInertiaTilt")) {
                        this.weapon_inertia_tilt = this.inertia_tilt;
                    }
                    if (!json.has("handInertiaTilt")) {
                        this.hand_inertia_tilt = this.inertia_tilt;
                    }
                }
            }
        }
    }

    public boolean hasProgressionRequirements() {
        if (this.progressionScaling != null) return true;
        return hasMovesetProgressionRequirements(this.moveset);
    }

    private static boolean hasMovesetProgressionRequirements(MovesetData moveset) {
        if (moveset == null) return false;
        return hasStepProgressionRequirements(moveset.onBasicAttack)
                || hasStepProgressionRequirements(moveset.onMountedAttack);
    }

    private static boolean hasStepProgressionRequirements(List<WeaponComboStep> steps) {
        if (steps == null) return false;
        for (WeaponComboStep step : steps) {
            if (step != null && step.requiredLevel > 0) {
                return true;
            }
        }
        return false;
    }

    @HnsPostLoad
    private void finalizeCombatItem(JsonObject rootJson) {
        if (this.itemCategory == null) {
            throw new IllegalArgumentException("Missing required property 'itemCategory' inside 'setup' of combat_item.");
        }

        if (this.applyTo != null) {
            if (this.applyTo.byIdentifier != null && !this.applyTo.byIdentifier.isEmpty()) {
                List<String> cleanedIds = new ArrayList<>(this.applyTo.byIdentifier.size());
                for (String s : this.applyTo.byIdentifier) {
                    if (s != null && !s.isBlank()) {
                        cleanedIds.add(s.trim());
                    }
                }
                this.byIdentifier = cleanedIds;
            }
            if (this.applyTo.byKeywords != null && !this.applyTo.byKeywords.isEmpty()) {
                List<String> cleanedKeywords = new ArrayList<>(this.applyTo.byKeywords.size());
                for (String kw : this.applyTo.byKeywords) {
                    if (kw != null && !kw.isBlank()) {
                        cleanedKeywords.add(kw.trim().toLowerCase(Locale.ROOT));
                    }
                }
                this.byKeywords = cleanedKeywords;
            }
        }

        boolean hasTargets = (this.byIdentifier != null && !this.byIdentifier.isEmpty())
                || (this.byKeywords != null && !this.byKeywords.isEmpty());
        if (this.itemCategory != ItemCategory.UNARMED && !hasTargets) {
            throw new IllegalArgumentException(
                    "Missing required non-empty 'applyTo' inside 'setup' of combat_item."
            );
        }

        if ((this.itemCategory == ItemCategory.WEAPON || this.itemCategory == ItemCategory.UNARMED)
                && (this.fightstyle == null || this.fightstyle.isBlank())) {
            throw new IllegalArgumentException(
                    "Missing required non-blank property 'fightstyle' inside 'setup' of combat_item."
            );
        }

        if (this.moveset == null) {
            this.moveset = new MovesetData();
        }
    }
}
