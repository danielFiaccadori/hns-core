package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public abstract class CombatScriptableObject extends ScriptableObject {

    protected CombatScriptableObject() {
        super();
    }

    protected CombatScriptableObject(ResourceLocation id) {
        super(id);
    }

    public Collection<ResourceLocation> getAttachedAbilityIds() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getAbilityIds() : Collections.emptyList();
    }

    public List<AbilitiesComponent.AbilityEntry> getAttachedAbilityEntries() {
        AbilitiesComponent comp = getComponent(AbilitiesComponent.class);
        return comp != null ? comp.getEntries() : Collections.emptyList();
    }
}
