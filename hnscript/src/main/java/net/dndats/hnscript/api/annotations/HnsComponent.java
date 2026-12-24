package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface HnsComponent {

    String value() default "";

    Class<? extends ScriptableObject>[] targets() default {};

    PropertyScope scope() default PropertyScope.ROOT_ONLY;

    boolean required() default false;

    boolean rootLevel() default false;

    String[] presenceKeys() default {};

    boolean allowDynamicKeys() default false;
}
