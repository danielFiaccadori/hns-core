package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exposes a {@code public static} method inside an {@link HnsLibrary}-annotated class
 * as a callable HnScript library function supporting positional and named block arguments.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface HnsFunction {

    /**
     * Optional exported function name in scripts; defaults to the Java method name.
     */
    String value() default "";

    /**
     * Concise documentation describing what this function does.
     */
    String description() default "";
}
