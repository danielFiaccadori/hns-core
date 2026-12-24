package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface HnsParam {

    String value();

    double defaultDouble() default Double.NaN;

    int defaultInt() default Integer.MIN_VALUE;

    boolean defaultBoolean() default false;

    String defaultString() default "\0";

    String contextFallback() default "";
}
