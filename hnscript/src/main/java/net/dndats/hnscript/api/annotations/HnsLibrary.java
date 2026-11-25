package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class as an HnScript {@code library} provider whose {@link HnsFunction}-annotated
 * static methods are automatically exposed to {@code .hns} scripts as {@code <alias>.<method>(...)}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsLibrary {

    /**
     * Library call alias used in scripts (e.g. {@code "entity"}, {@code "time"}, {@code "tools"}).
     */
    String value();

    /**
     * Optional resource namespace for canonical library ID resolution.
     */
    String namespace() default "";

    /**
     * Marks this library as an immutable core engine library protected against datapack/external overrides.
     */
    boolean core() default false;

    /**
     * Optional mod ID that must be loaded for this library to register.
     */
    String requiredMod() default "";
}
