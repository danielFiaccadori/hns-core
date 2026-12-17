package net.dndats.hnscript;

import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.HnsSoundManager;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.utils.helper.HnsSoundHelper;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.function.Function;

/**
 * Verifies unified sound resolution, Base64/.ogg conversion, AssetLoader registration,
 * and script-relative {@code playSound} pre-resolution inside {@code :hnscript}.
 */
public class HnsSoundChannelTest {

    private static byte[] sampleOggBytes() {
        return new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66};
    }

    @Test
    @DisplayName("HnsSoundHelper resolves script-relative .ogg files via FancyPathParser and rejects inline Base64 payloads")
    public void testBase64AndRelativeSoundConversion() {
        byte[] fakeOgg = sampleOggBytes();
        String rawBase64 = Base64.getEncoder().encodeToString(fakeOgg);
        String dataUri = "data:audio/ogg;base64," + rawBase64;

        ResourceLocation scriptSource = ResourceLocation.fromNamespaceAndPath(
                "custompack", "scripts/fightstyles/battleaxe/battleaxe.hns"
        );

        // Inline Base64 payloads directly in script lines are no longer supported
        Assertions.assertNull(HnsSoundHelper.resolveAndRegisterSound(rawBase64, scriptSource, null));
        Assertions.assertNull(HnsSoundHelper.resolveAndRegisterSound(dataUri, scriptSource, null));

        ResourceLocation expectedOggLoc = ResourceLocation.fromNamespaceAndPath(
                "custompack", "scripts/fightstyles/battleaxe/custom_swing.ogg"
        );
        ResourceLocation expectedParentOggLoc = ResourceLocation.fromNamespaceAndPath(
                "custompack", "scripts/fightstyles/shared_swing.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc ->
                (expectedOggLoc.equals(loc) || expectedParentOggLoc.equals(loc)) ? fakeOgg : null;
        ResourceHelper.registerFallbackByteResolver(resolver);
        try {
            ResourceLocation resolvedFromOgg = HnsSoundHelper.resolveAndRegisterSound("custom_swing.ogg", scriptSource, null);
            ResourceLocation resolvedWithoutExt = HnsSoundHelper.resolveAndRegisterSound("./custom_swing", scriptSource, null);
            ResourceLocation resolvedParent = HnsSoundHelper.resolveAndRegisterSound("../shared_swing.ogg", scriptSource, null);
            Assertions.assertEquals(
                    ResourceLocation.fromNamespaceAndPath("custompack", "scripts/fightstyles/battleaxe/custom_swing"),
                    resolvedFromOgg
            );
            Assertions.assertEquals(resolvedFromOgg, resolvedWithoutExt);
            Assertions.assertArrayEquals(fakeOgg, AssetLoader.INSTANCE.getSound(resolvedFromOgg));
            Assertions.assertEquals(
                    ResourceLocation.fromNamespaceAndPath("custompack", "scripts/fightstyles/shared_swing"),
                    resolvedParent
            );
            Assertions.assertArrayEquals(fakeOgg, AssetLoader.INSTANCE.getSound(resolvedParent));
        } finally {
            ResourceHelper.unregisterFallbackByteResolver(resolver);
        }
    }

    @Test
    @DisplayName("HnsObjectSchema pre-resolves relative playSound paths inside .hns event blocks")
    public void testPlaySoundRelativeResolutionInScriptEvents() {
        HnsAnnotationManager.registerAnnotatedClass(HnsSoundManager.class);
        Assertions.assertTrue(ScriptActionRegistry.isRegistered("playSound"));

        ScriptEventRegistry.register("SoundTest").supports(EventPhase.POST);

        byte[] fakeOgg = sampleOggBytes();
        ResourceLocation expectedOggLoc = ResourceLocation.fromNamespaceAndPath(
                "myaddon", "scripts/event_emitters/battleaxe/whoosh.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc -> expectedOggLoc.equals(loc) ? fakeOgg : null;
        ResourceHelper.registerFallbackByteResolver(resolver);
        try {
            String source = """
                    event_emitter {
                        setup {
                            id = "myaddon:sound_test_emitter"
                        }
                        events {
                            onSoundTestPost {
                                playSound {
                                    sound = "whoosh.ogg"
                                    pitch = 1.1
                                    volume = 0.9
                                }
                            }
                        }
                    }
                    """;

            String fileLoc = "myaddon:scripts/event_emitters/battleaxe/emitter.hns";
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, fileLoc);
            EventEmitterDefinition emitter = HnsObjectSchema.of(EventEmitterDefinition.class).fromParsedScript(parsed);

            Assertions.assertNotNull(emitter);
            var block = emitter.getEventBlock("onSoundTestPost");
            Assertions.assertNotNull(block);
            Assertions.assertEquals(1, block.getStatements().size());
            var actionStmt = Assertions.assertInstanceOf(ScriptStatement.ActionStatement.class, block.getStatements().get(0));
            var params = actionStmt.evaluateParams(new ScriptExecutionContext(null, null, null, null));
            Assertions.assertEquals(
                    "myaddon:scripts/event_emitters/battleaxe/whoosh",
                    params.getString("sound", "")
            );
            Assertions.assertArrayEquals(fakeOgg, AssetLoader.INSTANCE.getSound(
                    ResourceLocation.fromNamespaceAndPath("myaddon", "scripts/event_emitters/battleaxe/whoosh")
            ));
        } finally {
            ResourceHelper.unregisterFallbackByteResolver(resolver);
        }
    }
}
