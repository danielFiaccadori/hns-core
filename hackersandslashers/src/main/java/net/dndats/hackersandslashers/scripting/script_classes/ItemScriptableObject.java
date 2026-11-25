package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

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
         * Deserializes a modifier from a key-value entry (where key is attribute ID).
         *
         * @param key     The attribute ResourceLocation string.
         * @param element The JsonElement defining value or full object.
         * @return The parsed ScriptAttributeModifier, or null if invalid.
         */
        public static ScriptAttributeModifier fromJson(String key, JsonElement element) {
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
         * Deserializes a modifier from a standard JsonObject.
         *
         * @param obj The JsonObject containing attribute, amount, operation, and slot.
         * @return The parsed ScriptAttributeModifier, or null if invalid.
         */
        public static ScriptAttributeModifier fromJson(JsonObject obj) {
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

        public static PresetAttributeModifier fromJson(String key, JsonElement element) {
            ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(key, element);
            return mod != null ? new PresetAttributeModifier(mod.attribute, mod.amount, mod.operation, mod.slot) : null;
        }

        public static PresetAttributeModifier fromJson(JsonObject obj) {
            ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(obj);
            return mod != null ? new PresetAttributeModifier(mod.attribute, mod.amount, mod.operation, mod.slot) : null;
        }
    }

    /**
     * Represents a single unique ability or passive effect displayed in item tooltips.
     */
    public static class TooltipAbility {
        public String icon;
        public String abilityTitle;
        public String abilityDescription;

        public TooltipAbility() {
        }

        public TooltipAbility(String abilityTitle, String abilityDescription) {
            this(null, abilityTitle, abilityDescription);
        }

        public TooltipAbility(String icon, String abilityTitle, String abilityDescription) {
            this.icon = icon;
            this.abilityTitle = abilityTitle;
            this.abilityDescription = abilityDescription;
        }

        /**
         * Deserializes a TooltipAbility from a JsonObject.
         *
         * @param json The JsonObject containing abilityTitle, abilityDescription, and optional icon.
         * @return The parsed TooltipAbility instance.
         */
        public static TooltipAbility fromJson(JsonObject json) {
            TooltipAbility ability = new TooltipAbility();
            if (json.has("icon") && !json.get("icon").isJsonNull()) {
                ability.icon = json.get("icon").getAsString();
            } else if (json.has("abilityIcon") && !json.get("abilityIcon").isJsonNull()) {
                ability.icon = json.get("abilityIcon").getAsString();
            }
            if (json.has("abilityTitle") && !json.get("abilityTitle").isJsonNull()) {
                ability.abilityTitle = json.get("abilityTitle").getAsString();
            } else if (json.has("title") && !json.get("title").isJsonNull()) {
                ability.abilityTitle = json.get("title").getAsString();
            } else if (json.has("tooltipTitle") && !json.get("tooltipTitle").isJsonNull()) {
                ability.abilityTitle = json.get("tooltipTitle").getAsString();
            }
            if (json.has("abilityDescription") && !json.get("abilityDescription").isJsonNull()) {
                ability.abilityDescription = json.get("abilityDescription").getAsString();
            } else if (json.has("description") && json.get("description").isJsonNull() == false && json.get("description").isJsonPrimitive()) {
                ability.abilityDescription = json.get("description").getAsString();
            } else if (json.has("text") && !json.get("text").isJsonNull()) {
                ability.abilityDescription = json.get("text").getAsString();
            } else if (json.has("tooltipDescription") && !json.get("tooltipDescription").isJsonNull()) {
                ability.abilityDescription = json.get("tooltipDescription").getAsString();
            }
            return ability;
        }
    }

    /**
     * Custom tooltip metadata, lore, category titles, and special abilities for item tooltips.
     */
    public static class TooltipData {
        public String tooltipItemCategory = null;
        public String tooltipItemDescription = null;
        public String tooltipItemLore = null;
        public List<TooltipAbility> tooltipItemAbilities = new ArrayList<>();

        /**
         * Deserializes a TooltipData instance from a JsonObject.
         *
         * @param json The JsonObject containing tooltip fields.
         * @return The parsed TooltipData instance.
         */
        public static TooltipData fromJson(JsonObject json) {
            TooltipData data = new TooltipData();
            if (json.has("tooltipItemCategory")) data.tooltipItemCategory = json.get("tooltipItemCategory").getAsString();
            if (json.has("tooltipItemDescription")) data.tooltipItemDescription = json.get("tooltipItemDescription").getAsString();
            if (json.has("tooltipItemLore")) data.tooltipItemLore = json.get("tooltipItemLore").getAsString();
            if (json.has("tooltipItemAbilities")) {
                for (JsonElement elem : json.getAsJsonArray("tooltipItemAbilities")) {
                    if (elem.isJsonObject()) {
                        data.tooltipItemAbilities.add(TooltipAbility.fromJson(elem.getAsJsonObject()));
                    }
                }
            }
            return data;
        }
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
     * Record-style getter for tooltip abilities.
     *
     * @return List of tooltip abilities.
     */
    public List<TooltipAbility> tooltipAbilities() {
        return this.tooltipData != null ? this.tooltipData.tooltipItemAbilities : Collections.emptyList();
    }

    /**
     * Helper method to parse common attributes from a JsonObject.
     *
     * @param json The root JsonObject.
     */
    protected void parseAttributesFromJson(JsonObject json) {
        if (!json.has("attributes")) {
            return;
        }
        JsonElement attrElem = json.get("attributes");
        if (attrElem.isJsonArray()) {
            for (JsonElement elem : attrElem.getAsJsonArray()) {
                if (elem.isJsonObject()) {
                    ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(elem.getAsJsonObject());
                    if (mod != null) {
                        this.attributes.add(mod);
                    }
                }
            }
        } else if (attrElem.isJsonObject()) {
            JsonObject attrObj = attrElem.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : attrObj.entrySet()) {
                ScriptAttributeModifier mod = ScriptAttributeModifier.fromJson(entry.getKey(), entry.getValue());
                if (mod != null) {
                    this.attributes.add(mod);
                }
            }
        }
    }

    /**
     * Helper method to parse tooltip data from a JsonObject.
     *
     * @param json The root JsonObject.
     */
    protected void parseTooltipFromJson(JsonObject json) {
        if (json.has("tooltipData") && json.get("tooltipData").isJsonObject()) {
            this.tooltipData = TooltipData.fromJson(json.getAsJsonObject("tooltipData"));
        } else if (json.has("tooltipItemAbilities") || json.has("tooltipAbilities")) {
            if (this.tooltipData == null) {
                this.tooltipData = new TooltipData();
            }
            JsonArray arr = json.has("tooltipItemAbilities")
                    ? json.getAsJsonArray("tooltipItemAbilities")
                    : json.getAsJsonArray("tooltipAbilities");
            for (JsonElement elem : arr) {
                if (elem.isJsonObject()) {
                    this.tooltipData.tooltipItemAbilities.add(TooltipAbility.fromJson(elem.getAsJsonObject()));
                }
            }
        }
    }
}

