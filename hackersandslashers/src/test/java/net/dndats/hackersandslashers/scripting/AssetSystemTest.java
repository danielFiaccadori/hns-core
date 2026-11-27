package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hnscript.client.assets.AssetCache;
import net.dndats.hnscript.client.assets.VirtualPackResources;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hnscript.scripting.loaders.HnsScriptReloadListener;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class AssetSystemTest {

    @BeforeEach
    public void setup() {
        AssetCache.INSTANCE.clear();
    }

    @Test
    @DisplayName("Verify that decodeBase64Safe handles raw base64, data URI prefixes, and formatted whitespace")
    public void testBase64SafeDecoding() {
        String testText = "OggS_Audio_Bytes_Test";
        String rawBase64 = Base64.getEncoder().encodeToString(testText.getBytes(StandardCharsets.UTF_8));

        // 1. Raw Base64
        byte[] decoded1 = AssetLoader.decodeBase64Safe(rawBase64);
        Assertions.assertEquals(testText, new String(decoded1, StandardCharsets.UTF_8));

        // 2. Data URI prefix
        String dataUri = "data:audio/ogg;base64," + rawBase64;
        byte[] decoded2 = AssetLoader.decodeBase64Safe(dataUri);
        Assertions.assertEquals(testText, new String(decoded2, StandardCharsets.UTF_8));

        // 3. Newlines and whitespace
        String formatted = "\n  " + rawBase64 + "  \r\n";
        byte[] decoded3 = AssetLoader.decodeBase64Safe(formatted);
        Assertions.assertEquals(testText, new String(decoded3, StandardCharsets.UTF_8));

        // 4. Null and empty
        Assertions.assertEquals(0, AssetLoader.decodeBase64Safe(null).length);
        Assertions.assertEquals(0, AssetLoader.decodeBase64Safe("").length);
    }

    @Test
    @DisplayName("Verify that AssetCache stores sounds and generates synthetic sounds.json for OpenAL engine")
    public void testAssetCacheSoundStorageAndSyntheticSoundsJson() {
        ResourceLocation soundId = ResourceLocation.parse("fannamod:ultimate_cast");
        byte[] mockOggBytes = "MOCK_OGG_STREAM".getBytes(StandardCharsets.UTF_8);

        AssetCache.INSTANCE.putSound(soundId, mockOggBytes);

        // Direct and relative path lookups
        Assertions.assertArrayEquals(mockOggBytes, AssetCache.INSTANCE.getSound(soundId));
        Assertions.assertArrayEquals(mockOggBytes, AssetCache.INSTANCE.getSound(ResourceLocation.parse("fannamod:sounds/ultimate_cast.ogg")));
        Assertions.assertTrue(AssetCache.INSTANCE.hasSound(soundId));

        // Generate synthetic sounds.json
        byte[] jsonBytes = AssetCache.INSTANCE.getSyntheticSoundsJson("fannamod");
        Assertions.assertNotNull(jsonBytes, "sounds.json should not be null for registered namespace");

        String jsonString = new String(jsonBytes, StandardCharsets.UTF_8);
        JsonObject parsedJson = JsonParser.parseString(jsonString).getAsJsonObject();
        Assertions.assertTrue(parsedJson.has("ultimate_cast"));

        JsonObject def = parsedJson.getAsJsonObject("ultimate_cast");
        Assertions.assertTrue(def.has("sounds"));
        Assertions.assertEquals("fannamod:sounds/ultimate_cast", def.getAsJsonArray("sounds").get(0).getAsString());
    }

    @Test
    @DisplayName("Verify that AssetCache stores and resolves texture bytes")
    public void testAssetCacheTextureStorage() {
        ResourceLocation texId = ResourceLocation.parse("fannamod:vfx_slash");
        byte[] mockPngBytes = "MOCK_PNG_DATA".getBytes(StandardCharsets.UTF_8);

        AssetCache.INSTANCE.putTexture(texId, mockPngBytes);

        // Direct and relative path lookups
        Assertions.assertArrayEquals(mockPngBytes, AssetCache.INSTANCE.getTexture(texId));
        Assertions.assertArrayEquals(mockPngBytes, AssetCache.INSTANCE.getTexture(ResourceLocation.parse("fannamod:textures/vfx_slash.png")));
        Assertions.assertTrue(AssetCache.INSTANCE.hasTexture(texId));
    }

    @Test
    @DisplayName("Verify that VirtualPackResources intercepts sounds.json, .ogg, and .png streams")
    public void testVirtualPackResourcesResolution() throws Exception {
        ResourceLocation soundId = ResourceLocation.parse("custommod:cast_sound");
        byte[] mockOgg = "OGG_DATA".getBytes(StandardCharsets.UTF_8);
        AssetCache.INSTANCE.putSound(soundId, mockOgg);

        ResourceLocation texId = ResourceLocation.parse("custommod:ring_fx");
        byte[] mockPng = "PNG_DATA".getBytes(StandardCharsets.UTF_8);
        AssetCache.INSTANCE.putTexture(texId, mockPng);

        PackLocationInfo info = new PackLocationInfo("test_pack", Component.literal("Test"), PackSource.BUILT_IN, Optional.empty());
        VirtualPackResources pack = new VirtualPackResources(info);

        // 1. Request synthetic sounds.json
        IoSupplier<InputStream> soundsJsonSupplier = pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.parse("custommod:sounds.json"));
        Assertions.assertNotNull(soundsJsonSupplier);
        try (InputStream stream = soundsJsonSupplier.get()) {
            String content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            Assertions.assertTrue(content.contains("cast_sound"));
        }

        // 2. Request sound stream
        IoSupplier<InputStream> soundStreamSupplier = pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.parse("custommod:sounds/cast_sound.ogg"));
        Assertions.assertNotNull(soundStreamSupplier);
        try (InputStream stream = soundStreamSupplier.get()) {
            Assertions.assertArrayEquals(mockOgg, stream.readAllBytes());
        }

        // 3. Request texture stream
        IoSupplier<InputStream> texStreamSupplier = pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.parse("custommod:textures/ring_fx.png"));
        Assertions.assertNotNull(texStreamSupplier);
        try (InputStream stream = texStreamSupplier.get()) {
            Assertions.assertArrayEquals(mockPng, stream.readAllBytes());
        }

        // 4. Unknown resource should safely return null
        Assertions.assertNull(pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.parse("custommod:sounds/unknown.ogg")));

        // 5. Server data pack type should safely return null
        Assertions.assertNull(pack.getResource(PackType.SERVER_DATA, ResourceLocation.parse("custommod:sounds/cast_sound.ogg")));

        // 6. Namespaces
        Set<String> namespaces = pack.getNamespaces(PackType.CLIENT_RESOURCES);
        Assertions.assertTrue(namespaces.contains("custommod"));
    }

    @Test
    @DisplayName("Verify that AssetLoader registers and caches sound and texture assets on server")
    public void testAssetLoaderRegistration() {
        AssetLoader loader = AssetLoader.INSTANCE;
        ResourceLocation soundId = ResourceLocation.parse("test:loader_sound");
        byte[] soundBytes = new byte[]{1, 2, 3};

        loader.registerSound(soundId, soundBytes);
        Assertions.assertArrayEquals(soundBytes, loader.getSound(soundId));

        ResourceLocation texId = ResourceLocation.parse("test:loader_tex");
        byte[] texBytes = new byte[]{4, 5, 6};

        loader.registerTexture(texId, texBytes);
        Assertions.assertArrayEquals(texBytes, loader.getTexture(texId));
    }

    @Test
    @DisplayName("Verify that .ogg sounds placed in arbitrary datapack subfolders are discovered and resolvable")
    public void testArbitraryFolderSoundDiscoveryAndResolution() throws Exception {
        byte[] katanaOgg = "KATANA_OGG_BYTES".getBytes(StandardCharsets.UTF_8);
        ResourceLocation datapackAudioFile = ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate.ogg");

        PackLocationInfo info = new PackLocationInfo("mock_pack", Component.literal("Mock"), PackSource.BUILT_IN, Optional.empty());
        VirtualPackResources mockSource = new VirtualPackResources(info);
        Resource mockResource = new Resource(mockSource, () -> new ByteArrayInputStream(katanaOgg));

        ResourceManager stubManager = new ResourceManager() {
            @Override
            public Set<String> getNamespaces() {
                return Set.of("hackersandslashers");
            }

            @Override
            public List<Resource> getResourceStack(ResourceLocation location) {
                return Collections.emptyList();
            }

            @Override
            public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) {
                if ("ultimates".equals(path) && filter.test(datapackAudioFile)) {
                    return Map.of(datapackAudioFile, mockResource);
                }
                return Collections.emptyMap();
            }

            @Override
            public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) {
                return Collections.emptyMap();
            }

            @Override
            public Stream<PackResources> listPacks() {
                return Stream.empty();
            }

            @Override
            public Optional<Resource> getResource(ResourceLocation location) {
                return Optional.empty();
            }
        };

        // 1. Scan via AssetLoader.prepare -> apply
        TestableAssetLoader testableLoader = new TestableAssetLoader();
        testableLoader.runReload(stubManager);

        Assertions.assertArrayEquals(katanaOgg, testableLoader.getSound(ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate")));
        Assertions.assertArrayEquals(katanaOgg, testableLoader.getSound(ResourceLocation.parse("hackersandslashers:katana_ultimate")));

        // 2. Populate client AssetCache and verify synthetic sounds.json + VirtualPackResources lookup
        AssetCache.INSTANCE.populate(testableLoader.getSoundAssets(), testableLoader.getTextureAssets());
        byte[] soundsJsonBytes = AssetCache.INSTANCE.getSyntheticSoundsJson("hackersandslashers");
        Assertions.assertNotNull(soundsJsonBytes);

        JsonObject json = JsonParser.parseString(new String(soundsJsonBytes, StandardCharsets.UTF_8)).getAsJsonObject();
        Assertions.assertTrue(json.has("katana_ultimate"));
        Assertions.assertTrue(json.has("ultimates/katana_ultimate"));
        Assertions.assertEquals(
                "hackersandslashers:sounds/ultimates/katana_ultimate",
                json.getAsJsonObject("katana_ultimate").getAsJsonArray("sounds").get(0).getAsString()
        );

        // 3. Verify nested Sound.SOUND_LISTER path resolution ("sounds/sounds/<path>.ogg")
        VirtualPackResources pack = new VirtualPackResources(info);
        Assertions.assertNotNull(pack.getResource(PackType.CLIENT_RESOURCES,
                ResourceLocation.parse("hackersandslashers:sounds/sounds/ultimates/katana_ultimate.ogg")));

        Map<ResourceLocation, Integer> listedPaths = new HashMap<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "sounds", (loc, sup) -> listedPaths.put(loc, 1));
        Assertions.assertTrue(listedPaths.containsKey(ResourceLocation.parse("hackersandslashers:sounds/ultimates/katana_ultimate.ogg")));
        Assertions.assertTrue(listedPaths.containsKey(ResourceLocation.parse("hackersandslashers:sounds/sounds/ultimates/katana_ultimate.ogg")));

        // 4. Verify ResourceHelper sound location path normalization
        Assertions.assertEquals(
                ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate"),
                ResourceHelper.resolveSoundLocation("data/hackersandslashers/ultimates/katana_ultimate.ogg")
        );
        Assertions.assertEquals(
                ResourceLocation.parse("hackersandslashers:katana_ultimate"),
                ResourceHelper.resolveSoundLocation("hackersandslashers:katana_ultimate")
        );
        Assertions.assertEquals(
                ResourceLocation.parse("minecraft:entity.player.attack.strong"),
                ResourceHelper.resolveSoundLocation("entity.player.attack.strong")
        );
    }

    @Test
    @DisplayName("Verify real PathPackResources & MultiPackResourceManager discover katana_ultimate assets and arbitrary subfolders without Invalid path errors")
    public void testRealPathPackResourcesDiscovery(@TempDir Path tempPackRoot) throws Exception {
        byte[] customFx = "CUSTOM_FX_OGG".getBytes(StandardCharsets.UTF_8);
        byte[] rootBeep = "ROOT_BEEP_OGG".getBytes(StandardCharsets.UTF_8);

        Path customFolderFile = tempPackRoot.resolve("data/customns/arbitrary_fx/boom.ogg");
        Files.createDirectories(customFolderFile.getParent());
        Files.write(customFolderFile, customFx);

        Path rootFile = tempPackRoot.resolve("data/customns/root_beep.ogg");
        Files.write(rootFile, rootBeep);

        PackLocationInfo modInfo = new PackLocationInfo("mod_resources", Component.literal("Mod"), PackSource.BUILT_IN, Optional.empty());
        PackLocationInfo tempInfo = new PackLocationInfo("temp_datapack", Component.literal("Temp"), PackSource.WORLD, Optional.empty());

        try (PathPackResources modPack = new PathPackResources(modInfo, Paths.get("src/main/resources"));
             PathPackResources tempPack = new PathPackResources(tempInfo, tempPackRoot);
             MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(modPack, tempPack))) {

            TestableAssetLoader testableLoader = new TestableAssetLoader();
            testableLoader.runReload(resourceManager);

            // Real mod asset in data/hackersandslashers/scripts/ultimates/katana/
            Assertions.assertNotNull(testableLoader.getSound(ResourceLocation.parse("hackersandslashers:scripts/ultimates/katana/katana_ultimate")));
            Assertions.assertNotNull(testableLoader.getSound(ResourceLocation.parse("hackersandslashers:katana_ultimate")));
            Assertions.assertNotNull(testableLoader.getTexture(ResourceLocation.parse("hackersandslashers:scripts/ultimates/katana/katana_ultimate")));

            // Arbitrary non-standard subfolder & datapack root file
            Assertions.assertArrayEquals(customFx, testableLoader.getSound(ResourceLocation.parse("customns:arbitrary_fx/boom")));
            Assertions.assertArrayEquals(customFx, testableLoader.getSound(ResourceLocation.parse("customns:boom")));
            Assertions.assertArrayEquals(rootBeep, testableLoader.getSound(ResourceLocation.parse("customns:root_beep")));
        }
    }

    @Test
    @DisplayName("Verify VirtualPackResources.listResources filters strictly by directory prefix during atlas/sound scans")
    public void testVirtualPackResourcesDirectoryFilteringPreventsAtlasSliceCrash() {
        AssetCache.INSTANCE.populate(
                Map.of(ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate"), new byte[]{1}),
                Map.of(
                        ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate"), new byte[]{2},
                        ResourceLocation.parse("hackersandslashers:entity/chest/custom_chest"), new byte[]{3}
                )
        );

        PackLocationInfo info = new PackLocationInfo("vpack", Component.literal("VPack"), PackSource.BUILT_IN, Optional.empty());
        VirtualPackResources pack = new VirtualPackResources(info);

        // Vanilla armor trim palette query must NEVER receive textures/ultimates/* (previously caused StringIndexOutOfBoundsException in FileToIdConverter)
        Set<ResourceLocation> trimResults = new HashSet<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "textures/trims/color_palettes",
                (loc, supplier) -> trimResults.add(loc));
        Assertions.assertTrue(trimResults.isEmpty(), "Foreign atlas directory must not receive unrelated virtual textures");

        // Vanilla chest entity atlas query must only receive textures/entity/chest/*, never textures/ultimates/*
        Set<ResourceLocation> chestResults = new HashSet<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "textures/entity/chest",
                (loc, supplier) -> chestResults.add(loc));
        Assertions.assertEquals(Set.of(ResourceLocation.parse("hackersandslashers:textures/entity/chest/custom_chest.png")), chestResults);

        // FileToIdConverter sanity check: slicing every returned entry must succeed without StringIndexOutOfBoundsException
        FileToIdConverter trimLister = new FileToIdConverter("textures/trims/color_palettes", ".png");
        for (ResourceLocation loc : trimResults) {
            Assertions.assertDoesNotThrow(() -> trimLister.fileToId(loc));
        }

        // Exact texture subfolder query and broad textures query work as expected
        Set<ResourceLocation> ultimatesTex = new HashSet<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "textures/ultimates",
                (loc, supplier) -> ultimatesTex.add(loc));
        Assertions.assertEquals(Set.of(ResourceLocation.parse("hackersandslashers:textures/ultimates/katana_ultimate.png")), ultimatesTex);

        // Sound directory filtering
        Set<ResourceLocation> soundsAll = new HashSet<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "sounds",
                (loc, supplier) -> soundsAll.add(loc));
        Assertions.assertTrue(soundsAll.contains(ResourceLocation.parse("hackersandslashers:sounds/ultimates/katana_ultimate.ogg")));

        Set<ResourceLocation> soundsAmbient = new HashSet<>();
        pack.listResources(PackType.CLIENT_RESOURCES, "hackersandslashers", "sounds/ambient",
                (loc, supplier) -> soundsAmbient.add(loc));
        Assertions.assertTrue(soundsAmbient.isEmpty());
    }

    @Test
    @DisplayName("Verify FightStyleLoader concurrent map reconciliation does not throw ConcurrentModificationException during reload")
    public void testConcurrentReloadSafetyDuringMapIteration() throws Exception {
        FightStyleLoader loader = FightStyleLoader.INSTANCE;
        ResourceLocation idA = ResourceLocation.parse("test:style_a");
        ResourceLocation idB = ResourceLocation.parse("test:style_b");
        FightStyle styleA = new FightStyle();
        styleA.setId(idA);
        FightStyle styleB = new FightStyle();
        styleB.setId(idB);

        HnsScriptReloadListener.replaceMapContents(loader.fightStyles, Map.of(idA, styleA, idB, styleB));

        CountDownLatch started = new CountDownLatch(1);
        AtomicReference<Throwable> readerError = new AtomicReference<>();

        Thread readerThread = new Thread(() -> {
            started.countDown();
            for (int i = 0; i < 2000; i++) {
                try {
                    for (FightStyle s : loader.fightStyles.values()) {
                        Assertions.assertNotNull(s.getId());
                    }
                } catch (Throwable t) {
                    readerError.set(t);
                    break;
                }
            }
        }, "test-render-reader");
        readerThread.start();
        Assertions.assertTrue(started.await(2, TimeUnit.SECONDS));

        for (int i = 0; i < 300; i++) {
            Map<ResourceLocation, FightStyle> next = new HashMap<>();
            next.put(idA, styleA);
            if ((i & 1) == 0) {
                next.put(idB, styleB);
            }
            HnsScriptReloadListener.replaceMapContents(loader.fightStyles, next);
        }

        readerThread.join(5000);
        Assertions.assertNull(readerError.get(), "Concurrent iteration + reload must never throw ConcurrentModificationException");
        HnsScriptReloadListener.replaceMapContents(loader.fightStyles, Map.of());
    }

    @Test
    @DisplayName("Verify ResourceHelper.readBytes resolves built-in ultimate icons and synced AssetCache overrides")
    public void testUltimateIconResolutionAndAssetCacheFallback() {
        ResourceLocation greatswordIcon = ResourceHelper.resolvePath(
                null, "data/hackersandslashers/scripts/ultimates/greatsword/greatsword_ultimate_icon.png");
        ResourceLocation katanaIcon = ResourceHelper.resolvePath(
                null, "data/hackersandslashers/scripts/ultimates/katana/katana_ultimate.png");

        Assertions.assertNotNull(greatswordIcon);
        Assertions.assertNotNull(katanaIcon);

        byte[] greatswordBytes = ResourceHelper.readBytes(null, greatswordIcon);
        byte[] katanaBytes = ResourceHelper.readBytes(null, katanaIcon);
        Assertions.assertNotNull(greatswordBytes, "Built-in greatsword ultimate icon bytes must be readable from ResourceHelper");
        Assertions.assertNotNull(katanaBytes, "Built-in katana ultimate icon bytes must be readable from ResourceHelper");
        Assertions.assertTrue(greatswordBytes.length > 8 && katanaBytes.length > 8);

        byte[] overridePng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 1, 2, 3, 4};
        ResourceLocation canonicalTexId = ResourceLocation.parse("hackersandslashers:scripts/ultimates/greatsword/greatsword_ultimate_icon");
        AssetCache.INSTANCE.populate(Map.of(), Map.of(canonicalTexId, overridePng), Map.of());

        Function<ResourceLocation, byte[]> cacheResolver = AssetCache.INSTANCE::resolveBytes;
        ResourceHelper.registerFallbackByteResolver(cacheResolver);
        try {
            byte[] resolved = ResourceHelper.readBytes(null, greatswordIcon);
            Assertions.assertArrayEquals(overridePng, resolved,
                    "Synced AssetCache datapack override must resolve through ResourceHelper.readBytes");
        } finally {
            ResourceHelper.unregisterFallbackByteResolver(cacheResolver);
        }
    }

    private static class TestableAssetLoader extends AssetLoader {
        void runReload(ResourceManager resourceManager) {
            PreparedAssets prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }
}
