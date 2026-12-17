package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ExecutionSide;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsEvent {
    String value() default "";
    String domain() default "";
    EventPhase phase() default EventPhase.INSTANT;
    String[] aliases() default {};
    ExecutionSide side() default ExecutionSide.SERVER;
    boolean visual() default false;
    String defaultSubject() default "player";
    String[] params() default {};
    String requiredMod() default "";
}
