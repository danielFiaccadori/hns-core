package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;

/**
 * Common interface for modular, optional components attachable to any {@link ScriptableObject}.
 */
public interface ScriptComponent {

    /**
     * Returns the canonical identifier of this component.
     *
     * @return The component identifier.
     */
    String getComponentId();

    /**
     * Synchronizes this component's state back to the owning {@link ScriptableObject} if needed.
     *
     * @param owner The owning scriptable object.
     */
    default void applyTo(ScriptableObject owner) {
    }
}

