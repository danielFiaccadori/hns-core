package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class ItemScriptableObject extends CombatScriptableObject implements TooltipComponent.TooltipTarget {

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

        public static AttributeModifier.Operation parseOperation(String op) {
            if (op == null) return AttributeModifier.Operation.ADD_VALUE;
            return switch (op.toLowerCase()) {
                case "add_multiplied_base", "multiply_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                case "add_multiplied_total", "multiply_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                case "set", "override" -> AttributeModifier.Operation.ADD_VALUE;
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

    public static class TooltipData {
        @HnsProperty("category")
        public String tooltipItemCategory = null;
        @HnsProperty("description")
        public String tooltipItemDescription = null;
        @HnsProperty("lore")
        public String tooltipItemLore = null;
        @HnsProperty("abilities")
        public List<TooltipEntry> tooltipItemAbilities = new ArrayList<>();
    }

    @HnsProperty(value = "itemCategory", scope = PropertyScope.SETUP_ONLY)
    public ItemCategory itemCategory = ItemCategory.WEAPON;
    public List<ScriptAttributeModifier> attributes = new ArrayList<>();
    public TooltipData tooltipData = null;

    public ItemScriptableObject() {
        super();
    }

    public ItemScriptableObject(ResourceLocation id) {
        super(id);
    }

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

    public List<ScriptAttributeModifier> attributes() {
        return this.attributes;
    }

    public List<TooltipEntry> tooltipAbilities() {
        return this.tooltipData != null ? this.tooltipData.tooltipItemAbilities : Collections.emptyList();
    }

    @Override
    public void setTooltipData(TooltipData tooltipData) {
        this.tooltipData = tooltipData;
    }
}

