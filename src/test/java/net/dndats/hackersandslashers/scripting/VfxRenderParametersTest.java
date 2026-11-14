package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptExpression;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.enums.VfxBlendMode;
import net.dndats.hackersandslashers.scripting.enums.VfxEaseMode;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Unit tests covering the unified {@link VfxRenderParameters}, polymorphic {@link VfxBlendMode}
 * and {@link VfxEaseMode}, nested {@code renderParameters { ... }} block parsing in procedural actions,
 * and deep inheritance across trail variants and first-person overrides.
 */
public class VfxRenderParametersTest {

    @Test
    @DisplayName("Verify VfxBlendMode and VfxEaseMode aliases and polymorphic curves")
    public void testBlendAndEaseModePolymorphism() {
        Assertions.assertEquals(VfxBlendMode.CORE_GLOW, VfxBlendMode.fromString("energy"));
        Assertions.assertEquals(VfxBlendMode.CORE_GLOW, VfxBlendMode.fromString("core_glow"));
        Assertions.assertEquals(VfxBlendMode.DISTORTION, VfxBlendMode.fromString("refraction"));
        Assertions.assertEquals(VfxBlendMode.ADDITIVE, VfxBlendMode.fromString("additive"));
        Assertions.assertEquals(VfxBlendMode.TRANSLUCENT, VfxBlendMode.fromString("unknown", VfxBlendMode.TRANSLUCENT));

        Assertions.assertEquals(VfxEaseMode.LINEAR, VfxEaseMode.fromString("fadeOut"));
        Assertions.assertEquals(VfxEaseMode.FADE, VfxEaseMode.fromString("fade"));
        Assertions.assertEquals(VfxEaseMode.SHRINK_AND_FADE, VfxEaseMode.fromString("shrink_and_fade"));
        Assertions.assertEquals(VfxEaseMode.FADE_AND_GROW, VfxEaseMode.fromString("fadeAndGrow"));
        Assertions.assertEquals(VfxEaseMode.MOMENTUM_FADE, VfxEaseMode.fromString("momentum_fade"));
        Assertions.assertEquals(VfxEaseMode.FADE_IN_OUT, VfxEaseMode.fromString("fadeInOut"));

        Assertions.assertEquals(1.0f, VfxEaseMode.NONE.computeAlpha(0.75f), 0.0001f);
        Assertions.assertEquals(0.25f, VfxEaseMode.LINEAR.computeAlpha(0.75f), 0.0001f);
        Assertions.assertEquals(0.75f, VfxEaseMode.FADE.computeAlpha(0.5f), 0.0001f);
        Assertions.assertEquals(1.0f, VfxEaseMode.FADE_IN_OUT.computeAlpha(0.5f), 0.001f);
        Assertions.assertEquals(2.0f, VfxEaseMode.FADE_AND_GROW.computeScaleMultiplier(1.0f), 0.0001f);
        Assertions.assertTrue(VfxEaseMode.MOMENTUM_FADE.hasForwardMomentum());
    }

    @Test
    @DisplayName("Verify VfxRenderParameters JSON round-trip, tick alpha, and scale interpolation")
    public void testRenderParametersRoundTripAndLifecycleMath() {
        JsonObject block = new JsonObject();
        block.addProperty("blendMode", "additive");
        block.addProperty("easeMode", "none");
        block.addProperty("opacity", 0.8f);
        block.addProperty("emissive", false);
        block.addProperty("cull", true);
        block.addProperty("fadeIn", 2.0f);
        block.addProperty("fadeOut", 4.0f);
        block.addProperty("startScale", 0.5f);
        block.addProperty("endScale", 1.5f);
        block.addProperty("color", "#ff8000");

        VfxRenderParameters parsed = VfxRenderParameters.fromBlockJson(block);
        Assertions.assertEquals(VfxBlendMode.ADDITIVE, parsed.getBlendMode());
        Assertions.assertEquals(VfxEaseMode.NONE, parsed.getEaseMode());
        Assertions.assertEquals(0.8f, parsed.getOpacity(), 0.0001f);
        Assertions.assertFalse(parsed.isEmissive());
        Assertions.assertTrue(parsed.isCull());
        Assertions.assertEquals(1.0f, parsed.computeModelScale(0.5f), 0.0001f);

        // At tick 1/2 fadeIn -> 0.5 * opacity (0.8) = 0.4
        Assertions.assertEquals(0.4f, parsed.computeTickAlpha(1.0f, 10.0f), 0.0001f);
        // At tick 5 (plateau) -> 1.0 * opacity (0.8) = 0.8
        Assertions.assertEquals(0.8f, parsed.computeTickAlpha(5.0f, 10.0f), 0.0001f);
        // At tick 8 (remaining 2/4 fadeOut) -> 0.5 * opacity (0.8) = 0.4
        Assertions.assertEquals(0.4f, parsed.computeTickAlpha(8.0f, 10.0f), 0.0001f);

        VfxRenderParameters roundTripped = VfxRenderParameters.fromBlockJson(parsed.toJson());
        Assertions.assertEquals(VfxBlendMode.ADDITIVE, roundTripped.getBlendMode());
        Assertions.assertEquals(0.8f, roundTripped.getOpacity(), 0.0001f);
        Assertions.assertFalse(roundTripped.isEmissive());
        Assertions.assertTrue(roundTripped.isCull());
        Assertions.assertEquals(0xFF8000, roundTripped.getEffectiveColor().getColors().get(0));
    }

