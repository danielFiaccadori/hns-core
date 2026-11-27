package net.dndats.hnscript.api.annotations;

/**
 * Defines where an {@link HnsProperty} or {@link HnsComponent} key is looked up within a parsed {@code .hns} script.
 */
public enum PropertyScope {
    /**
     * Looks up the key exclusively inside the {@code setup { ... }} constructor block.
     */
    SETUP_ONLY,

    /**
     * Looks up the key exclusively at the root level of the object (outside {@code setup}).
     */
    ROOT_ONLY,

    /**
     * Looks up the key inside {@code setup { ... }} first, falling back to the root object if not found.
     */
    SETUP_THEN_ROOT
}
