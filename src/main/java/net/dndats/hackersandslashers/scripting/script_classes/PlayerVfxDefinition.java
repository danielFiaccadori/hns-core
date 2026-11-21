package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Definition of a reusable player-attached Blockbench VFX ({@code player_vfx}) loaded from datapacks.
 * Supports single-model setups or multi-layer {@code layers} arrays, bone attachment ({@code rootBone}),
 * animation settings, transforms, render parameters, {@code param var} overrides, and visual-only events.
 */
public class PlayerVfxDefinition extends VisualEffectDefinition {

    private final JsonObject payloadJson;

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

    /**
     * Parses a {@link PlayerVfxDefinition} from an interpreted {@code player_vfx} JSON/AST object.
     * Requires a {@code setup} block defining either a {@code model} path or a {@code layers} array.
     *
     * @param fallbackId Resource identifier assigned by the datapack loader.
     * @param obj        Root JSON object.
     * @return Parsed {@link PlayerVfxDefinition}.
     */
    public static PlayerVfxDefinition fromJson(@Nullable ResourceLocation fallbackId, JsonObject obj) {
        JsonObject setup = SetupValidator.requireSetupBlock(obj, "player_vfx");

        boolean hasLayers = setup.has("layers") && setup.get("layers").isJsonArray();
        String model = readOptionalString(setup, obj, "model");
        if (!hasLayers && model == null) {
            throw new IllegalArgumentException(
                    "Missing required setup field 'model' or 'layers' array in player_vfx."
            );
        }

        String configuredId = readOptionalString(setup, obj, "id");
        ResourceLocation resolvedId = configuredId != null ? ResourceLocation.tryParse(configuredId) : fallbackId;
        if (resolvedId == null) {
            resolvedId = fallbackId;
        }

        JsonObject payload = buildMergedPayload(setup, obj);
        PlayerVfxDefinition def = new PlayerVfxDefinition(resolvedId, payload);
        def.populateLooseComponents(obj);
        def.parseEventsFromJson(obj);
        return def;
    }
}

