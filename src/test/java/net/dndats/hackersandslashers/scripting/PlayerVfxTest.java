package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.client.assets.AssetCache;
import net.dndats.hackersandslashers.client.assets.VirtualPackResources;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModel;
import net.dndats.hackersandslashers.client.effects.vfx.model.BedrockGeoModelParser;
import net.dndats.hackersandslashers.client.effects.vfx.model.PlayerBoneAnchor;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.utils.helper.HnsParserHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PlayerVfxTest {

    @BeforeEach
    public void setup() {
        AssetCache.INSTANCE.clear();
    }

    @Test
    @DisplayName("Verify BedrockGeoModelParser extracts only target VFX bone from katana_ultimate_slash.geo.json")
    public void testParseKatanaUltimateSlashGeo() throws Exception {
        Path geoPath = Paths.get("src/main/resources/data/hackersandslashers/ultimates/katana_ultimate_slash.geo.json");
        Assertions.assertTrue(Files.exists(geoPath), "Expected katana_ultimate_slash.geo.json to exist on disk");

        byte[] bytes = Files.readAllBytes(geoPath);
        BedrockGeoModel model = BedrockGeoModelParser.parse(bytes, "katana_ultimate_slash", null);
        Assertions.assertNotNull(model, "Parser should load katana_ultimate_slash.geo.json");

        Assertions.assertEquals(PlayerBoneAnchor.ROOT, model.getAnchor());
        Assertions.assertFalse(model.getAnchor().inheritsPalBody(), "Root VFX should cancel PAL body transforms");
        Assertions.assertEquals("katana_ultimate_trail", model.getRootNode().name());
        Assertions.assertEquals(1, model.getRootNode().cubes().size(), "Should contain only the trail plane cube");
        Assertions.assertTrue(model.getRootNode().children().isEmpty());

        BedrockGeoModel.BedrockCube cube = model.getRootNode().cubes().get(0);
        // Zero-height horizontal plane has 2 non-zero faces (up & down)
        Assertions.assertEquals(2, cube.quads().size(), "Horizontal plane should emit top and bottom quads only");
        Assertions.assertFalse(model.getAnimatedParts().containsKey("right_arm"), "Template rig bones must be excluded");
        Assertions.assertFalse(model.getAnimatedParts().containsKey("head"), "Template rig head must be excluded");
    }

    @Test
    @DisplayName("Verify BedrockGeoModelParser inherits player rig bone and intermediate ancestor transforms")
    public void testParentPlayerBoneInheritanceAndIntermediatePivots() {
        String mockGeo = """
                {
                  "format_version": "1.12.0",
                  "minecraft:geometry": [
                    {
                      "description": {
                        "identifier": "geometry.unknown",
                        "texture_width": 64,
                        "texture_height": 64
                      },
                      "bones": [
                        {
                          "name": "right_arm",
                          "pivot": [-5, 22, 0],
                          "cubes": [
                            {"origin": [-7, 12, -2], "size": [4, 12, 4], "uv": [40, 16]}
                          ]
                        },
                        {
                          "name": "custom_pivot",
                          "parent": "right_arm",
                          "pivot": [-6, 15, 0],
                          "rotation": [0, 45, 0]
                        },
                        {
                          "name": "cubo_exemplo",
                          "parent": "custom_pivot",
                          "pivot": [0, 21, -13],
                          "cubes": [
                            {"origin": [-1, 20, -14], "size": [2, 2, 2], "uv": [0, 0]}
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;

        BedrockGeoModel model = BedrockGeoModelParser.parse(mockGeo, "cubo_exemplo", null);
        Assertions.assertNotNull(model);
        Assertions.assertEquals(PlayerBoneAnchor.RIGHT_ARM, model.getAnchor());

        // Intermediate custom_pivot carries transform without rendering right_arm dummy cube
        BedrockGeoModel.BedrockBoneNode top = model.getRootNode();
        Assertions.assertEquals("custom_pivot", top.name());
        Assertions.assertTrue(top.cubes().isEmpty(), "Parent group without cubes should not emit dummy geometry");
        Assertions.assertEquals(-1.0f, top.modelPart().x, 1.0e-4f);
        Assertions.assertEquals(7.0f, top.modelPart().y, 1.0e-4f);
        Assertions.assertEquals(45.0f * (float) (Math.PI / 180.0), top.modelPart().yRot, 1.0e-4f);

        Assertions.assertEquals(1, top.children().size());
        BedrockGeoModel.BedrockBoneNode vfxNode = top.children().get(0);
        Assertions.assertEquals("cubo_exemplo", vfxNode.name());
        Assertions.assertEquals(1, vfxNode.cubes().size());
        Assertions.assertEquals(6, vfxNode.cubes().get(0).quads().size());
    }

    @Test
    @DisplayName("Verify Bedrock assets are skipped as scripts and served by AssetCache and VirtualPackResources")
    public void testBedrockAssetDetectionAndVirtualServing() throws Exception {
        Assertions.assertTrue(HnsParserHelper.isBedrockAssetFile("ultimates/katana_ultimate_slash.geo.json"));
        Assertions.assertTrue(HnsParserHelper.isBedrockAssetFile("ultimates/katana_ultimate_slash.animation.json"));
        Assertions.assertFalse(HnsParserHelper.isBedrockAssetFile("ultimates/katana_ultimate.json"));

        ResourceLocation geoLoc = ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate_slash.geo.json");
        byte[] sample = "{\"format_version\":\"1.12.0\"}".getBytes(StandardCharsets.UTF_8);
        AssetCache.INSTANCE.populate(Map.of(), Map.of(), Map.of(geoLoc, sample));

        VirtualPackResources pack = new VirtualPackResources(new PackLocationInfo(
                "hns_virtual", Component.literal("HnS Virtual"),
                net.minecraft.server.packs.repository.PackSource.BUILT_IN, Optional.empty()
        ));
        IoSupplier<InputStream> supplier = pack.getResource(PackType.CLIENT_RESOURCES, geoLoc);
        Assertions.assertNotNull(supplier, "VirtualPackResources should serve .geo.json resources from AssetCache");
        try (InputStream is = supplier.get()) {
            Assertions.assertArrayEquals(sample, is.readAllBytes());
        }
    }

    @Test
    @DisplayName("Verify katana_ultimate.hns parses cleanly with attachPlayerVfx action")
    public void testKatanaUltimateScriptParsesWithAttachPlayerVfx() throws Exception {
        Path hnsPath = Paths.get("src/main/resources/data/hackersandslashers/ultimates/katana_ultimate.hns");
        String content = Files.readString(hnsPath, StandardCharsets.UTF_8);

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(content, "katana_ultimate.hns");
        Assertions.assertEquals("ultimate", parsed.rootType());

        ScriptEventBlock onAbilityCast = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(onAbilityCast);

        ScriptStatement.AfterTicksStatement afterTicks = onAbilityCast.getStatements().stream()
                .filter(ScriptStatement.AfterTicksStatement.class::isInstance)
                .map(ScriptStatement.AfterTicksStatement.class::cast)
                .findFirst()
                .orElse(null);
        Assertions.assertNotNull(afterTicks);

        boolean hasAttachPlayerVfx = afterTicks.statements().stream()
                .filter(ScriptStatement.ActionStatement.class::isInstance)
                .map(ScriptStatement.ActionStatement.class::cast)
                .anyMatch(s -> "attachPlayerVfx".equals(s.actionName())
                        && s.parameters().containsKey("model"));
        Assertions.assertTrue(hasAttachPlayerVfx, "katana_ultimate.hns afterTicks must schedule attachPlayerVfx");
    }

    @Test
    @DisplayName("Verify PAL body vs torso anchor distinction and datapack texture lookup")
    public void testPalBodyVsTorsoAnchorAndTextureLookup() {
        Assertions.assertFalse(PlayerBoneAnchor.ROOT.inheritsPalBody());
        Assertions.assertTrue(PlayerBoneAnchor.BODY.inheritsPalBody());
        Assertions.assertTrue(PlayerBoneAnchor.TORSO.inheritsPalBody());
        Assertions.assertEquals(PlayerBoneAnchor.BODY, PlayerBoneAnchor.fromBoneName("body"));
        Assertions.assertEquals(PlayerBoneAnchor.TORSO, PlayerBoneAnchor.fromBoneName("torso"));

        // Verify AssetCache resolves datapack-relative PNG path matching AssetLoader's canonical key
        ResourceLocation storedKey = ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate_slash");
        byte[] pngBytes = new byte[]{1, 2, 3, 4};
        AssetCache.INSTANCE.populate(Map.of(), Map.of(storedKey, pngBytes));

        ResourceLocation queryWithExt = ResourceLocation.parse("hackersandslashers:ultimates/katana_ultimate_slash.png");
        Assertions.assertArrayEquals(pngBytes, AssetCache.INSTANCE.getTexture(queryWithExt));
    }
}

