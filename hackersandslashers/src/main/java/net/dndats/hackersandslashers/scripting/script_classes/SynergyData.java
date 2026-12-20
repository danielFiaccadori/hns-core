package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AttributesComponent;
import net.dndats.hackersandslashers.scripting.components.VisualTransformComponent;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.utils.helper.ScriptNestedEventHelper;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SynergyData {

    @HnsProperty(value = "fightstyle", scriptRef = true)
    public String fightstyle = null;

    @HnsProperty("weaponCategory")
    public WeaponCategory weaponCategory = null;

    @HnsProperty("weaponStyle")
    public String weaponStyle = null;

    @HnsProperty("handedness")
    public WeaponHandedness handedness = null;

    @HnsProperty("canOffhandAttack")
    public Boolean canOffhandAttack = null;

    @HnsProperty("itemCategory")
    public ItemCategory itemCategory = null;

    @HnsProperty("scale")
    public List<Float> scale = null;

    @HnsProperty("offset")
    public List<Float> offset = null;

    @HnsComponent("attributes")
    public AttributesComponent attributes = null;

    @HnsComponent("abilities")
    public AbilitiesComponent abilities = null;

    @HnsComponent("handling")
    public CombatItem.WeaponHandlingData handling = null;

    @HnsComponent("hitboxData")
    public WeaponHitboxData hitboxData = null;

    @HnsComponent("visualTransform")
    public VisualTransformComponent visualTransform = null;

    @HnsProperty("tooltip")
    public ItemScriptableObject.TooltipData tooltip = null;

    @HnsComponent("progressionScaling")
    public CombatItem.ProgressionScalingData progressionScaling = null;

    @HnsProperty("events")
    private transient JsonObject rawEventsJson = null;

    public Map<String, Map<String, JsonObject>> events = new HashMap<>();
    public transient Map<String, ScriptEventBlock> eventBlocks = new HashMap<>();

    @HnsPostLoad
    private void onLoad() {
        if (this.rawEventsJson != null) {
            ScriptNestedEventHelper.parseNestedEvents(this.rawEventsJson, this.events, this.eventBlocks);
        }
        if (this.visualTransform != null) {
            if (this.scale == null && this.visualTransform.getScale() != null) {
                this.scale = this.visualTransform.getScale();
            }
            if (this.offset == null && this.visualTransform.getOffset() != null) {
                this.offset = this.visualTransform.getOffset();
            }
        }
    }

    public CombatItem applyTo(CombatItem base) {
        if (base == null) {
            return null;
        }

        CombatItem merged = base.mergeWith(base);

        if (this.itemCategory != null) {
            merged.itemCategory = this.itemCategory;
        }
        if (this.weaponCategory != null) {
            merged.weaponCategory = this.weaponCategory;
        }
        if (this.weaponStyle != null) {
            merged.weaponStyle = this.weaponStyle;
        }
        if (this.handedness != null) {
            merged.handedness = this.handedness;
        }
        if (this.canOffhandAttack != null) {
            merged.canOffhandAttack = this.canOffhandAttack;
        }
        if (this.scale != null) {
            merged.scale = this.scale;
        }
        if (this.offset != null) {
            merged.offset = this.offset;
        }
        if (this.progressionScaling != null) {
            merged.progressionScaling = this.progressionScaling;
        }

        if (this.attributes != null && !this.attributes.getModifiers().isEmpty()) {
            Map<String, ItemScriptableObject.ScriptAttributeModifier> attrMap = new LinkedHashMap<>();
            for (ItemScriptableObject.ScriptAttributeModifier mod : merged.attributes) {
                attrMap.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            for (ItemScriptableObject.ScriptAttributeModifier mod : this.attributes.getModifiers()) {
                attrMap.put(mod.attribute.toString() + "@" + mod.slot.getSerializedName(), mod);
            }
            merged.attributes = new ArrayList<>(attrMap.values());
        }

        if (this.abilities != null && !this.abilities.isEmptyComponent()) {
            AbilitiesComponent baseAbilities = merged.getComponent(AbilitiesComponent.class);
            merged.addComponent(baseAbilities != null ? this.abilities.mergeWith(baseAbilities) : this.abilities);
        }

        if (this.handling != null) {
            merged.handling = this.handling.mergePresentWith(merged.handling);
        }

        if (this.hitboxData != null) {
            merged.hitboxData = this.hitboxData.mergeWith(merged.hitboxData);
        }

        if (this.tooltip != null) {
            merged.tooltipData = mergeTooltip(this.tooltip, merged.tooltipData);
        }

        if (!this.events.isEmpty()) {
            merged.getEvents().putAll(this.events);
        }
        if (!this.eventBlocks.isEmpty()) {
            merged.getEventBlocks().putAll(this.eventBlocks);
        }

        if (this.fightstyle != null && !this.fightstyle.isBlank()) {
            merged.fightstyle = this.fightstyle;
            ResourceLocation styleId = ScriptIdHelper.resolveScriptId(this.fightstyle);
            FightStyle style = styleId != null ? FightStyleLoader.INSTANCE.getStyle(styleId) : null;
            if (style != null) {
                if (style.stances != null) {
                    merged.stances = merged.stances != null ? style.stances.mergeWith(merged.stances) : style.stances;
                }
                if (style.moveset != null && !style.moveset.isEmpty()) {
                    merged.moveset = merged.moveset != null ? style.moveset.mergeWith(merged.moveset) : style.moveset;
                }
                if (!style.getEvents().isEmpty()) {
                    merged.getEvents().putAll(style.getEvents());
                }
                if (!style.getEventBlocks().isEmpty()) {
                    merged.getEventBlocks().putAll(style.getEventBlocks());
                }
            }
        }

        merged.rebuildComponents();
        return merged;
    }

    private static ItemScriptableObject.TooltipData mergeTooltip(
            ItemScriptableObject.TooltipData override,
            ItemScriptableObject.TooltipData fallback
    ) {
        if (fallback == null) {
            return override;
        }
        ItemScriptableObject.TooltipData merged = new ItemScriptableObject.TooltipData();
        merged.tooltipItemCategory = override.tooltipItemCategory != null ? override.tooltipItemCategory : fallback.tooltipItemCategory;
        merged.tooltipItemDescription = override.tooltipItemDescription != null ? override.tooltipItemDescription : fallback.tooltipItemDescription;
        merged.tooltipItemLore = override.tooltipItemLore != null ? override.tooltipItemLore : fallback.tooltipItemLore;
        merged.tooltipItemAbilities = (override.tooltipItemAbilities != null && !override.tooltipItemAbilities.isEmpty())
                ? override.tooltipItemAbilities
                : fallback.tooltipItemAbilities;
        return merged;
    }
}
