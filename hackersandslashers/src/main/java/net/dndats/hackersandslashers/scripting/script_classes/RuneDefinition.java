package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.SetupValidator;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@HnsObject(value = "augment", syncOrder = 100)
public class RuneDefinition extends ItemScriptableObject {

    public static class ItemTextureAnimationConfig extends TrailLayer.TrailAnimationConfig {
        @HnsProperty("fps")
        public float fps = 10.0f;

        public ItemTextureAnimationConfig() {
        }

        public ItemTextureAnimationConfig(int columns, int rows, int totalFrames, boolean interpolate, float fps) {
            super(columns, rows, totalFrames, interpolate);
            this.fps = fps > 0.0f ? fps : 10.0f;
        }

        @HnsPostLoad
        private void normalizeAnimation() {
            normalizeFrames();
            if (this.fps <= 0.0f) {
                this.fps = 10.0f;
            }
        }

        @Override
        public JsonObject toJson() {
            JsonObject obj = super.toJson();
            obj.addProperty("fps", this.fps);
            return obj;
        }
    }

    @HnsProperty(value = "type", scope = PropertyScope.SETUP_ONLY, required = true)
    private AugmentType augmentType = AugmentType.RUNE;

    @HnsProperty(value = "name", scope = PropertyScope.SETUP_ONLY, required = true)
    private String name;

    @HnsProperty(value = "colorModifier", scope = PropertyScope.SETUP_ONLY, required = true)
    private int colorModifier = 0xFFFFFFFF;

    private String itemTexture;
    private ItemTextureAnimationConfig itemTextureAnimation;
    private String runeTooltipNameDecorator;

    public RuneDefinition() {
        super();
        this.itemCategory = ItemCategory.TOOL;
    }

    public RuneDefinition(
            ResourceLocation id,
            AugmentType augmentType,
            String name,
            int colorModifier,
            String itemTexture,
            String runeTooltipNameDecorator,
            List<? extends TooltipEntry> tooltipAbilities,
            List<ScriptAttributeModifier> attributes,
            Map<String, Map<String, JsonObject>> events
    ) {
        super(id);
        this.itemCategory = ItemCategory.TOOL;
        this.augmentType = augmentType != null ? augmentType : AugmentType.RUNE;
        this.name = name;
        this.colorModifier = colorModifier;
        this.itemTexture = itemTexture;
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;

        if (tooltipAbilities != null && !tooltipAbilities.isEmpty()) {
            this.tooltipData = new TooltipData();
            this.tooltipData.tooltipItemAbilities.addAll(tooltipAbilities);
        }

        if (attributes != null) {
            this.attributes.addAll(attributes);
        }

        if (events != null) {
            this.events.putAll(events);
        }
    }

