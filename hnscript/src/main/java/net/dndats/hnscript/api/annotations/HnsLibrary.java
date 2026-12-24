package net.dndats.hnscript.api.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsLibrary {

    String value();

    String namespace() default "";

    boolean core() default false;

    String requiredMod() default "";
}
