package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hackersandslashers.scripting.events.ScriptEventCapability;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base abstract class for weapon-attached visual effects (trails, envelopments, blade coatings).
 * Extends {@link ScriptableObject} to support identifier resolution, variables, and procedural events.
 */
public abstract class WeaponVisualEffect extends ScriptableObject {

    protected List<TrailLayer> layers = new ArrayList<>();
    protected TrailUvMode uvMode = TrailUvMode.ARC_PROGRESS;
    protected Float referenceLength = null;

    public WeaponVisualEffect() {
        super();
    }

    public WeaponVisualEffect(ResourceLocation id) {
        super(id);
    }

    public WeaponVisualEffect(ResourceLocation id, List<TrailLayer> layers) {
        super(id);
        this.layers = layers != null ? layers : new ArrayList<>();
    }

    public WeaponVisualEffect(List<TrailLayer> layers, TrailUvMode uvMode, Float referenceLength) {
        this.layers = layers != null ? layers : new ArrayList<>();
        this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
        this.referenceLength = referenceLength;
    }

    public List<TrailLayer> getLayers() {
        return Collections.unmodifiableList(layers);
    }

    public TrailUvMode getUvMode() {
        return uvMode;
    }

    public Float getReferenceLength() {
        return referenceLength;
    }

    @Override
    public ScriptEventCapability getEventCapability() {
        return ScriptEventCapability.NONE;
    }
}