    public RuneDefinition(
            ResourceLocation id,
            String name,
            int colorModifier,
            String itemTexture,
            String runeTooltipNameDecorator,
            List<? extends TooltipEntry> tooltipAbilities,
            Map<String, Map<String, JsonObject>> events
    ) {
        this(id, AugmentType.RUNE, name, colorModifier, itemTexture, runeTooltipNameDecorator, tooltipAbilities, new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, String itemTexture, Map<String, Map<String, JsonObject>> events) {
        this(id, AugmentType.RUNE, name, colorModifier, itemTexture, null, new ArrayList<>(), new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier, Map<String, Map<String, JsonObject>> events) {
        this(id, AugmentType.RUNE, name, colorModifier, null, null, new ArrayList<>(), new ArrayList<>(), events);
    }

    public RuneDefinition(ResourceLocation id, String name, int colorModifier) {
        this(id, AugmentType.RUNE, name, colorModifier, null, null, new ArrayList<>(), new ArrayList<>(), new HashMap<>());
    }

    public AugmentType getAugmentType() {
        return this.augmentType;
    }

    public AugmentType augmentType() {
        return this.augmentType;
    }

    public void setAugmentType(AugmentType augmentType) {
        this.augmentType = augmentType;
    }

    public String getName() {
        return this.name;
    }

    public String name() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getColorModifier() {
        return this.colorModifier;
    }

    public int colorModifier() {
        return this.colorModifier;
    }

    public void setColorModifier(int colorModifier) {
        this.colorModifier = colorModifier;
    }

    public String getItemTexture() {
        return this.itemTexture;
    }

    public String itemTexture() {
        return this.itemTexture;
    }

    public void setItemTexture(String itemTexture) {
        this.itemTexture = itemTexture;
    }

    public ItemTextureAnimationConfig getItemTextureAnimation() {
        return this.itemTextureAnimation;
    }

    public ItemTextureAnimationConfig itemTextureAnimation() {
        return this.itemTextureAnimation;
    }

    public void setItemTextureAnimation(ItemTextureAnimationConfig itemTextureAnimation) {
        this.itemTextureAnimation = itemTextureAnimation;
    }

    public String getRuneTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    public String runeTooltipNameDecorator() {
        return this.runeTooltipNameDecorator;
    }

    public void setRuneTooltipNameDecorator(String runeTooltipNameDecorator) {
        this.runeTooltipNameDecorator = runeTooltipNameDecorator;
    }

    public static int parseColor(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0xFFFFFFFF;
        }
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        try {
            long val = Long.parseLong(hex, 16);
            if (hex.length() <= 6) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (NumberFormatException e) {
            return 0xFFFFFFFF;
        }
    }

    @HnsPostLoad
    private void validateAndResolveAugment(JsonObject json) {
        if (this.augmentType == null) {
            throw new IllegalArgumentException("Missing required property 'type' inside 'setup' of augment.");
        }
        if (this.name == null || this.name.isBlank()) {
            throw new IllegalArgumentException("Missing required non-blank property 'name' in augment.");
        }
        if (!this.augmentType.allowsAttributes()
                && ((this.attributes != null && !this.attributes.isEmpty()) || json.has("attributes"))) {
            throw new IllegalArgumentException(
                    "Augment of type '" + this.augmentType + "' cannot declare 'attributes'; use a FRAGMENT/SHARD augment instead."
            );
        }
        if (!this.augmentType.allowsAbilities()
                && (json.has("abilities") || !AbilitiesComponent.getAttachedEntries(this).isEmpty())) {
            throw new IllegalArgumentException(
                    "Augment of type '" + this.augmentType + "' cannot declare 'abilities'; only RUNE augments hold passive abilities."
            );
        }
        if (!this.augmentType.allowsEvents()
                && (json.has("events") || !this.events.isEmpty() || !getEventBlocks().isEmpty())) {
            throw new IllegalArgumentException(
                    "Augment of type '" + this.augmentType + "' cannot declare combat 'events'; SHARD/FRAGMENT augments only hold attribute modifiers."
            );
        }
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        JsonObject setup = new JsonObject();
        setup.addProperty("type", this.augmentType != null ? this.augmentType.name() : AugmentType.RUNE.name());
        setup.addProperty("name", this.name);
        setup.addProperty("colorModifier", String.format("#%06X", (0xFFFFFF & this.colorModifier)));
        json.add("setup", setup);

        if (this.itemTexture != null) {
            json.addProperty("itemTexture", this.itemTexture);
        }

        if (this.itemTextureAnimation != null) {
            json.add("itemTextureAnimation", this.itemTextureAnimation.toJson());
        }

        if (this.runeTooltipNameDecorator != null) {
            json.addProperty("runeTooltipNameDecorator", this.runeTooltipNameDecorator);
        }

        List<TooltipEntry> abilities = tooltipAbilities();
        if (!abilities.isEmpty()) {
            JsonObject tooltipObj = new JsonObject();
            JsonArray abilitiesArr = new JsonArray();
            for (TooltipEntry entry : abilities) {
                abilitiesArr.add(entry.toJson());
            }
            tooltipObj.add("abilities", abilitiesArr);
            json.add("tooltip", tooltipObj);
        }

        if (!this.attributes.isEmpty()) {
            JsonArray attrArr = new JsonArray();
            for (ScriptAttributeModifier mod : this.attributes) {
                if (mod.attribute != null) {
                    JsonObject modObj = new JsonObject();
                    modObj.addProperty("attribute", mod.attribute.toString());
                    modObj.addProperty("amount", mod.amount);
                    modObj.addProperty("operation", mod.operation.getSerializedName());
                    if (mod.slot != null) {
                        modObj.addProperty("slot", mod.slot.getSerializedName());
                    }
                    attrArr.add(modObj);
                }
            }
            json.add("attributes", attrArr);
        }

        AbilitiesComponent abilitiesComponent = getComponent(AbilitiesComponent.class);
        if (abilitiesComponent != null && !abilitiesComponent.getAbilityIds().isEmpty()) {
            json.add("abilities", abilitiesComponent.toJsonArray());
        }

        if (!this.events.isEmpty()) {
            JsonObject eventsObj = new JsonObject();
            for (Map.Entry<String, Map<String, JsonObject>> eventEntry : this.events.entrySet()) {
                JsonObject actionsObj = new JsonObject();
                for (Map.Entry<String, JsonObject> actionEntry : eventEntry.getValue().entrySet()) {
                    actionsObj.add(actionEntry.getKey(), actionEntry.getValue());
                }
                eventsObj.add(eventEntry.getKey(), actionsObj);
            }
            json.add("events", eventsObj);
        }

        return json;
    }
}
