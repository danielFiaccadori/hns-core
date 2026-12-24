package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface HnsAction {

    String value() default "";

    String namespace() default "";

    boolean supportsAudience() default false;

    boolean visualSafe() default false;

    String requiredMod() default "";
}
