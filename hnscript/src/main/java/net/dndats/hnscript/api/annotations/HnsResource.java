package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a resource provider class for automatic discovery and registration into the HnScript
 * resource registry. The annotated class must provide either a public static {@code INSTANCE}
 * field or a public no-arg constructor.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsResource {

    /**
     * Optional mod ID that must be loaded for this resource provider to register.
     */
    String requiredMod() default "";
}
