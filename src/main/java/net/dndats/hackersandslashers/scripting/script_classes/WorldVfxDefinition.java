package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Definition of a reusable world-spawned Blockbench VFX ({@code world_vfx}) loaded from datapacks.
 * Encapsulates model, texture, animation, duration, world orientation, offsets, render parameters,
 * {@code param var} overrides, and visual-only lifecycle events.
 */
public class WorldVfxDefinition extends VisualEffectDefinition {

    private final JsonObject payloadJson;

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

    /**
     * Parses a {@link WorldVfxDefinition} from an interpreted {@code world_vfx} JSON/AST object.
     * Requires a {@code setup} block defining at least a non-blank {@code model}.
     *
     * @param fallbackId Resource identifier assigned by the datapack loader.
     * @param obj        Root JSON object.
     * @return Parsed {@link WorldVfxDefinition}.
     */
    public static WorldVfxDefinition fromJson(@Nullable ResourceLocation fallbackId, JsonObject obj) {
        JsonObject setup = SetupValidator.requireSetupBlock(obj, "world_vfx");

        String model = readOptionalString(setup, obj, "model");
        if (model == null) {
            throw new IllegalArgumentException(
                    "Missing required setup field 'model' in world_vfx."
            );
        }

        String configuredId = readOptionalString(setup, obj, "id");
        ResourceLocation resolvedId = configuredId != null ? ResourceLocation.tryParse(configuredId) : fallbackId;
        if (resolvedId == null) {
            resolvedId = fallbackId;
        }

        JsonObject payload = buildMergedPayload(setup, obj);
        WorldVfxDefinition def = new WorldVfxDefinition(resolvedId, payload);
        def.populateLooseComponents(obj);
        def.parseEventsFromJson(obj);
        return def;
    }
}

