package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds a field on a {@code ScriptableObject} or {@code ScriptComponent} to a property key
 * inside the script's {@code setup { ... }} block or root object.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface HnsProperty {

    /**
     * Primary property key in {@code .hns} scripts.
     * Defaults to the Java field name when left blank.
     */
    String value() default "";

    /**
     * Scope where this property is searched ({@link PropertyScope#ROOT_ONLY} by default).
     */
    PropertyScope scope() default PropertyScope.ROOT_ONLY;

    /**
     * When {@code true}, parsing fails with a descriptive error if the property is missing or null.
     */
    boolean required() default false;

    /**
     * When {@code true}, normalizes short script names or datapack file paths into canonical
     * {@code ResourceLocation}s via {@code ScriptIdHelper.resolveScriptId}.
     */
    boolean scriptRef() default false;

    /**
     * When {@code true}, parses file/asset paths (relative, {@code data/}, {@code assets/},
     * or {@code modid:path}) via {@code FancyPathParser.parse} using the current script source context.
     */
    boolean assetRef() default false;

    /**
     * Optional suggested literal values exposed to IDE autocompletion when the Java field is non-enum.
     */
    String[] allowedValues() default {};

    /**
     * Optional explicit default for floating-point fields ({@link Double#NaN} preserves the field initializer).
     */
    double defaultDouble() default Double.NaN;

    /**
     * Optional explicit default for integer fields ({@link Integer#MIN_VALUE} preserves the field initializer).
     */
    int defaultInt() default Integer.MIN_VALUE;

    /**
     * Optional explicit default for string or {@code ResourceLocation} fields
     * ({@link HnsTypeCoercionHelper#UNSET_STRING_SENTINEL} preserves the field initializer).
     */
    String defaultString() default HnsTypeCoercionHelper.UNSET_STRING_SENTINEL;
}
