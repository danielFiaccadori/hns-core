package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.utils.helper.HnsTypeCoercionHelper;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface HnsProperty {

    String value() default "";

    PropertyScope scope() default PropertyScope.ROOT_ONLY;

    boolean required() default false;

    boolean scriptRef() default false;

    boolean assetRef() default false;

    String[] allowedValues() default {};

    double defaultDouble() default Double.NaN;

    int defaultInt() default Integer.MIN_VALUE;

    String defaultString() default HnsTypeCoercionHelper.UNSET_STRING_SENTINEL;
}
