package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Combat-capable extension of {@link ScriptableObject} adding Hackers 'n Slashers
 * {@link AbilitiesComponent} attachment accessors.
 */
public abstract class CombatScriptableObject extends ScriptableObject {

    protected CombatScriptableObject() {
        super();
    }

    protected CombatScriptableObject(ResourceLocation id) {
        super(id);
    }

    /**
     * Returns the immutable collection of ability IDs attached to this object via {@link AbilitiesComponent}.
     */
    public Collection<ResourceLocation> getAttachedAbilityIds() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getAbilityIds() : Collections.emptyList();
    }

    /**
     * Returns the immutable ordered list of attached {@link AbilitiesComponent.AbilityEntry} items
     * including per-instance parameter overrides.
     */
    public List<AbilitiesComponent.AbilityEntry> getAttachedAbilityEntries() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getEntries() : Collections.emptyList();
    }
}
