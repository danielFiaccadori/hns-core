package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.registry.ScriptDomainDescriptor;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a {@link ScriptableObject} subclass as a first-class HnScript root domain object,
 * enabling automatic datapack loader generation, {@code setup} validation, component extraction,
 * and server-to-client multiplayer synchronization.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HnsObject {

    /**
     * Canonical root block keyword in {@code .hns} scripts (e.g. {@code "bounty"}, {@code "quest"}, {@code "spell"}).
     */
    String value();

    /**
     * Optional root keyword aliases accepted by the parser (e.g. {@code {"bounties"}}).
     */
    String[] aliases() default {};

    /**
     * Primary datapack folder scanned under {@code data/<namespace>/<directory>/}.
     * Defaults to {@code "scripts/" + plural(value())} when left blank.
     */
    String directory() default "";

    /**
     * Optional alternate or legacy directories scanned for fallback definitions.
     */
    String[] alternateDirectories() default {};

    /**
     * Event and action security capability enforced when compiling {@code events { ... }} inside this object.
     */
    ScriptEventCapability capability() default ScriptEventCapability.COMBAT_AND_VISUAL;

    /**
     * Deterministic ascending sort weight for datapack reload and multiplayer sync ordering.
     */
    int syncOrder() default ScriptDomainDescriptor.DEFAULT_SYNC_ORDER;

    /**
     * Optional mod ID that must be loaded for this object domain to register.
     */
    String requiredMod() default "";

    /**
     * Whether a {@code setup { ... }} constructor block is mandatory in script files for this object.
     */
    boolean requireSetupBlock() default true;

    /**
     * Whether an explicit non-blank {@code id} property inside {@code setup { ... }} is mandatory.
     * When {@code false}, falls back to the script file's datapack {@code ResourceLocation} when omitted.
     */
    boolean requireSetupId() default false;
}
