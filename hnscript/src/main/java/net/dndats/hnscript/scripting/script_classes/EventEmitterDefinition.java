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

@HnsObject(value = "event_emitter", syncOrder = 1000)
public class EventEmitterDefinition extends ScriptableObject {

    @HnsProperty(value = "priority", scope = PropertyScope.SETUP_ONLY)
    public int priority = 0;

    @HnsProperty(value = "enabled", scope = PropertyScope.SETUP_ONLY)
    public boolean enabled = true;

    public EventEmitterDefinition() {
        super();
    }

    public EventEmitterDefinition(ResourceLocation id) {
        super(id);
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.BIDIRECTIONAL;
    }

    public static EventEmitterDefinition fromParsedScript(
            ParsedHnsScript parsedScript,
            @Nullable ResourceLocation fallbackId
    ) {
        return HnsObjectSchema.of(EventEmitterDefinition.class).fromParsedScript(parsedScript, fallbackId);
    }

    public static EventEmitterDefinition fromJson(
            JsonObject rootObj,
            @Nullable ResourceLocation fallbackId
    ) {
        return HnsObjectSchema.of(EventEmitterDefinition.class).fromJson(rootObj, fallbackId);
    }
}

