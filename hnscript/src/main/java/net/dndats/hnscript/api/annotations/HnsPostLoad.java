package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a lifecycle callback method on a {@code ScriptableObject} or {@code ScriptComponent}
 * to be invoked automatically on the Cold Path immediately after all {@link HnsProperty},
 * {@link HnsComponent}, and event blocks have been populated.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface HnsPostLoad {
}
