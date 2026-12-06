package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.minecraft.resources.ResourceLocation;

/**
 * Definition of a reusable player-attached Blockbench VFX ({@code player_vfx}) loaded from datapacks.
 * Supports single-model setups or multi-layer {@code layers} arrays, bone attachment ({@code rootBone}),
 * animation settings, transforms, render parameters, {@code param var} overrides, and visual-only events.
 */
@HnsObject(
        value = "player_vfx",
        directory = "scripts/player_vfx",
        capability = ScriptEventCapability.CLIENT_SIDE,
        syncOrder = 80,
        requireSetupBlock = true,
        requireSetupId = false,
        allowDynamicKeys = true
)
public class PlayerVfxDefinition extends VisualEffectDefinition {

    private JsonObject payloadJson;

    public PlayerVfxDefinition() {
        super();
        this.payloadJson = new JsonObject();
    }

    public PlayerVfxDefinition(ResourceLocation id, JsonObject payloadJson) {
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

        boolean hasLayers = setup.has("layers") && setup.get("layers").isJsonArray();
        String model = readOptionalString(setup, obj, "model");
        if (!hasLayers && model == null) {
            throw new IllegalArgumentException(
                    "Missing required setup field 'model' or 'layers' array in player_vfx."
            );
        }
        this.payloadJson = buildMergedPayload(setup, obj);
    }
}
