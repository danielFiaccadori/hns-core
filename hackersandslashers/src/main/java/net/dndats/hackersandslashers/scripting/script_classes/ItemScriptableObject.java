package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract base class for scriptable objects that represent or augment items.
 * Centralizes item attributes, category classification, and tooltip metadata.
 */
public abstract class ItemScriptableObject extends CombatScriptableObject {

    /**
     * Represents an attribute modifier entry defined in item scripts or augments.
     */
    public static class ScriptAttributeModifier {
        public ResourceLocation attribute;
        public double amount;
        public AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
        public EquipmentSlotGroup slot = EquipmentSlotGroup.MAINHAND;
        public boolean isSet = false;

        public ScriptAttributeModifier(ResourceLocation attribute, double amount, AttributeModifier.Operation operation, EquipmentSlotGroup slot) {
            this(attribute, amount, operation, slot, false);
        }

        public ScriptAttributeModifier(ResourceLocation attribute, double amount, AttributeModifier.Operation operation, EquipmentSlotGroup slot, boolean isSet) {
            this.attribute = attribute;
            this.amount = amount;
            this.operation = operation;
            this.slot = slot;
            this.isSet = isSet;
        }

        /**
         * Parses a modifier from a key-value entry (where the key is the attribute ID).
         *
         * @param key     The attribute {@link ResourceLocation} string.
         * @param element The JSON element defining value or full modifier block.
         * @return The parsed {@link ScriptAttributeModifier}, or {@code null} if invalid.
         */
        public static ScriptAttributeModifier parseFromEntry(String key, JsonElement element) {
            boolean keySet = false;
            String cleanKey = key;
            if (cleanKey.startsWith("set ")) {
                cleanKey = cleanKey.substring(4).trim();
                keySet = true;
            } else if (cleanKey.startsWith("set:")) {
                cleanKey = cleanKey.substring(4).trim();
                keySet = true;
            }

            ResourceLocation attrId = ResourceLocation.parse(cleanKey);
            if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
                return new ScriptAttributeModifier(attrId, element.getAsDouble(), AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.MAINHAND, keySet);
            } else if (element.isJsonObject()) {
                JsonObject obj = element.getAsJsonObject();
                double amount = obj.has("amount") ? obj.get("amount").getAsDouble() : 0.0;
                String opStr = obj.has("operation") ? obj.get("operation").getAsString() : "add_value";
                boolean isSet = keySet || "set".equalsIgnoreCase(opStr) || "override".equalsIgnoreCase(opStr);
                AttributeModifier.Operation op = parseOperation(opStr);
                EquipmentSlotGroup slot = parseSlot(obj.has("slot") ? obj.get("slot").getAsString() : "mainhand");
                return new ScriptAttributeModifier(attrId, amount, op, slot, isSet);
            }
            return null;
        }

        /**
         * Parses a modifier from a standard {@link JsonObject}.
         *
         * @param obj The JSON object containing attribute, amount, operation, and slot.
         * @return The parsed {@link ScriptAttributeModifier}, or {@code null} if invalid.
         */
        public static ScriptAttributeModifier parseFromObject(JsonObject obj) {
            if (!obj.has("attribute")) return null;
            ResourceLocation attrId = ResourceLocation.parse(obj.get("attribute").getAsString());
            double amount = obj.has("amount") ? obj.get("amount").getAsDouble() : 0.0;
            String opStr = obj.has("operation") ? obj.get("operation").getAsString() : "add_value";
            boolean isSet = "set".equalsIgnoreCase(opStr) || "override".equalsIgnoreCase(opStr);
            AttributeModifier.Operation op = parseOperation(opStr);
            EquipmentSlotGroup slot = parseSlot(obj.has("slot") ? obj.get("slot").getAsString() : "mainhand");
            return new ScriptAttributeModifier(attrId, amount, op, slot, isSet);
        }

        /**
         * Parses an attribute modifier operation string.
         *
         * @param op The string name of the operation.
         * @return The matching AttributeModifier.Operation.
         */
        public static AttributeModifier.Operation parseOperation(String op) {
            if (op == null) return AttributeModifier.Operation.ADD_VALUE;
            return switch (op.toLowerCase()) {
                case "add_multiplied_base", "multiply_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                case "add_multiplied_total", "multiply_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                case "set", "override" -> AttributeModifier.Operation.ADD_VALUE;
                default -> AttributeModifier.Operation.ADD_VALUE;
            };
        }

        /**
         * Parses an equipment slot group from a string.
         *
         * @param slot The slot string identifier.
         * @return The matching EquipmentSlotGroup.
         */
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

    /**
     * @deprecated Legacy alias for {@link ScriptAttributeModifier}.
     */
    @Deprecated
    public static class PresetAttributeModifier extends ScriptAttributeModifier {
        public PresetAttributeModifier(ResourceLocation attribute, double amount, AttributeModifier.Operation operation, EquipmentSlotGroup slot) {
            super(attribute, amount, operation, slot);
        }
    }

    /**
     * @deprecated Use top-level {@link TooltipEntry} with {@code icon}, {@code title}, and {@code description} fields.
     */
    @Deprecated
    public static class TooltipAbility extends TooltipEntry {
        public TooltipAbility() {
        }

        public TooltipAbility(String title, String description) {
            super(null, title, description);
        }

        public TooltipAbility(String icon, String title, String description) {
            super(icon, title, description);
        }
    }

    /**
     * Custom tooltip metadata, lore, category titles, and attachable tooltip entries for item tooltips.
     */
    public static class TooltipData {
        @HnsProperty("tooltipItemCategory")
        public String tooltipItemCategory = null;
        @HnsProperty("tooltipItemDescription")
        public String tooltipItemDescription = null;
        @HnsProperty("tooltipItemLore")
        public String tooltipItemLore = null;
        @HnsProperty(value = "tooltipItemAbilities", aliases = {"tooltipAbilities", "descriptions"})
        public List<TooltipEntry> tooltipItemAbilities = new ArrayList<>();
    }

    public ItemCategory itemCategory = ItemCategory.WEAPON;
    public List<ScriptAttributeModifier> attributes = new ArrayList<>();
    public TooltipData tooltipData = null;

    public ItemScriptableObject() {
        super();
    }

    public ItemScriptableObject(ResourceLocation id) {
        super(id);
    }

    /**
     * Gets the amount for a specific attribute if present in this item definition.
     *
     * @param attrId The attribute ResourceLocation.
     * @return The attribute value amount, or null if not defined.
     */
    public Double getAttributeAmount(ResourceLocation attrId) {
        if (attrId == null) {
            return null;
        }
        for (ScriptAttributeModifier mod : attributes) {
            if (attrId.equals(mod.attribute)) {
                return mod.amount;
            }
        }
        return null;
    }

    /**
     * Record-style getter for the attributes list.
     *
     * @return List of attribute modifiers.
     */
    public List<ScriptAttributeModifier> attributes() {
        return this.attributes;
    }

    /**
     * Record-style getter for tooltip entries.
     *
     * @return List of tooltip entries.
     */
    public List<TooltipEntry> tooltipAbilities() {
        return this.tooltipData != null ? this.tooltipData.tooltipItemAbilities : Collections.emptyList();
    }
}

