package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.client.assets.AssetCache;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TrailDataTextureResolutionTest {

    @BeforeAll
    static void bootstrap() {
        HnsBootstrapManager.ensureBootstrapped();
    }

    @AfterEach
    void cleanupAssetCache() {
        AssetCache.INSTANCE.populate(Map.of(), Map.of(), Map.of());
    }

    @Test
    @DisplayName("Trail textures inside /data scripts resolve via AssetCache dynamic registration")
    public void testDataScriptTrailTexturesResolveDynamically() {
        String sourceName = "data/hackersandslashers/scripts/ultimates/sword/trail_sword_ultimate.hns";
        String scriptText = """
                weapon_vfx {
                    setup {
                        layers = [
                            {
                                id = "base"
                                textures = [
                                    "sword_ultimate_trail.png"
                                ]
                            },
                            {
                                id = "shine"
                                textures = [
                                    "sword_ultimate_trail_upper.png"
                                ]
                            }
                        ]
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(scriptText, sourceName);
        TrailDefinition def = HnsObjectSchema.of(TrailDefinition.class)
                .fromParsedScript(parsed, ResourceLocation.parse("hackersandslashers:trail_sword_ultimate"));

        List<TrailLayer> layers = def.getLayers();
        Assertions.assertEquals(2, layers.size());

        ResourceLocation baseTex = layers.get(0).getTextures().get(0);
        ResourceLocation shineTex = layers.get(1).getTextures().get(0);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:scripts/ultimates/sword/sword_ultimate_trail.png"), baseTex);
        Assertions.assertEquals(ResourceLocation.parse("hackersandslashers:scripts/ultimates/sword/sword_ultimate_trail_upper.png"), shineTex);

        byte[] fakeBasePng = "base-png-bytes".getBytes(StandardCharsets.UTF_8);
        byte[] fakeShinePng = "shine-png-bytes".getBytes(StandardCharsets.UTF_8);
        AssetCache.INSTANCE.putTexture(ResourceLocation.parse("hackersandslashers:scripts/ultimates/sword/sword_ultimate_trail"), fakeBasePng);
        AssetCache.INSTANCE.putTexture(ResourceLocation.parse("hackersandslashers:scripts/ultimates/sword/sword_ultimate_trail_upper"), fakeShinePng);

        List<String> keysV1 = new ArrayList<>();
        ResourceLocation dynBase = ClientVfxRenderHelper.resolveTextureLocation(baseTex, null, (key, bytes) -> {
            keysV1.add(key);
            Assertions.assertArrayEquals(fakeBasePng, bytes);
            return ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "dynamic/test_base");
        });
        ResourceLocation dynShine = ClientVfxRenderHelper.resolveTextureLocation(shineTex, null, (key, bytes) -> {
            keysV1.add(key);
            Assertions.assertArrayEquals(fakeShinePng, bytes);
            return ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "dynamic/test_shine");
        });

        Assertions.assertEquals(ResourceLocation.parse("hnscript:dynamic/test_base"), dynBase);
        Assertions.assertEquals(ResourceLocation.parse("hnscript:dynamic/test_shine"), dynShine);

        // Already-registered dynamic texture locations pass through without re-registering
        List<String> passthroughCalls = new ArrayList<>();
        ResourceLocation unchanged = ClientVfxRenderHelper.resolveTextureLocation(dynBase, null, (key, bytes) -> {
            passthroughCalls.add(key);
            return key != null ? ResourceLocation.parse("hnscript:dynamic/unexpected") : null;
        });
        Assertions.assertEquals(dynBase, unchanged);
        Assertions.assertTrue(passthroughCalls.isEmpty());

        // Bumping generation produces a new dynamic registration key after reload or sync
        ClientVfxRenderHelper.bumpAssetSyncGeneration();
        List<String> keysV2 = new ArrayList<>();
        ClientVfxRenderHelper.resolveTextureLocation(baseTex, null, (key, bytes) -> {
            keysV2.add(key);
            return ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "dynamic/test_base_v2");
        });
        Assertions.assertNotEquals(keysV1.get(0), keysV2.get(0));
    }

    @Test
    @DisplayName("Trail textures in /data fall back to classpath /data bytes when AssetCache has not synced yet")
    public void testDataScriptTrailTexturesFallbackToClasspathData() {
        ResourceLocation swordTrailTex = ResourceLocation.parse(
                "hackersandslashers:scripts/ultimates/sword/sword_ultimate_trail.png"
        );
        List<byte[]> loadedBytes = new ArrayList<>();
        ResourceLocation dynLoc = ClientVfxRenderHelper.resolveTextureLocation(swordTrailTex, null, (key, bytes) -> {
            loadedBytes.add(bytes);
            return ResourceLocation.fromNamespaceAndPath(HnScriptMod.MODID, "dynamic/classpath_sword_trail");
        });

        Assertions.assertEquals(1, loadedBytes.size());
        Assertions.assertTrue(loadedBytes.get(0).length > 0);
        Assertions.assertEquals(ResourceLocation.parse("hnscript:dynamic/classpath_sword_trail"), dynLoc);
    }
}
