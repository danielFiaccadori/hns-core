package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.scripting.components.AbilityActivationComponent;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Tests covering Phase B unified {@code ability} architecture:
 * removal of legacy ability/ultimate split, {@link AbilityType} polymorphism,
 * {@link AbilityActivationComponent} composable {@code cost} blocks, {@code param var} inside ultimates,
 * and unified {@link AbilityLoader} discovery across {@code abilities/} and {@code ultimates/}.
 */
public class PhaseBAbilityUnificationTest {

    @Test
    @DisplayName("Legacy ultimate/basic_ability/passive_ability root keywords are rejected after unified ability migration")
    public void testLegacyAbilityRootTypesRemoved() {
        for (String legacyType : List.of("ultimate", "basic_ability", "passive_ability")) {
            String script = legacyType + " { setup { id = \"test:legacy\" } }";
            Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                    () -> HnsExtensionParser.parseScript(script, legacyType + ".hns"));
        }
    }

    @Test
    @DisplayName("Unified ability supports hybrid cost blocks and param var on ULTIMATE and ACTIVE types")
    public void testUnifiedCostAndParamVarOnHybridAndUltimateAbilities() throws Exception {
        String hybridActive = """
                ability {
                    setup {
                        id = "testpack:style_dash"
                        type = "ACTIVE"
                        icon = "testpack:textures/gui/style_dash.png"
                        keybind = "ability_1"
                        duration = 15
                    }
                    cost {
                        stylePoints = 20
                        consumeAllStyle = false
                        energy = 12.5
                        cooldown = 60
                    }
                }
                """;
        ParsedHnsScript parsedActive = HnsExtensionParser.parseScript(hybridActive, "style_dash.hns");
        Ability active = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedActive);
        Assertions.assertNotNull(active);
        Assertions.assertEquals(AbilityType.ACTIVE, active.getType());
        Assertions.assertEquals(Ability.AbilityHudFrame.ABILITY, active.getHudFrame());
        Assertions.assertEquals(20, active.getRequiredStylePoints());
        Assertions.assertFalse(active.isConsumeAllStyle());
        Assertions.assertEquals(12.5, active.getEnergyCost(), 0.001);
        Assertions.assertEquals(60, active.getCooldownTicks());
        Assertions.assertTrue(active.hasComponent(AbilityActivationComponent.class));

        String paramUltimate = """
                ability {
                    setup {
                        id = "testpack:param_ult"
                        type = "ULTIMATE"
                        icon = "testpack:textures/gui/param_ult.png"
                        duration = 80
                        param var maxBonusDamage = 80.0
                    }
                    cost {
                        stylePoints = 90
                        consumeAllStyle = true
                        freezeEnergyDecay = true
                    }
                }
                """;
        ParsedHnsScript parsedUlt = HnsExtensionParser.parseScript(paramUltimate, "param_ult.hns");
        Ability ult = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedUlt);
        Assertions.assertNotNull(ult);
        Assertions.assertTrue(ult.isUltimate());
        Assertions.assertEquals(Ability.AbilityHudFrame.ULTIMATE, ult.getHudFrame());
        Assertions.assertEquals("ultimate", ult.getKeybind());
        Assertions.assertEquals(90, ult.getRequiredStylePoints());
        Assertions.assertTrue(ult.isConsumeAllStyle());
        Assertions.assertTrue(ult.isFreezeEnergyDecay());
        Assertions.assertEquals(80.0, ((Number) ult.getDeclaredParameters().get("maxBonusDamage")).doubleValue(), 0.001);
    }

    @Test
    @DisplayName("AbilityType inference handles omitted type cleanly from cost/cooldown/events")
    public void testAbilityTypeInferenceWhenOmitted() throws Exception {
        Ability inferredPassive = HnsObjectSchema.of(Ability.class).fromParsedScript(HnsExtensionParser.parseScript("""
                ability { setup { id = "test:inferred_passive" } }
                """, "inferred_passive.hns"));
        Assertions.assertTrue(inferredPassive.isPassive());

        Ability inferredActive = HnsObjectSchema.of(Ability.class).fromParsedScript(HnsExtensionParser.parseScript("""
                ability { setup { id = "test:inferred_active" cooldown = 25 } }
                """, "inferred_active.hns"));
        Assertions.assertTrue(inferredActive.isActive());
        Assertions.assertEquals(25, inferredActive.getCooldownTicks());

        Ability inferredUlt = HnsObjectSchema.of(Ability.class).fromParsedScript(HnsExtensionParser.parseScript("""
                ability {
                    setup { id = "test:inferred_ult" duration = 40 }
                    cost { stylePoints = 100 }
                }
                """, "inferred_ult.hns"));
        Assertions.assertTrue(inferredUlt.isUltimate());
        Assertions.assertEquals("ultimate", inferredUlt.getKeybind());
    }

    @Test
    @DisplayName("Unified AbilityLoader discovers PASSIVE, ACTIVE, and ULTIMATE across abilities/ and ultimates/ directories")
    public void testUnifiedLoaderDiscoversAbilitiesAndUltimates(@TempDir Path tempPackRoot) throws Exception {
        Path passivePath = tempPackRoot.resolve("data/custompack/scripts/abilities/keen_edge.hns");
        Files.createDirectories(passivePath.getParent());
        Files.writeString(passivePath, """
                ability {
                    setup { id = "custompack:keen_edge" type = "PASSIVE" }
                }
                """, StandardCharsets.UTF_8);

        Path ultPath = tempPackRoot.resolve("data/custompack/scripts/ultimates/katana/tempest_cut.hns");
        Files.createDirectories(ultPath.getParent());
        Files.writeString(ultPath, """
                ability {
                    setup {
                        id = "custompack:tempest_cut"
                        type = "ULTIMATE"
                        icon = "custompack:textures/gui/tempest.png"
                        duration = 50
                    }
                    cost { stylePoints = 100 }
                }
                """, StandardCharsets.UTF_8);

        TestableUnifiedAbilityLoader loader = new TestableUnifiedAbilityLoader();
        PackLocationInfo packInfo = new PackLocationInfo("temp_pack", Component.literal("Temp"), PackSource.WORLD, Optional.empty());
        try (PathPackResources pack = new PathPackResources(packInfo, tempPackRoot);
             MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack))) {
            loader.runReload(resourceManager);
        }

        Ability passive = loader.getAbility("custompack:keen_edge");
        Ability ult = loader.getAbility("custompack:tempest_cut");
        Assertions.assertNotNull(passive);
        Assertions.assertTrue(passive.isPassive());
        Assertions.assertNotNull(ult);
        Assertions.assertTrue(ult.isUltimate());
        Assertions.assertTrue(loader.getAbilitiesByType(AbilityType.ULTIMATE).contains(ult));
    }

    private static final class TestableUnifiedAbilityLoader extends AbilityLoader {
        void runReload(ResourceManager resourceManager) {
            Map<ResourceLocation, JsonElement> prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }
}

