package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;

import java.util.List;

/**
 * Concrete scriptable weapon trail definition.
 * Subclass and naming alias for {@link TrailDefinition}.
 */
public class WeaponTrail extends TrailDefinition {

    public WeaponTrail(List<TrailLayer> layers, List<TrailLayer> thicknessLayers,
                       List<TrailLayer> impactParticles, List<TrailLayer> terrainSliceParticles,
                       List<TrailLayer> parryParticles, TrailUvMode uvMode, Float referenceLength) {
        super(layers, thicknessLayers, impactParticles, terrainSliceParticles, parryParticles, uvMode, referenceLength);
    }
}

