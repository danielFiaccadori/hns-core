package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exposes a {@code public static} method as a procedural HnScript action
 * callable via {@code actionName { param = value }} or {@code "ns:actionName" { ... }}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface HnsAction {

    /**
     * Optional action identifier (e.g. {@code "my_mod:spark_pulse"}); defaults to the Java method name.
     */
    String value() default "";

    /**
     * Alternative action identifiers registered alongside the primary name.
     */
    String[] aliases() default {};

    /**
     * Optional namespace prefix prepended when {@link #value()} contains no {@code ':'}.
     */
    String namespace() default "";

    /**
     * Whether {@code for self} / {@code for all} audience modifiers are allowed on this action.
     */
    boolean supportsAudience() default false;

    /**
     * Whether this action is strictly audiovisual and permitted inside {@code VISUAL_ONLY} VFX scripts.
     */
    boolean visualSafe() default false;

    /**
     * Optional mod ID that must be loaded for this action to register.
     */
    String requiredMod() default "";
}
