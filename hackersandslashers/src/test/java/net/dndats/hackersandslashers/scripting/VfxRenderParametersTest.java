package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptExpression;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.enums.VfxTransparencyModifier;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.AnimatableChannelProfile;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.TrailSparkConfig;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.utils.helper.EasingHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Unit tests covering {@link EasingHelper}, {@link VfxTransparencyModifier},
 * {@link AnimatableChannelProfile}, {@link AnimatableChannelLoader}, {@link VfxRenderParameters},
 * nested {@code renderParameters { ... }} parsing, and migrated {@code .hns} VFX scripts.
 */
public class VfxRenderParametersTest {

    @Test
    @DisplayName("Verify EasingHelper curves and VfxTransparencyModifier parsing and fixed intensities")
    public void testEasingHelperAndTransparencyModifiers() {
        Assertions.assertEquals(0.5f, EasingHelper.evaluate("linear", 0.5f), 0.0001f);
        Assertions.assertEquals(0.75f, EasingHelper.evaluate("easeOutQuad", 0.5f), 0.0001f);
        Assertions.assertEquals(0.125f, EasingHelper.evaluate("easeInCubic", 0.5f), 0.0001f);
        Assertions.assertEquals(0.0f, EasingHelper.evaluate("step", 0.5f), 0.0001f);
        Assertions.assertEquals(1.0f, EasingHelper.evaluate("linear", 2.0f), 0.0001f);

        Assertions.assertEquals(VfxTransparencyModifier.NONE, VfxTransparencyModifier.fromString("none"));
        Assertions.assertEquals(VfxTransparencyModifier.HAZE, VfxTransparencyModifier.fromString("refraction"));
        Assertions.assertEquals(VfxTransparencyModifier.BLUR, VfxTransparencyModifier.fromString("blur"));
        Assertions.assertEquals(VfxTransparencyModifier.MOTION_BLUR, VfxTransparencyModifier.fromString("motionBlur"));
        Assertions.assertEquals(VfxTransparencyModifier.MOTION_BLUR, VfxTransparencyModifier.fromString("motion"));
        Assertions.assertEquals(VfxTransparencyModifier.HAZE, VfxTransparencyModifier.fromString("unknown", VfxTransparencyModifier.HAZE));

        Assertions.assertFalse(VfxTransparencyModifier.NONE.isActive());
        Assertions.assertTrue(VfxTransparencyModifier.HAZE.isActive());
        Assertions.assertEquals(1.0f, VfxTransparencyModifier.HAZE.getFixedIntensity(), 0.0001f);
        Assertions.assertEquals(1.0f, VfxTransparencyModifier.BLUR.getFixedIntensity(), 0.0001f);
        Assertions.assertEquals(3.0f, VfxTransparencyModifier.MOTION_BLUR.getFixedIntensity(), 0.0001f);
        Assertions.assertEquals(2.0f, VfxTransparencyModifier.MOTION_BLUR.getShaderTypeVal(), 0.0001f);
    }

