package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.client.assets.AssetCache;
import net.dndats.hackersandslashers.client.assets.VirtualPackResources;
import net.dndats.hackersandslashers.scripting.loaders.AssetLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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
}
