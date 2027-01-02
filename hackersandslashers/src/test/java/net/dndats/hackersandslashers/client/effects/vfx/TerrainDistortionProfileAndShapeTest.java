package net.dndats.hackersandslashers.client.effects.vfx;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class TerrainDistortionProfileAndShapeTest {

    @Test
    @DisplayName("TerrainDistortionShape resolves crater/square, capsule, and circle polymorphically")
    public void testShapeMetricsAndCraterProfile() {
        Assertions.assertEquals(TerrainDistortionShape.CRATER, TerrainDistortionShape.resolve("crater", true));
        Assertions.assertEquals(TerrainDistortionShape.CRATER, TerrainDistortionShape.resolve("square", false));
        Assertions.assertEquals(TerrainDistortionShape.CAPSULE, TerrainDistortionShape.resolve(null, true));
        Assertions.assertEquals(TerrainDistortionShape.CIRCLE, TerrainDistortionShape.resolve(null, false));

        // Square crater uses Chebyshev distance and rises progressively toward the outer rim
        Assertions.assertEquals(3.0, TerrainDistortionShape.CRATER.computeMetricDistance(3.0, 2.0), 1e-6);
        Assertions.assertEquals(0.0f, TerrainDistortionShape.CRATER.computeLiftFactor(0.0f, 0.0f, 0.0, 0.0, 4.0), 1e-4f);
        Assertions.assertEquals(1.0f, TerrainDistortionShape.CRATER.computeLiftFactor(1.0f, 0.0f, 4.0, 0.0, 4.0), 1e-4f);
        Assertions.assertTrue(
                TerrainDistortionShape.CRATER.computeLiftFactor(0.9f, 0.0f, 3.6, 0.0, 4.0)
                        > TerrainDistortionShape.CRATER.computeLiftFactor(0.25f, 0.0f, 1.0, 0.0, 4.0)
        );
        Assertions.assertTrue(TerrainDistortionShape.CRATER.defaultsOutwardTilt());
    }

    @Test
    @DisplayName("TerrainDistortionProfile scales progressively, saturates thermal glow, and keeps growing radius and rim scale")
    public void testProgressiveStrengthAndThermalCooling() {
        TerrainDistortionProfile low = TerrainDistortionProfile.fromStrength(1.0f, true);
        Assertions.assertEquals(0.0f, low.scorchIntensity(), 1e-4f);
        Assertions.assertEquals(0.0f, low.heatIntensity(), 1e-4f);
        Assertions.assertEquals(0.0f, low.extraRimScale(), 1e-4f);

        TerrainDistortionProfile medium = TerrainDistortionProfile.fromStrength(2.5f, true);
        Assertions.assertTrue(medium.scorchIntensity() > 0.0f && medium.scorchIntensity() < 1.0f);
        Assertions.assertEquals(0.0f, medium.heatIntensity(), 1e-4f);
        Assertions.assertTrue(medium.extraRimScale() > 0.0f);

        TerrainDistortionProfile high = TerrainDistortionProfile.fromStrength(5.5f, true);
        TerrainDistortionProfile extreme = TerrainDistortionProfile.fromStrength(12.0f, true);
        Assertions.assertEquals(1.0f, high.scorchIntensity(), 1e-4f);
        Assertions.assertEquals(1.0f, high.heatIntensity(), 1e-4f);
        // Thermal effects saturate, while radius and outer rim scale keep increasing indefinitely
        Assertions.assertEquals(high.scorchIntensity(), extreme.scorchIntensity(), 1e-4f);
        Assertions.assertEquals(high.heatIntensity(), extreme.heatIntensity(), 1e-4f);
        Assertions.assertTrue(extreme.radiusMultiplier() > high.radiusMultiplier());
        Assertions.assertTrue(extreme.extraRimScale() > high.extraRimScale());

        // Glowing center cools from orange-yellow to charred charcoal across lifecycle
        int baseLight = (12 << 20) | (2 << 4);
        var impactSample = TerrainDistortionProfile.evaluateColorAndLight(1.0f, 1.0f, 0.02f, baseLight);
        var cooledSample = TerrainDistortionProfile.evaluateColorAndLight(1.0f, 1.0f, 0.85f, baseLight);
        Assertions.assertTrue(impactSample.red() > 0.85f && impactSample.green() > 0.55f);
        Assertions.assertTrue(((impactSample.packedLight() >> 4) & 0xF) >= 14);
        Assertions.assertTrue(cooledSample.red() < 0.25f && cooledSample.green() < 0.25f);
        Assertions.assertEquals(baseLight, cooledSample.packedLight());
    }
}
