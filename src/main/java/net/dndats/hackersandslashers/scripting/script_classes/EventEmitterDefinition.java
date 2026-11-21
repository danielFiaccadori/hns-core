package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.SetupValidator;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Global datapack event listener declared via {@code event_emitter { ... }}.
 * Receives combat, defense, impact, and ability lifecycle events globally without requiring
 * attachment to a specific weapon item, fight style, or socketed rune.
 */
public class EventEmitterDefinition extends ScriptableObject {

    public int priority = 0;
    public boolean enabled = true;

    public EventEmitterDefinition() {
        super();
    }

    public EventEmitterDefinition(ResourceLocation id) {
        super(id);
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.COMBAT_AND_VISUAL;
    }

    /**
     * Constructs and populates an {@link EventEmitterDefinition} from a parsed HnScript AST result.
     *
     * @param parsedScript Parsed AST payload.
     * @param fallbackId   Resource ID derived from file path if needed for namespace resolution.
     * @return Populated {@link EventEmitterDefinition}.
     */
    public static EventEmitterDefinition fromParsedScript(
            ParsedHnsScript parsedScript,
            @Nullable ResourceLocation fallbackId
    ) {
        JsonObject rootObj = parsedScript != null ? parsedScript.rootObject() : new JsonObject();
        EventEmitterDefinition emitter = fromJson(rootObj, fallbackId);
        emitter.populateFromParsedScript(parsedScript);
        return emitter;
    }

    /**
     * Parses an {@link EventEmitterDefinition} header from JSON metadata, enforcing {@code setup { id = "..." }}.
     *
     * @param rootObj    Parsed root JSON object.
     * @param fallbackId Optional resource ID providing default namespace context.
     * @return Populated {@link EventEmitterDefinition}.
     */
    public static EventEmitterDefinition fromJson(
            JsonObject rootObj,
            @Nullable ResourceLocation fallbackId
    ) {
        JsonObject setup = SetupValidator.requireSetupBlock(rootObj, "EventEmitter");
        String rawId = SetupValidator.requireNonBlankString(setup, "id", "EventEmitter");
        String defaultNs = fallbackId != null ? fallbackId.getNamespace() : HackersAndSlashers.MODID;
        ResourceLocation canonicalId = ScriptLibrary.resolveCanonicalResourceId(rawId, defaultNs);

        EventEmitterDefinition emitter = new EventEmitterDefinition(canonicalId);
        if (setup.has("priority") && setup.get("priority").isJsonPrimitive()) {
            emitter.priority = setup.get("priority").getAsInt();
        } else if (rootObj.has("priority") && rootObj.get("priority").isJsonPrimitive()) {
            emitter.priority = rootObj.get("priority").getAsInt();
        }

        if (setup.has("enabled") && setup.get("enabled").isJsonPrimitive()) {
            emitter.enabled = setup.get("enabled").getAsBoolean();
        } else if (rootObj.has("enabled") && rootObj.get("enabled").isJsonPrimitive()) {
            emitter.enabled = rootObj.get("enabled").getAsBoolean();
        }

        emitter.populateLooseComponents(rootObj);
        return emitter;
    }
}

