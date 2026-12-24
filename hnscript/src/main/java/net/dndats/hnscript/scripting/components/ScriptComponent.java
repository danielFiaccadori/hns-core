package net.dndats.hnscript.scripting.components;

import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

public interface ScriptComponent {

    default String getComponentId() {
        HnsComponent meta = getClass().getAnnotation(HnsComponent.class);
        if (meta != null && !meta.value().trim().isEmpty()) {
            return meta.value().trim();
        }
        return getClass().getSimpleName();
    }

    default void applyTo(ScriptableObject owner) {
    }

    default boolean isEmptyComponent() {
        return false;
    }
}

