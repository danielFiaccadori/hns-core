package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Generic attachable tooltip description entry supporting an optional {@code icon}, {@code title},
 * and {@code description}, shared by abilities, ultimates, augments, and combat items.
 */
public class TooltipEntry {

    @Nullable
    @HnsProperty(value = "icon", assetRef = true)
    public String icon;
    @Nullable
    @HnsProperty("title")
    public String title;
    @Nullable
    @HnsProperty("description")
    public String description;
    @Nullable
    @HnsProperty("showInTooltip")
    public Boolean showInTooltip;

    public TooltipEntry() {
    }

    public TooltipEntry(@Nullable String title, @Nullable String description) {
        this(null, title, description);
    }

    public TooltipEntry(@Nullable String icon, @Nullable String title, @Nullable String description) {
        this.icon = icon;
        this.title = title;
        this.description = description;
    }

    @HnsPostLoad
    private void bindPrimitiveDescription(@Nullable JsonElement raw) {
        if (raw != null && raw.isJsonPrimitive() && raw.getAsJsonPrimitive().isString()) {
            this.description = raw.getAsString();
        }
    }

    /**
     * Serializes non-null fields of this tooltip entry to JSON using canonical generic keys.
     *
     * @return JSON representation of this tooltip entry.
     */
    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (this.icon != null && !this.icon.isBlank()) {
            obj.addProperty("icon", this.icon);
        }
        if (this.title != null) {
            obj.addProperty("title", this.title);
        }
        if (this.description != null) {
            obj.addProperty("description", this.description);
        }
        return obj;
    }
}