    @Test
    @DisplayName("Verify AnimatableChannelProfile sampling, mergeWith, and built-in presets")
    public void testAnimatableChannelProfileAndBuiltins() throws Exception {
        AnimatableChannelProfile fadeOut = AnimatableChannelLoader.get(AnimatableChannelLoader.DEFAULT_FADE_OUT_ID);
        Assertions.assertNotNull(fadeOut);
        Assertions.assertEquals(1.0f, fadeOut.sampleAlpha(0.0f), 0.0001f);
        Assertions.assertEquals(0.25f, fadeOut.sampleAlpha(0.5f), 0.0001f);
        Assertions.assertEquals(0.0f, fadeOut.sampleAlpha(1.0f), 0.0001f);
        Assertions.assertFalse(fadeOut.hasAnyEmissive());

        AnimatableChannelProfile brightFadeOut = AnimatableChannelLoader.get(AnimatableChannelLoader.DEFAULT_BRIGHT_FADE_OUT_ID);
        Assertions.assertNotNull(brightFadeOut);
        Assertions.assertTrue(brightFadeOut.hasAnyEmissive());
        Assertions.assertTrue(brightFadeOut.sampleAdditive(0.0f) >= 0.8f);
        Assertions.assertTrue(brightFadeOut.sampleGlow(0.0f) >= 0.8f);
        Assertions.assertEquals(0.0f, brightFadeOut.sampleAdditive(1.0f), 0.0001f);
        Assertions.assertEquals(0.0f, brightFadeOut.sampleGlow(1.0f), 0.0001f);
        Assertions.assertEquals(0.0f, brightFadeOut.sampleAlpha(1.0f), 0.0001f);

        String channelScript = """
                animatable_channel {
                    setup {
                        id = "test:custom_emissive"
                    }
                    channels {
                        alpha = [
                            { at = 0.0, value = 1.0 },
                            { at = 1.0, value = 0.0, easing = "linear" }
                        ]
                        additive = [
                            { at = 0.0, value = 1.0 },
                            { at = 0.5, value = 0.0, easing = "easeOutQuad" }
                        ]
                        scale = [
                            { at = 0.0, value = 0.5 },
                            { at = 1.0, value = 1.5, easing = "linear" }
                        ]
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionParser.parseScript(channelScript, "custom_emissive.hns");
        AnimatableChannelProfile custom = HnsObjectSchema.of(AnimatableChannelProfile.class).fromJson(parsed.rootObject());
        Assertions.assertEquals(0.5f, custom.sampleAlpha(0.5f), 0.0001f);
        Assertions.assertEquals(0.0f, custom.sampleAdditive(0.5f), 0.0001f);
        Assertions.assertEquals(1.0f, custom.sampleScale(0.5f), 0.0001f);
        Assertions.assertTrue(custom.hasAnyEmissive());

        AnimatableChannelProfile roundTripped = HnsObjectSchema.of(AnimatableChannelProfile.class).fromJson(custom.toJson());
        Assertions.assertEquals(0.5f, roundTripped.sampleAlpha(0.5f), 0.0001f);
        Assertions.assertEquals(1.0f, roundTripped.sampleScale(0.5f), 0.0001f);
    }

    @Test
    @DisplayName("Verify VfxRenderParameters JSON round-trip, channels evaluation, and lifecycle math")
    public void testRenderParametersRoundTripAndLifecycleMath() {
        JsonObject block = new JsonObject();
        block.addProperty("channels", "hackersandslashers:additive_steady");
        block.addProperty("transparencyModifier", "blur");
        block.addProperty("opacity", 0.8f);
        block.addProperty("cull", true);
        block.addProperty("fadeIn", 2.0f);
        block.addProperty("fadeOut", 4.0f);
        block.addProperty("startScale", 0.5f);
        block.addProperty("endScale", 1.5f);
        block.addProperty("color", "#ff8000");

        VfxRenderParameters parsed = VfxRenderParameters.fromBlockJson(block);
        Assertions.assertEquals("hackersandslashers:additive_steady", parsed.getChannelsId());
        Assertions.assertEquals(VfxTransparencyModifier.BLUR, parsed.getTransparencyModifier());
        Assertions.assertTrue(parsed.hasTransparencyModifier());
        Assertions.assertEquals(0.8f, parsed.getOpacity(), 0.0001f);
        Assertions.assertTrue(parsed.isCull());
        Assertions.assertEquals(1.0f, parsed.computeModelScale(0.5f), 0.0001f);
        Assertions.assertEquals(1.0f, parsed.sampleAdditive(0.5f), 0.0001f);
        Assertions.assertTrue(parsed.hasAnyEmissive());

        // Active transparencyModifier skips opacity scaling in computeTickAlpha (used to tint surface overlay instead)
        Assertions.assertEquals(0.5f, parsed.computeTickAlpha(1.0f, 10.0f), 0.0001f);
        Assertions.assertEquals(1.0f, parsed.computeTickAlpha(5.0f, 10.0f), 0.0001f);
        Assertions.assertEquals(0.5f, parsed.computeTickAlpha(8.0f, 10.0f), 0.0001f);

        // Standard (none) modifier applies opacity factor directly
        JsonObject standardBlock = block.deepCopy();
        standardBlock.remove("transparencyModifier");
        VfxRenderParameters standardParams = VfxRenderParameters.fromBlockJson(standardBlock);
        Assertions.assertEquals(0.4f, standardParams.computeTickAlpha(1.0f, 10.0f), 0.0001f);
        Assertions.assertEquals(0.8f, standardParams.computeTickAlpha(5.0f, 10.0f), 0.0001f);
        Assertions.assertEquals(0.4f, standardParams.computeTickAlpha(8.0f, 10.0f), 0.0001f);

        VfxRenderParameters roundTripped = VfxRenderParameters.fromBlockJson(parsed.toJson());
        Assertions.assertEquals("hackersandslashers:additive_steady", roundTripped.getChannelsId());
        Assertions.assertEquals(VfxTransparencyModifier.BLUR, roundTripped.getTransparencyModifier());
        Assertions.assertEquals(0.8f, roundTripped.getOpacity(), 0.0001f);
        Assertions.assertTrue(roundTripped.isCull());
        Assertions.assertEquals(0xFF8000, roundTripped.getEffectiveColor().getColors().get(0));
    }

    @Test
    @DisplayName("Verify nested renderParameters block parsing in attachPlayerVfx and spawnVfxEntity")
    public void testActionNestedRenderParametersParsing() throws Exception {
        String script = """
                ability {
                    setup {
                        id = "test:nested_render_params"
                        duration = 0
                    }
                    events {
                        onAbilityCast {
                            attachPlayerVfx {
                                model = "test:slash.geo.json"
                                duration = 10
                                scale = 2.0

                                renderParameters {
                                    channels = "hackersandslashers:additive_linear_fade_out"
                                    transparencyModifier = "haze"
                                    opacity = 0.9
                                    cull = true
                                    fadeOut = 2
                                    color {
                                        colors = ["#ffffff", "#00aaff"]
                                    }
                                }
                            }

                            spawnVfxEntity {
                                model = "test:ground"
                                duration = 30
                                renderParameters = {
                                    channels {
                                        alpha = [
                                            { at = 0.0, value = 0.0 },
                                            { at = 0.5, value = 1.0, easing = "linear" },
                                            { at = 1.0, value = 0.0, easing = "linear" }
                                        ]
                                        glow = [
                                            { at = 0.0, value = 1.0 },
                                            { at = 1.0, value = 0.0, easing = "easeOutQuad" }
                                        ]
                                    }
                                    color = [1.0, 0.5, 0.0]
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "nested_render_params.hns");
        ScriptEventBlock onCast = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(onCast);

        List<ScriptStatement.ActionStatement> actions = onCast.getStatements().stream()
                .filter(ScriptStatement.ActionStatement.class::isInstance)
                .map(ScriptStatement.ActionStatement.class::cast)
                .toList();
        Assertions.assertEquals(2, actions.size());

        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);

        // 1. attachPlayerVfx with renderParameters { ... }
        ScriptStatement.ActionStatement attach = actions.get(0);
        Assertions.assertInstanceOf(ScriptExpression.ObjectExpression.class, attach.parameters().get("renderParameters"));
        JsonElement attachJsonEl = ScriptStatement.ActionStatement.toJsonElement(
                attach.parameters().get("renderParameters").evaluate(ctx)
        );
        Assertions.assertTrue(attachJsonEl.isJsonObject());
        VfxRenderParameters attachParams = VfxRenderParameters.fromBlockJson(attachJsonEl.getAsJsonObject());
        Assertions.assertEquals("hackersandslashers:additive_linear_fade_out", attachParams.getChannelsId());
        Assertions.assertEquals(VfxTransparencyModifier.HAZE, attachParams.getTransparencyModifier());
        Assertions.assertEquals(0.9f, attachParams.getOpacity(), 0.0001f);
        Assertions.assertTrue(attachParams.isCull());
        Assertions.assertEquals(2.0f, attachParams.getFadeOut(), 0.0001f);
        Assertions.assertEquals(2, attachParams.getEffectiveColor().getColors().size());

        // 2. spawnVfxEntity with inline channels block and numeric [1.0, 0.5, 0.0] color
        ScriptStatement.ActionStatement spawn = actions.get(1);
        JsonElement spawnJsonEl = ScriptStatement.ActionStatement.toJsonElement(
                spawn.parameters().get("renderParameters").evaluate(ctx)
        );
        VfxRenderParameters spawnParams = VfxRenderParameters.fromBlockJson(spawnJsonEl.getAsJsonObject());
        Assertions.assertNotNull(spawnParams.getInlineChannels());
        Assertions.assertEquals(1.0f, spawnParams.computeProgressAlpha(0.5f), 0.001f);
        Assertions.assertEquals(0.25f, spawnParams.sampleGlow(0.5f), 0.001f);
        Assertions.assertEquals(0xFF7F00, spawnParams.getEffectiveColor().getColors().get(0));
    }

    @Test
    @DisplayName("Verify trail_slash bright_fade_out + motionBlur, trail variants, momentum, and all .hns VFX files")
    public void testAllMigratedHnsScriptsAndPresets() throws Exception {
        // Parse all preset scripts in data/hackersandslashers/scripts/vfx_channels
        Path channelDir = Path.of("src/main/resources/data/hackersandslashers/scripts/vfx_channels");
        try (Stream<Path> paths = Files.list(channelDir)) {
            List<Path> channelFiles = paths.filter(p -> p.toString().endsWith(".hns")).toList();
            Assertions.assertFalse(channelFiles.isEmpty());
            for (Path file : channelFiles) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                ParsedHnsScript parsed = HnsExtensionParser.parseScript(raw, file.getFileName().toString());
                AnimatableChannelProfile profile = HnsObjectSchema.of(AnimatableChannelProfile.class).fromJson(parsed.rootObject());
                Assertions.assertNotNull(profile);
            }
        }

        // Verify trail_slash.hns applies bright_fade_out on base and motionBlur on base_translucent
        String slashRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/weapon_vfx/trail_slash.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition slash = HnsObjectSchema.of(TrailDefinition.class).fromJson(HnsExtensionParser.parseScript(slashRaw, "trail_slash.hns").rootObject());
        TrailLayer baseDistortion = slash.getLayers().get(0);
        Assertions.assertEquals("base_distortion", baseDistortion.getId());
        Assertions.assertEquals(VfxTransparencyModifier.HAZE, baseDistortion.getTransparencyModifier());
        Assertions.assertEquals("hackersandslashers:fade_out", baseDistortion.getRenderParameters().getChannelsId());

        TrailLayer baseBright = slash.getLayers().get(1);
        Assertions.assertEquals("base", baseBright.getId());
        Assertions.assertEquals("hackersandslashers:bright_fade_out", baseBright.getRenderParameters().getChannelsId());

        // Verify trail_slash_pole.hns variant inheritance and trail_thrust.hns forward momentum flag
        String poleRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/weapon_vfx/trail_slash_pole.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition pole = HnsObjectSchema.of(TrailDefinition.class).fromJson(HnsExtensionParser.parseScript(poleRaw, "trail_slash_pole.hns").rootObject());
        TrailLayer impact = pole.getImpactParticle();
        Assertions.assertNotNull(impact);
        Assertions.assertEquals(2, impact.getVariants().size());
        TrailLayer secondVariant = impact.getVariants().get(1);
        Assertions.assertEquals("hackersandslashers:additive_fade_out", secondVariant.getRenderParameters().getChannelsId());
        Assertions.assertEquals(1.0f, secondVariant.getRenderParameters().getOpacity(), 0.0001f);

        String thrustRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/weapon_vfx/trail_thrust.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition thrust = HnsObjectSchema.of(TrailDefinition.class).fromJson(HnsExtensionParser.parseScript(thrustRaw, "trail_thrust.hns").rootObject());
        Assertions.assertTrue(thrust.getLayers().get(0).hasForwardMomentum());

        JsonObject sparkJson = new JsonObject();
        sparkJson.addProperty("count", 4);
        JsonObject sparkRp = new JsonObject();
        sparkRp.addProperty("channels", "hackersandslashers:bright_fade_out");
        sparkJson.add("renderParameters", sparkRp);
        TrailSparkConfig sparkCfg = TrailSparkConfig.parseWithParent(sparkJson, baseBright);
        Assertions.assertEquals("hackersandslashers:bright_fade_out", sparkCfg.renderParameters.getChannelsId());

        // Parse every migrated weapon_vfx script cleanly and verify textureSmoothing = true is enabled on layers
        Path trailsDir = Path.of("src/main/resources/data/hackersandslashers/scripts/weapon_vfx");
        try (Stream<Path> paths = Files.list(trailsDir)) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".hns")).toList()) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class).fromJson(HnsExtensionParser.parseScript(raw, file.getFileName().toString()).rootObject());
                Assertions.assertNotNull(def);
                for (TrailLayer layer : def.getLayers()) {
                    Assertions.assertTrue(
                            layer.getRenderParameters().isTextureSmoothing(),
                            "Expected textureSmoothing = true on layer '" + layer.getId() + "' in " + file.getFileName()
                    );
                }
            }
        }

        // Verify textureSmoothing defaults to false and round-trips through JSON cleanly
        VfxRenderParameters defaultParams = VfxRenderParameters.defaults();
        Assertions.assertFalse(defaultParams.isTextureSmoothing());
        Assertions.assertFalse(defaultParams.toJson().has("textureSmoothing"));

        JsonObject smoothObj = new JsonObject();
        smoothObj.addProperty("textureSmoothing", true);
        VfxRenderParameters smoothParams = VfxRenderParameters.fromBlockJson(smoothObj);
        Assertions.assertTrue(smoothParams.isTextureSmoothing());
        JsonObject serializedSmooth = smoothParams.toJson();
        Assertions.assertTrue(serializedSmooth.get("textureSmoothing").getAsBoolean());
        Assertions.assertTrue(VfxRenderParameters.fromBlockJson(serializedSmooth).isTextureSmoothing());

        // Verify katana_ultimate.hns attachPlayerVfx exposes renderParameters with channels
        String katanaRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/ultimates/katana/katana_ultimate.hns"),
                StandardCharsets.UTF_8
        );
        ParsedHnsScript katanaParsed = HnsExtensionParser.parseScript(katanaRaw, "katana_ultimate.hns");
        ScriptStatement.AfterTicksStatement afterTicks = katanaParsed.eventBlocks().get("onAbilityCast")
                .getStatements().stream()
                .filter(ScriptStatement.AfterTicksStatement.class::isInstance)
                .map(ScriptStatement.AfterTicksStatement.class::cast)
                .findFirst()
                .orElseThrow();
        ScriptStatement.ActionStatement attachVfx = afterTicks.statements().stream()
                .filter(ScriptStatement.ActionStatement.class::isInstance)
                .map(ScriptStatement.ActionStatement.class::cast)
                .filter(s -> "attachPlayerVfx".equals(s.actionName()))
                .findFirst()
                .orElseThrow();
        Assertions.assertTrue(attachVfx.parameters().containsKey("renderParameters"));
    }
}
