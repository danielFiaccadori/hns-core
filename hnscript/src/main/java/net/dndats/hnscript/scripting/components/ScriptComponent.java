package net.dndats.hnscript.scripting.components;

import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Common interface for modular, optional components attachable to any {@link ScriptableObject}.
 */
public interface ScriptComponent {

    /**
     * Returns the canonical identifier of this component.
     * Defaults to the {@link HnsComponent#value()} annotation when present, or the simple class name.
     *
     * @return The component identifier.
     */
    default String getComponentId() {
        HnsComponent meta = getClass().getAnnotation(HnsComponent.class);
        if (meta != null && !meta.value().trim().isEmpty()) {
            return meta.value().trim();
        }
        return getClass().getSimpleName();
    }

    /**
     * Synchronizes this component's state back to the owning {@link ScriptableObject} if needed.
     *
     * @param owner The owning scriptable object.
     */
    default void applyTo(ScriptableObject owner) {
    }

    /**
     * Returns {@code true} when a {@code rootLevel} component resolved no applicable properties
     * from the owner script and should not be attached.
     */
    default boolean isEmptyComponent() {
        return false;
    }
}

