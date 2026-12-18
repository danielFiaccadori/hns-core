package net.dndats.hnscript;

import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.FancyPathParser;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Verifies unified path normalization via {@link FancyPathParser}, inline Base64 rejection,
 * {@code @HnsProperty(assetRef = true)} binding, and AST action parameter resolution.
 */
public class FancyPathParserTest {

    @HnsObject(
            value = "fancy_path_probe",
            directory = "scripts/probes",
            capability = ScriptEventCapability.CLIENT_SIDE
    )
    public static class PathProbeObject extends ScriptableObject {
        @HnsProperty(value = "icon", scope = PropertyScope.SETUP_ONLY, assetRef = true)
        public String icon;

        @HnsProperty(value = "flourish", scope = PropertyScope.SETUP_ONLY, assetRef = true)
        public ResourceLocation flourish;
    }

    @Test
    @DisplayName("FancyPathParser normalizes relative, parent-traversed, pack-root, and namespaced paths uniformly")
    public void testUnifiedPathResolutionAndTraversal() {
        ResourceLocation scriptContext = ResourceLocation.fromNamespaceAndPath(
                "myaddon", "scripts/augments/fire_rune.hns"
        );

        Assertions.assertEquals(
                "myaddon:scripts/augments/fire_rune.png",
                FancyPathParser.parseString("fire_rune.png", scriptContext)
        );
        Assertions.assertEquals(
                "myaddon:scripts/augments/sub/fire_rune.png",
                FancyPathParser.parseString("./sub/fire_rune.png", scriptContext)
        );
        Assertions.assertEquals(
                "myaddon:scripts/icons/rune_flourish.png",
                FancyPathParser.parseString("../icons/rune_flourish.png", scriptContext)
        );
        Assertions.assertEquals(
                "myaddon:textures/item/fire_rune.png",
                FancyPathParser.parseString("../../textures/item/fire_rune.png", scriptContext)
        );
        // Attempting to escape above namespace root returns EMPTY
        Assertions.assertTrue(
                FancyPathParser.parse("../../../outside.png", scriptContext).isEmpty()
        );

        // Pack-root and namespaced normalization (with dot-dot collapse)
        Assertions.assertEquals(
                "otherpack:icons/flourish.png",
                FancyPathParser.parseString("/data/otherpack/scripts/../icons/flourish.png", scriptContext)
        );
        Assertions.assertEquals(
                "otherpack:textures/vfx/slash.png",
                FancyPathParser.parseString("assets/otherpack/textures/sub/../vfx/slash.png", scriptContext)
        );
        Assertions.assertEquals(
                "otherpack:scripts/vfx/slash.geo.json",
                FancyPathParser.parseString("otherpack:scripts/sub/../vfx/slash.geo.json", scriptContext)
        );
        // Dotted sound/registry ID without asset extension preserves minecraft fallback
        Assertions.assertEquals(
                "minecraft:entity.blaze.shoot",
                FancyPathParser.parseString("entity.blaze.shoot", scriptContext)
        );
    }

    @Test
    @DisplayName("FancyPathParser explicitly rejects inline Base64 data URIs and encoded blobs")
    public void testRejectsInlineBase64InScriptLines() {
        ResourceLocation context = ResourceLocation.fromNamespaceAndPath("myaddon", "scripts/augments/test.hns");
        String rawPngB64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";
        String pngDataUri = "data:image/png;base64," + rawPngB64;
        String rawOggB64 = Base64.getEncoder().encodeToString("OggS_payload_data".getBytes(StandardCharsets.UTF_8));
        String oggDataUri = "data:audio/ogg;base64," + rawOggB64;

        Assertions.assertTrue(FancyPathParser.parse(pngDataUri, context).isEmpty());
        Assertions.assertTrue(FancyPathParser.parse(rawPngB64, context).isEmpty());
        Assertions.assertTrue(FancyPathParser.parse(oggDataUri, context).isEmpty());
        Assertions.assertTrue(FancyPathParser.parse(rawOggB64, context).isEmpty());
        Assertions.assertNull(FancyPathParser.parseLocation(pngDataUri, context));
        Assertions.assertNull(FancyPathParser.parseString(oggDataUri, context));
    }

