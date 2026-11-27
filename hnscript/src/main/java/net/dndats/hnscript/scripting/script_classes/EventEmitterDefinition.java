package net.dndats.hnscript.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Global datapack event listener declared via {@code event_emitter { ... }}.
 * Receives combat, defense, impact, and ability lifecycle events globally without requiring
 * attachment to a specific weapon item, fight style, or socketed rune.
 */
@HnsObject(
        value = "event_emitter",
        aliases = {"event_emitters", "emitter", "emitters", "global_emitter"},
        directory = "scripts/event_emitters",
        capability = ScriptEventCapability.COMBAT_AND_VISUAL,
        syncOrder = 1000
)
public class EventEmitterDefinition extends ScriptableObject {

    @HnsProperty(value = "priority", scope = PropertyScope.SETUP_THEN_ROOT, defaultInt = 0)
    public int priority = 0;

    @HnsProperty(value = "enabled", scope = PropertyScope.SETUP_THEN_ROOT)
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
        return HnsObjectSchema.of(EventEmitterDefinition.class).fromParsedScript(parsedScript, fallbackId);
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
        return HnsObjectSchema.of(EventEmitterDefinition.class).fromJson(rootObj, fallbackId);
    }
}