    @Test
    @DisplayName("Verify nested renderParameters block parsing in attachPlayerVfx and spawnVfxEntity")
    public void testActionNestedRenderParametersParsing() throws Exception {
        String script = """
                ultimate {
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
                                    blendMode = "additive"
                                    easeMode = "fadeOut"
                                    opacity = 0.9
                                    emissive = true
                                    cull = true
                                    fadeOut = 2
                                    color {
                                        colors = ["#ffffff", "#00aaff"]
                                    }
                                    distortion {
                                        type = "haze"
                                        intensity = 1.5
                                    }
                                }
                            }

                            spawnVfxEntity {
                                model = "test:ground"
                                duration = 30
                                renderParameters = {
                                    blendMode = "core_glow"
                                    easeMode = "fadeInOut"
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
        Assertions.assertEquals(VfxBlendMode.ADDITIVE, attachParams.getBlendMode());
        Assertions.assertEquals(VfxEaseMode.LINEAR, attachParams.getEaseMode());
        Assertions.assertEquals(0.9f, attachParams.getOpacity(), 0.0001f);
        Assertions.assertTrue(attachParams.isCull());
        Assertions.assertEquals(2.0f, attachParams.getFadeOut(), 0.0001f);
        Assertions.assertNotNull(attachParams.getDistortion());
        Assertions.assertEquals("haze", attachParams.getDistortion().getType());
        Assertions.assertEquals(1.5f, attachParams.getDistortion().getIntensity(), 0.0001f);
        Assertions.assertEquals(2, attachParams.getEffectiveColor().getColors().size());

        // 2. spawnVfxEntity with renderParameters = { ... } and numeric [1.0, 0.5, 0.0] color
        ScriptStatement.ActionStatement spawn = actions.get(1);
        JsonElement spawnJsonEl = ScriptStatement.ActionStatement.toJsonElement(
                spawn.parameters().get("renderParameters").evaluate(ctx)
        );
        VfxRenderParameters spawnParams = VfxRenderParameters.fromBlockJson(spawnJsonEl.getAsJsonObject());
        Assertions.assertEquals(VfxBlendMode.CORE_GLOW, spawnParams.getBlendMode());
        Assertions.assertEquals(VfxEaseMode.FADE_IN_OUT, spawnParams.getEaseMode());
        Assertions.assertEquals(0xFF7F00, spawnParams.getEffectiveColor().getColors().get(0));
    }

    @Test
    @DisplayName("Verify trail variant and katana_ultimate renderParameters deep-merge and round-trip")
    public void testTrailVariantDeepMergeAndKatanaUltimateRenderParameters() throws Exception {
        String poleRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/scripts/trails/trail_slash_pole.hns"),
                StandardCharsets.UTF_8
        );
        TrailDefinition pole = TrailDefinition.fromJson(HnsExtensionParser.parseScript(poleRaw, "trail_slash_pole.hns").rootObject());
        TrailLayer impact = pole.getImpactParticle();
        Assertions.assertNotNull(impact);
        Assertions.assertEquals(2, impact.getVariants().size());

        // Variant 2 only specifies renderParameters { easeMode = "fade" }, so it must inherit blendMode="additive" and opacity=1.0
        TrailLayer secondVariant = impact.getVariants().get(1);
        Assertions.assertEquals(VfxBlendMode.ADDITIVE, secondVariant.getBlendModeEnum());
        Assertions.assertEquals(1.0f, secondVariant.getOpacity(), 0.0001f);
        Assertions.assertEquals(VfxEaseMode.FADE, secondVariant.getEaseModeEnum());

        // Verify katana_ultimate.hns attachPlayerVfx exposes renderParameters
        String katanaRaw = Files.readString(
                Path.of("src/main/resources/data/hackersandslashers/ultimates/katana_ultimate.hns"),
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
