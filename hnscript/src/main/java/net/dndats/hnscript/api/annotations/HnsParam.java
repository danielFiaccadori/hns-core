package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the HnScript parameter name, optional aliases, and default fallback value
 * for a parameter on an {@link HnsFunction} or {@link HnsAction} method.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface HnsParam {

    /**
     * Primary parameter name exposed to positional and named HnScript calls.
     */
    String value();

    /**
     * Alternative parameter keys accepted for backwards compatibility or shorthand usage.
     */
    String[] aliases() default {};

    /**
     * Default numeric value for {@code double}/{@code float}/{@code Double}/{@code Float} parameters.
     * {@link Double#NaN} indicates no explicit default (falls back to {@code 0.0}).
     */
    double defaultDouble() default Double.NaN;

    /**
     * Default integer value for {@code int}/{@code long}/{@code Integer}/{@code Long} parameters.
     * {@link Integer#MIN_VALUE} indicates no explicit default (falls back to {@code 0}).
     */
    int defaultInt() default Integer.MIN_VALUE;

    /**
     * Default boolean value for {@code boolean}/{@code Boolean} parameters.
     */
    boolean defaultBoolean() default false;

    /**
     * Default string/ResourceLocation value. Sentinel {@code "\0"} indicates null/unset.
     */
    String defaultString() default "\0";

    /**
     * Optional context slot fallback ({@code "subject"}, {@code "actor"}, {@code "target"}, {@code "level"})
     * used only when the caller omits this parameter entirely (not when explicit {@code null} is passed).
     */
    String contextFallback() default "";
}
