package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsObject {
    String value();
    String directory() default "";
    ScriptEventCapability capability() default ScriptEventCapability.BIDIRECTIONAL;
    int syncOrder() default ScriptDomainDescriptor.DEFAULT_SYNC_ORDER;
    String requiredMod() default "";
    boolean requireSetupBlock() default true;
    boolean requireSetupId() default false;
    boolean allowDynamicKeys() default false;
    String[] events() default {};
}
