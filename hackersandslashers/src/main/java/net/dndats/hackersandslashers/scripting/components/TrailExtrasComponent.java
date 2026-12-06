package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hackersandslashers.scripting.enums.TrailUvMode;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Component holding optional visual extensions for a {@link TrailDefinition}
 * (thickness layers, impact/terrain particles, UV mapping mode, and reference arc length).
 */
@HnsComponent(
        value = "trailExtras",
        targets = {TrailDefinition.class},
        rootLevel = true,
        scope = PropertyScope.ROOT_ONLY
)
public class TrailExtrasComponent implements ScriptComponent {

    @HnsProperty("thicknessLayers")
    private List<TrailLayer> thicknessLayers = new ArrayList<>();

    @HnsProperty("impactParticles")
    private List<TrailLayer> impactParticles = new ArrayList<>();

    @HnsProperty("terrainSliceParticles")
    private List<TrailLayer> terrainSliceParticles = new ArrayList<>();

    @HnsProperty("uvMode")
    private TrailUvMode uvMode = TrailUvMode.ARC_PROGRESS;

    @HnsProperty("referenceLength")
    private Float referenceLength;

    public TrailExtrasComponent() {
    }

    public TrailExtrasComponent(
            List<TrailLayer> thicknessLayers,
            List<TrailLayer> impactParticles,
            List<TrailLayer> terrainSliceParticles,
            TrailUvMode uvMode,
            Float referenceLength
    ) {
        this.thicknessLayers = thicknessLayers != null ? new ArrayList<>(thicknessLayers) : new ArrayList<>();
        this.impactParticles = impactParticles != null ? new ArrayList<>(impactParticles) : new ArrayList<>();
        this.terrainSliceParticles = terrainSliceParticles != null ? new ArrayList<>(terrainSliceParticles) : new ArrayList<>();
        this.uvMode = uvMode != null ? uvMode : TrailUvMode.ARC_PROGRESS;
        this.referenceLength = referenceLength;
    }

    @HnsPostLoad
    private void normalizeLists() {
        if (this.impactParticles == null) {
            this.impactParticles = new ArrayList<>();
        }
        if (this.terrainSliceParticles == null) {
            this.terrainSliceParticles = new ArrayList<>();
        }
        if (this.thicknessLayers == null) {
            this.thicknessLayers = new ArrayList<>();
        }
        if (this.uvMode == null) {
            this.uvMode = TrailUvMode.ARC_PROGRESS;
        }
    }

    @Override
    public String getComponentId() {
        return "trailExtras";
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof TrailDefinition trail) {
            trail.applyExtras(
                    this.thicknessLayers,
                    this.impactParticles,
                    this.terrainSliceParticles,
                    this.uvMode,
                    this.referenceLength
            );
        }
    }

    public List<TrailLayer> getThicknessLayers() {
        return this.thicknessLayers;
    }

    public List<TrailLayer> getImpactParticles() {
        return this.impactParticles;
    }

    public List<TrailLayer> getTerrainSliceParticles() {
        return this.terrainSliceParticles;
    }

    public TrailUvMode getUvMode() {
        return this.uvMode;
    }

    public Float getReferenceLength() {
        return this.referenceLength;
    }
}
