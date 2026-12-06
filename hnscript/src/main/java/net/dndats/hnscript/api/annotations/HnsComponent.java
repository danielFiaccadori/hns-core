package net.dndats.hnscript.api.annotations;

import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares or binds an intrinsic HnScript Object Component sub-block (e.g. {@code handling { ... }},
 * {@code hitboxData { ... }}, {@code rewards { ... }}).
 * <ul>
 *     <li>When placed on a {@link ScriptComponent} class, registers the component for automatic extraction
 *     in {@code ScriptComponentRegistry}.</li>
 *     <li>When placed on a field of a {@link ScriptableObject} (or nested component), binds the sub-block
 *     directly to that field and attaches it to {@link ScriptableObject#addComponent(ScriptComponent)}
 *     if it implements {@link ScriptComponent}.</li>
 * </ul>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.FIELD})
public @interface HnsComponent {

    /**
     * Primary sub-block key in {@code .hns} scripts.
     * When placed on a field and left blank, defaults to the Java field's name.
     */
    String value() default "";

    /**
     * Target {@link ScriptableObject} types eligible to receive this component when registered globally
     * in {@code ScriptComponentRegistry}. An empty array allows attachment to any {@link ScriptableObject}.
     */
    Class<? extends ScriptableObject>[] targets() default {};

    /**
     * Scope where the component sub-block is searched within the script JSON.
     */
    PropertyScope scope() default PropertyScope.ROOT_ONLY;

    /**
     * Whether the component sub-block must be explicitly present in the script.
     */
    boolean required() default false;

    /**
     * When {@code true}, reads the component's properties directly from the owning object's root / {@code setup}
     * block when no explicit sub-block matching {@link #value()} is present.
     * The component is only instantiated if at least one of its properties or {@link #presenceKeys()} is present.
     */
    boolean rootLevel() default false;

    /**
     * Additional root/setup JSON keys that trigger instantiation of a {@link #rootLevel()} component even when
     * parsed inside a {@code @HnsPostLoad} hook instead of direct {@link HnsProperty} fields.
     */
    String[] presenceKeys() default {};

    /**
     * When {@code true}, permits arbitrary map-style keys inside this component's sub-block
     * (e.g., attribute IDs, resource IDs, layer overrides, or abilities).
     * When {@code false} (default), any unrecognized key inside the component sub-block is rejected.
     */
    boolean allowDynamicKeys() default false;
}
