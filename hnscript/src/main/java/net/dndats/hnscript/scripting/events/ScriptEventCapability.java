package net.dndats.hnscript.scripting.events;

import net.dndats.hnscript.scripting.registry.ScriptDomainRegistry;
import org.jetbrains.annotations.Nullable;

public enum ScriptEventCapability {

    NONE,
    CLIENT_SIDE,
    BIDIRECTIONAL;

    public static ScriptEventCapability forRootType(@Nullable String canonicalRootType) {
        return ScriptDomainRegistry.getCapability(canonicalRootType);
    }

    public boolean supportsEvents() {
        return this != NONE;
    }

    public boolean allowsDomain(@Nullable EventDomain domain) {
        return switch (this) {
            case NONE -> false;
            case CLIENT_SIDE -> domain != null && domain.isVisualEvent();
            case BIDIRECTIONAL -> true;
        };
    }
}
