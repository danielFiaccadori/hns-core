package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects an execution context value automatically into an {@link HnsFunction} or {@link HnsAction}
 * parameter without requiring the script caller to pass it as an argument.
 *
 * <p>Supported keys: {@code "actor"} ({@code "player"}), {@code "target"}, {@code "subject"},
 * {@code "level"}, {@code "event"}, {@code "weapon"}, {@code "params"}.</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface HnsContext {

    /**
     * Context key to inject (defaults to {@code "subject"}).
     */
    String value() default "subject";
}