    @Test
    @DisplayName("HnsProperty(assetRef = true) and AST event actions resolve script-relative paths cleanly")
    public void testSchemaAssetRefAndAstActionResolution() {
        HnsObjectSchema<PathProbeObject> probeSchema = HnsObjectSchema.of(PathProbeObject.class);
        ScriptEventRegistry.register("PathProbe").supports(EventPhase.POST);
        ScriptActionRegistry.register("spawnVfxEntity", (ctx, params) -> {});
        ScriptActionRegistry.register("replaceCrosshair", (ctx, params) -> {});

        String probeSource = """
                fancy_path_probe {
                    setup {
                        id = "myaddon:sample_probe"
                        icon = "probe_icon.png"
                        flourish = "../shared/flourish.png"
                    }
                }
                """;
        ParsedHnsScript parsedProbe = HnsExtensionInterpreter.interpretScript(
                probeSource, "myaddon:scripts/probes/sub/probe.hns"
        );
        PathProbeObject probe = probeSchema.fromParsedScript(parsedProbe);
        Assertions.assertEquals("myaddon:scripts/probes/sub/probe_icon.png", probe.icon);
        Assertions.assertEquals(
                ResourceLocation.fromNamespaceAndPath("myaddon", "scripts/probes/shared/flourish.png"),
                probe.flourish
        );

        String emitterSource = """
                event_emitter {
                    setup {
                        id = "myaddon:vfx_path_emitter"
                    }
                    events {
                        onPathProbePost {
                            spawnVfxEntity {
                                model = "slash.geo.json"
                                texture = "./slash.png"
                                animation = "../anim/slash.animation.json"
                            }
                            replaceCrosshair {
                                texture = "crosshair.png"
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedEmitter = HnsExtensionInterpreter.interpretScript(
                emitterSource, "myaddon:scripts/event_emitters/slash/emitter.hns"
        );
        EventEmitterDefinition emitter = HnsObjectSchema.of(EventEmitterDefinition.class).fromParsedScript(parsedEmitter);
        var block = emitter.getEventBlock("onPathProbePost");
        Assertions.assertNotNull(block);
        Assertions.assertEquals(2, block.getStatements().size());

        var vfxStmt = Assertions.assertInstanceOf(ScriptStatement.ActionStatement.class, block.getStatements().get(0));
        var vfxParams = vfxStmt.evaluateParams(new ScriptExecutionContext(null, null, null, null));
        Assertions.assertEquals("myaddon:scripts/event_emitters/slash/slash.geo.json", vfxParams.getString("model", ""));
        Assertions.assertEquals("myaddon:scripts/event_emitters/slash/slash.png", vfxParams.getString("texture", ""));
        Assertions.assertEquals("myaddon:scripts/event_emitters/anim/slash.animation.json", vfxParams.getString("animation", ""));

        var chStmt = Assertions.assertInstanceOf(ScriptStatement.ActionStatement.class, block.getStatements().get(1));
        var chParams = chStmt.evaluateParams(new ScriptExecutionContext(null, null, null, null));
        Assertions.assertEquals("myaddon:scripts/event_emitters/slash/crosshair.png", chParams.getString("texture", ""));
    }

    @Test
    @DisplayName("ResourceHelper.normalizeAssetPath and AssetLoader.getModel handle empty prefixes without looping")
    public void testEmptyPrefixAssetLookupDoesNotLoop() {
        Assertions.assertEquals("scripts/vfx/slash.geo.json",
                ResourceHelper.normalizeAssetPath("scripts/vfx/slash.geo.json", "", ""));

        ResourceLocation modelId = ResourceLocation.fromNamespaceAndPath("myaddon", "scripts/vfx/slash.geo.json");
        byte[] modelBytes = "{}".getBytes(StandardCharsets.UTF_8);
        Map<ResourceLocation, byte[]> cache = Map.of(modelId, modelBytes);
        Assertions.assertArrayEquals(modelBytes, ResourceHelper.lookupAssetBytes(cache, modelId, "", ""));
        Assertions.assertNull(ResourceHelper.lookupAssetBytes(
                cache,
                ResourceLocation.fromNamespaceAndPath("myaddon", "missing_sound_probe"),
                "",
                ""
        ));
    }
}
