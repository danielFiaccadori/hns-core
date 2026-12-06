package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.minecraft.resources.ResourceLocation;

/**
 * Definition of a reusable world-spawned Blockbench VFX ({@code world_vfx}) loaded from datapacks.
 * Encapsulates model, texture, animation, duration, world orientation, offsets, render parameters,
 * {@code param var} overrides, and visual-only lifecycle events.
 */
@HnsObject(
        value = "world_vfx",
        directory = "scripts/world_vfx",
        capability = ScriptEventCapability.CLIENT_SIDE,
        syncOrder = 90,
        requireSetupBlock = true,
        requireSetupId = false,
        allowDynamicKeys = true
)
public class WorldVfxDefinition extends VisualEffectDefinition {

    private JsonObject payloadJson;

    public WorldVfxDefinition() {
        super();
        this.payloadJson = new JsonObject();
    }

    public WorldVfxDefinition(ResourceLocation id, JsonObject payloadJson) {
        super(id);
        this.payloadJson = payloadJson != null ? payloadJson.deepCopy() : new JsonObject();
    }

    @Override
    public JsonObject toPayloadJson() {
        return this.payloadJson.deepCopy();
    }

    @HnsPostLoad
    private void buildAndValidatePayload(JsonObject obj) {
        if (obj == null) {
            return;
        }
        JsonObject setup = obj.has("setup") && obj.get("setup").isJsonObject()
                ? obj.getAsJsonObject("setup")
                : new JsonObject();

        String model = readOptionalString(setup, obj, "model");
        if (model == null) {
            throw new IllegalArgumentException(
                    "Missing required setup field 'model' in world_vfx."
            );
        }
        this.payloadJson = buildMergedPayload(setup, obj);
    }
}
