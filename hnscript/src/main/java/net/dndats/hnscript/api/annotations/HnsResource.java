package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.api.resources.ResourceHudStyle;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsResource {

    String id() default "";

    String[] aliases() default {};

    double maxValue() default 10.0;

    String color() default "#B21AFF";

    ResourceHudStyle hud() default ResourceHudStyle.BAR;

    String requiredMod() default "";
}
