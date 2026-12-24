package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;

import java.util.List;

public class WeaponTrail extends TrailDefinition {

    public WeaponTrail(List<TrailLayer> layers, List<TrailLayer> thicknessLayers,
                       List<TrailLayer> impactParticles, List<TrailLayer> terrainSliceParticles,
                       TrailUvMode uvMode, Float referenceLength) {
        super(layers, thicknessLayers, impactParticles, terrainSliceParticles, uvMode, referenceLength);
    }
}

