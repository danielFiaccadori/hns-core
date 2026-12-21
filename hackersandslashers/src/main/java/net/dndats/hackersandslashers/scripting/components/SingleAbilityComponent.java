package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent.AbilityEntry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

@HnsComponent(
        value = "ability",
        targets = {ArtifactDefinition.class},
        scope = PropertyScope.ROOT_ONLY,
        required = true,
        allowDynamicKeys = true
)
public class SingleAbilityComponent implements ScriptComponent {

    @Nullable
    private AbilityEntry entry;

    public SingleAbilityComponent() {
    }

    public SingleAbilityComponent(@Nullable AbilityEntry entry) {
        this.entry = entry;
    }

    @Override
    public String getComponentId() {
        return "ability";
    }

    @Nullable
    public AbilityEntry getEntry() {
        return this.entry;
    }

    @Nullable
    public ResourceLocation getAbilityId() {
        return this.entry != null ? this.entry.abilityId() : null;
    }

    @Nullable
    public Ability resolveAbility() {
        if (this.entry == null) {
            return null;
        }
        return this.entry.resolveActiveAbility();
    }

    public JsonElement toJsonElement() {
        return this.entry != null ? AbilitiesComponent.entryToJsonElement(this.entry) : JsonNull.INSTANCE;
    }

    @HnsPostLoad
    public void parseFromElement(@Nullable JsonElement element) {
        if (element == null || element.isJsonNull()) {
            throw new IllegalArgumentException("Missing required 'ability' property in artifact.");
        }
        if (element.isJsonArray()) {
            throw new IllegalArgumentException("Artifact 'ability' must be a single ability reference, not an array.");
        }
        AbilityEntry parsed = AbilitiesComponent.parseSingleEntry(element);
        if (parsed == null) {
            throw new IllegalArgumentException("Invalid 'ability' entry in artifact; expected ability ID or 'abilityId { ... }'.");
        }
        this.entry = parsed;
    }

    @Override
    public boolean isEmptyComponent() {
        return this.entry == null;
    }
}
