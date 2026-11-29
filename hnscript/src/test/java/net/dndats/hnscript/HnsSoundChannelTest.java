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
    @DisplayName("HnsSoundHelper converts Base64 .ogg and script-relative .ogg files into AssetLoader sound IDs")
    public void testBase64AndRelativeSoundConversion() {
        byte[] fakeOgg = sampleOggBytes();
        String rawBase64 = Base64.getEncoder().encodeToString(fakeOgg);
        String dataUri = "data:audio/ogg;base64," + rawBase64;

        Assertions.assertTrue(HnsSoundHelper.isBase64Sound(rawBase64));
        Assertions.assertTrue(HnsSoundHelper.isBase64Sound(dataUri));
        Assertions.assertFalse(HnsSoundHelper.isBase64Sound("minecraft:entity.player.attack.sweep"));
        Assertions.assertFalse(HnsSoundHelper.isBase64Sound("heavy_swing.ogg"));

        ResourceLocation scriptSource = ResourceLocation.fromNamespaceAndPath(
                "custompack", "scripts/fightstyles/battleaxe/battleaxe.hns"
        );

        ResourceLocation inlineId1 = HnsSoundHelper.resolveAndRegisterSound(rawBase64, scriptSource, null);
        ResourceLocation inlineId2 = HnsSoundHelper.resolveAndRegisterSound(dataUri, scriptSource, null);
        Assertions.assertNotNull(inlineId1);
        Assertions.assertEquals(inlineId1, inlineId2);
        Assertions.assertEquals("custompack", inlineId1.getNamespace());
        Assertions.assertTrue(inlineId1.getPath().startsWith("inline_sound_"));
        Assertions.assertArrayEquals(fakeOgg, AssetLoader.INSTANCE.getSound(inlineId1));

        ResourceLocation expectedOggLoc = ResourceLocation.fromNamespaceAndPath(
                "custompack", "scripts/fightstyles/battleaxe/custom_swing.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc -> expectedOggLoc.equals(loc) ? fakeOgg : null;
        ResourceHelper.registerFallbackByteResolver(resolver);
        try {
            ResourceLocation resolvedFromOgg = HnsSoundHelper.resolveAndRegisterSound("custom_swing.ogg", scriptSource, null);
            ResourceLocation resolvedWithoutExt = HnsSoundHelper.resolveAndRegisterSound("./custom_swing", scriptSource, null);
            Assertions.assertEquals(
                    ResourceLocation.fromNamespaceAndPath("custompack", "scripts/fightstyles/battleaxe/custom_swing"),
                    resolvedFromOgg
            );
            Assertions.assertEquals(resolvedFromOgg, resolvedWithoutExt);
            Assertions.assertArrayEquals(fakeOgg, AssetLoader.INSTANCE.getSound(resolvedFromOgg));

            String roundTrippedBase64 = HnsSoundHelper.readSoundAsBase64(null, scriptSource, "custom_swing.ogg");
            Assertions.assertEquals(rawBase64, roundTrippedBase64);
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
