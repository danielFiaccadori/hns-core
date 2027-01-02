package net.dndats.hackersandslashers.client.effects.vfx;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.TrailSparkConfig;
import net.dndats.hackersandslashers.utils.helper.CollisionCapsuleMathHelper;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class TrailSparkPhysicsAndTangentTest {

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @Test
    @DisplayName("CollisionCapsuleMathHelper.computeContactTangent resolves physical attack tangent at contact fraction")
    public void testComputeContactTangentAccuracy() {
        Vector3f lastBase = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f lastTip = new Vector3f(0.0f, 1.0f, 2.0f);
        Vector3f currBase = new Vector3f(1.0f, 1.0f, 0.0f);
        Vector3f currTip = new Vector3f(1.0f, 1.0f, 2.0f);

        Vector3f horizontalSlash = CollisionCapsuleMathHelper.computeContactTangent(
                lastBase, lastTip, currBase, currTip, new Vec3(1.0, 1.0, 1.0)
        );
        Assertions.assertEquals(1.0f, horizontalSlash.x, 1e-4f);
        Assertions.assertEquals(0.0f, horizontalSlash.y, 1e-4f);
        Assertions.assertEquals(0.0f, horizontalSlash.z, 1e-4f);

        // Mid-blade contact on rotational spin where base moves opposite or slower than tip
        Vector3f spinLastBase = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f spinLastTip = new Vector3f(-1.0f, 1.0f, 2.0f);
        Vector3f spinCurrBase = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f spinCurrTip = new Vector3f(1.0f, 1.0f, 2.0f);
        Vector3f spinMid = CollisionCapsuleMathHelper.computeContactTangent(
                spinLastBase, spinLastTip, spinCurrBase, spinCurrTip, new Vec3(0.5, 1.0, 1.0)
        );
        Assertions.assertEquals(1.0f, spinMid.x, 1e-4f);
        Assertions.assertEquals(0.0f, spinMid.y, 1e-4f);

        // Stationary thrust fallback uses blade axis forward direction
        Vector3f thrustBase = new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f thrustTip = new Vector3f(0.0f, 1.0f, 1.8f);
        Vector3f thrustDir = CollisionCapsuleMathHelper.computeContactTangent(
                thrustBase, thrustTip, thrustBase, thrustTip, new Vec3(0.0, 1.0, 1.8)
        );
        Assertions.assertEquals(0.0f, thrustDir.x, 1e-4f);
        Assertions.assertEquals(1.0f, thrustDir.z, 1e-4f);
    }

    @Test
    @DisplayName("TrailSparkPhysics scales speed and stretch with strength and forms near-square quads at low strength")
    public void testSparkPhysicsStretchAndDeceleration() {
        float slowSpeed = TrailSparkPhysics.computeInitialSpeed(0.05f);
        float fastSpeed = TrailSparkPhysics.computeInitialSpeed(1.5f);
        Assertions.assertTrue(fastSpeed > slowSpeed * 3.0f);

        TrailSparkPhysics.Dimensions lowStrengthDims = TrailSparkPhysics.computeDimensions(
                1.0f, 0.05f, slowSpeed, slowSpeed, 0.25f
        );
        // Low strength keeps aspect ratio close to 1:1 (slow square)
        float lowAspectRatio = lowStrengthDims.length() / lowStrengthDims.width();
        Assertions.assertTrue(lowAspectRatio >= 1.0f && lowAspectRatio < 1.2f);

        TrailSparkPhysics.Dimensions fastEarlyDims = TrailSparkPhysics.computeDimensions(
                1.0f, 1.5f, fastSpeed, fastSpeed, 0.22f
        );
        TrailSparkPhysics.Dimensions fastBrakedLateDims = TrailSparkPhysics.computeDimensions(
                1.0f, 1.5f, fastSpeed * 0.2f, fastSpeed, 0.85f
        );
        Assertions.assertTrue(fastEarlyDims.length() / fastEarlyDims.width() > 2.5f);
        Assertions.assertTrue(fastEarlyDims.length() > fastBrakedLateDims.length());
    }

    @Test
    @DisplayName("TrailLayer parses canonical spark { strength, lifetime } inside impactParticles and round-trips JSON")
    public void testTrailSparkHnsParsingAndInheritance() {
        String script = """
                weapon_vfx {
                    setup {
                        layers = []
                    }
                    impactParticles = [
                        {
                            id = "impact_sparks"
                            textures = ["hackersandslashers:textures/particle/attack_spark.png"]
                            scaleMultiplier = 1.4
                            renderParameters {
                                channels = additive_fade_out
                                opacity = 0.9
                            }
                            spark {
                                strength = 1.35
                                lifetime = 10
                            }
                        }
                    ]
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "spark_test.hns");
        Assertions.assertNotNull(parsed);
        TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class)
                .fromParsedScript(parsed, ResourceLocation.parse("hackersandslashers:spark_test"));
        Assertions.assertEquals(1, def.getImpactParticles().size());

        TrailLayer layer = def.getImpactParticles().get(0);
        Assertions.assertEquals(TrailLayer.ImpactEmissionMode.DIRECTIONAL_SPARKS, layer.getImpactEmissionMode());
        TrailSparkConfig spark = layer.getSpark();
        Assertions.assertNotNull(spark);
        Assertions.assertEquals(1.35f, spark.strength, 1e-4f);
        Assertions.assertEquals(10, spark.lifetime);
        Assertions.assertEquals(1.4f, spark.baseScale, 1e-4f);
        Assertions.assertEquals("hackersandslashers:textures/particle/attack_spark.png", spark.texture.toString());
        Assertions.assertEquals("hackersandslashers:additive_fade_out", spark.renderParameters.getChannelsId());

        JsonObject serialized = layer.toJson();
        Assertions.assertTrue(serialized.has("spark"));
        Assertions.assertEquals(1.35f, serialized.getAsJsonObject("spark").get("strength").getAsFloat(), 1e-4f);
    }
}
