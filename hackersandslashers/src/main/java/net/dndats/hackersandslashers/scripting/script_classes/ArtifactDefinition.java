package net.dndats.hackersandslashers.scripting.script_classes;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent.AbilityEntry;
import net.dndats.hackersandslashers.scripting.components.ApplyToConfig;
import net.dndats.hackersandslashers.scripting.components.SingleAbilityComponent;
import net.dndats.hackersandslashers.scripting.components.TooltipComponent;
import net.dndats.hackersandslashers.utils.helper.ItemTargetHelper;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

@HnsObject(
        value = "artifact",
        directory = "scripts/artifacts",
        capability = ScriptEventCapability.NONE,
        syncOrder = 105
)
public class ArtifactDefinition extends ScriptableObject
        implements ItemTargetHelper.TargetOwner, TooltipComponent.TooltipTarget {

    @HnsComponent(value = "applyTo", scope = PropertyScope.SETUP_ONLY)
    public ApplyToConfig applyTo = null;

    @HnsComponent(value = "ability", scope = PropertyScope.ROOT_ONLY, required = true, allowDynamicKeys = true)
    public SingleAbilityComponent abilityComponent = null;

    public List<String> byIdentifier = null;
    public List<String> byKeywords = null;
    public ItemScriptableObject.TooltipData tooltipData = null;

    public ArtifactDefinition() {
        super();
    }

    public ArtifactDefinition(ResourceLocation id) {
        super(id);
    }

    @Override
    @Nullable
    public ResourceLocation targetId() {
        return getId();
    }

    @Override
    @Nullable
    public List<String> byIdentifier() {
        return this.byIdentifier;
    }

    @Override
    @Nullable
    public List<String> byKeywords() {
        return this.byKeywords;
    }

    @Override
    public void setTooltipData(ItemScriptableObject.TooltipData tooltipData) {
        this.tooltipData = tooltipData;
    }

    @Nullable
    public AbilityEntry getAbilityEntry() {
        SingleAbilityComponent comp = getComponent(SingleAbilityComponent.class);
        if (comp == null) {
            comp = this.abilityComponent;
        }
        return comp != null ? comp.getEntry() : null;
    }

    @Nullable
    public Ability resolveAbility() {
        AbilityEntry entry = getAbilityEntry();
        return entry != null ? entry.resolveActiveAbility() : null;
    }

    public List<TooltipEntry> tooltipAbilities() {
        return this.tooltipData != null && this.tooltipData.tooltipItemAbilities != null
                ? this.tooltipData.tooltipItemAbilities
                : Collections.emptyList();
    }

    @HnsPostLoad
    private void finalizeArtifact(JsonObject rootJson) {
        if (rootJson.has("attributes")) {
            throw new IllegalArgumentException("Artifacts cannot declare 'attributes'; use a SHARD/FRAGMENT augment instead.");
        }
        if (rootJson.has("abilities")) {
            throw new IllegalArgumentException("Artifacts must declare a single 'ability = ...' entry instead of 'abilities = [...]'.");
        }
        JsonObject setup = rootJson.has("setup") && rootJson.get("setup").isJsonObject()
                ? rootJson.getAsJsonObject("setup")
                : null;
        if (rootJson.has("fightstyle") || (setup != null && setup.has("fightstyle"))) {
            throw new IllegalArgumentException("Artifacts cannot declare 'fightstyle'; only main-hand combat_item objects control fightstyle.");
        }
        if (rootJson.has("weaponCategory") || (setup != null && setup.has("weaponCategory"))) {
            throw new IllegalArgumentException("Artifacts cannot declare 'weaponCategory'.");
        }

        ItemTargetHelper.NormalizedTargets targets = ItemTargetHelper.normalizeTargets(
                this.applyTo, this.byIdentifier, this.byKeywords
        );
        this.byIdentifier = targets.byIdentifier();
        this.byKeywords = targets.byKeywords();
        if (targets.isEmpty()) {
            throw new IllegalArgumentException("Missing required non-empty 'applyTo' inside 'setup' of artifact.");
        }

        if (getAbilityEntry() == null) {
            throw new IllegalArgumentException("Missing required singular 'ability' property in artifact.");
        }
    }
}
