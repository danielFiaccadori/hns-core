package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.SoundEffectDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.loaders.AnnotatedScriptObjectLoader;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.registry.HnsObjectRegistry;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Verifies unified HnScript sound resolution across FightStyle steps (declarative swing/impact blocks,
 * shorthand string entries, Base64 .ogg payloads, and script-relative .ogg files).
 */
public class SoundChannelUnificationTest {

    @Test
    @DisplayName("FightStyle combo steps resolve script-relative and parent-relative .ogg sounds while ignoring inline Base64")
    public void testFightStyleSoundResolution() {
        HnsBootstrapManager.ensureBootstrapped();

        byte[] fakeOgg1 = new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x01, 0x02, 0x03, 0x04};
        byte[] fakeOgg2 = new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x0A, 0x0B, 0x0C, 0x0D};
        String base64Ogg2 = "data:audio/ogg;base64," + Base64.getEncoder().encodeToString(fakeOgg2);

        ResourceLocation expectedSwingOgg = ResourceLocation.fromNamespaceAndPath(
                "myweapon", "scripts/fightstyles/battleaxe/custom_axe_swing.ogg"
        );
        ResourceLocation expectedSharedOgg = ResourceLocation.fromNamespaceAndPath(
                "myweapon", "scripts/fightstyles/shared_impact.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc -> {
            if (expectedSwingOgg.equals(loc)) return fakeOgg1;
            if (expectedSharedOgg.equals(loc)) return fakeOgg2;
            return null;
        };
        ResourceHelper.registerFallbackByteResolver(resolver);
        try {
            String styleSource = """
                    fightstyle {
                        setup {
                            stances {
                                onIdle = "hackersandslashers:hns_axe_idle"
                            }
                            moveset {
                                onBasicAttack = [
                                    {
                                        attack = "hackersandslashers:hnsattack_axe_hit"
                                        hitType = "SLASH"
                                        weaponSounds {
                                            swing = [
                                                {
                                                    sound = "custom_axe_swing.ogg"
                                                    pitch = 0.95
                                                    volume = 1.15
                                                }
                                            ]
                                            impact = [
                                                "../shared_impact.ogg",
                                                "%s"
                                            ]
                                        }
                                    },
                                    {
                                        attack = "hackersandslashers:hnsattack_axe_hit"
                                        weaponSounds {
                                            swing = ["custom_axe_swing.ogg"]
                                        }
                                    }
                                ]
                            }
                        }
                    }
                    """.formatted(base64Ogg2);

            String filePath = "myweapon:scripts/fightstyles/battleaxe/battleaxe.hns";
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(styleSource, filePath);
            FightStyle style = HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsed);

            Assertions.assertNotNull(style);
            List<WeaponComboStep> steps = style.moveset.onBasicAttack;
            Assertions.assertEquals(2, steps.size());

            SoundLayer swing0 = steps.get(0).sounds.get("swing").get(0);
            Assertions.assertEquals("myweapon:scripts/fightstyles/battleaxe/custom_axe_swing", swing0.sound);
            Assertions.assertEquals(0.95f, swing0.pitch, 0.001f);
            Assertions.assertEquals(1.15f, swing0.volume, 0.001f);

            SoundLayer impact0 = steps.get(0).sounds.get("impact").get(0);
            Assertions.assertEquals("myweapon:scripts/fightstyles/shared_impact", impact0.sound);
            Assertions.assertArrayEquals(fakeOgg2, AssetLoader.INSTANCE.getSound(ResourceLocation.parse(impact0.sound)));

            SoundLayer rejectedBase64Impact = steps.get(0).sounds.get("impact").get(1);
            Assertions.assertFalse(rejectedBase64Impact.sound.startsWith("myweapon:inline_sound_"));

            SoundLayer swing1 = steps.get(1).sounds.get("swing").get(0);
            Assertions.assertEquals("myweapon:scripts/fightstyles/battleaxe/custom_axe_swing", swing1.sound);
        } finally {
            ResourceHelper.unregisterFallbackByteResolver(resolver);
        }
    }

    @Test
    @DisplayName("SoundEffectDefinition parses single/multi-layer .hns definitions, expands layers, and syncs multiplayer")
    public void testSoundEffectDefinitionLifecycleAndExpansion() {
        HnsBootstrapManager.ensureBootstrapped();

        AnnotatedScriptObjectLoader<SoundEffectDefinition> loader = HnsObjectRegistry.getLoader(SoundEffectDefinition.class);
        Assertions.assertNotNull(loader, "SoundEffectDefinition must be registered in HnsObjectRegistry");
        Assertions.assertEquals(ScriptEventCapability.CLIENT_SIDE, HnsObjectSchema.of(SoundEffectDefinition.class).getCapability());

        byte[] fakeOgg = new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x11, 0x22, 0x33, 0x44};
        ResourceLocation expectedWhooshOgg = ResourceLocation.fromNamespaceAndPath(
                "myweapon", "scripts/sound_effect/heavy_whoosh.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc -> expectedWhooshOgg.equals(loc) ? fakeOgg : null;
        ResourceHelper.registerFallbackByteResolver(resolver);
        loader.clear();
        try {
            String multiLayerSfx = """
                    sound_effect {
                        setup {
                            id = "myweapon:heavy_cleave_sfx"
                            volume = 0.8
                            pitch = 0.9
                            param var boost = 1.25
                            layers = [
                                { sound = "heavy_whoosh.ogg", volume = 0.75, pitch = 1.1 },
                                "minecraft:entity.iron_golem.attack"
                            ]
                        }
                    }
                    """;

            SoundEffectDefinition registered = loader.registerFromHnsSource(
                    multiLayerSfx,
                    ResourceLocation.fromNamespaceAndPath("myweapon", "scripts/sound_effect/heavy_cleave_sfx.hns")
            );
            Assertions.assertNotNull(registered);
            Assertions.assertEquals(ResourceLocation.parse("myweapon:heavy_cleave_sfx"), registered.getId());
            Assertions.assertEquals(0.8f, registered.getVolume(), 0.001f);
            Assertions.assertEquals(0.9f, registered.getPitch(), 0.001f);
            Assertions.assertEquals(1.25, ((Number) registered.getDeclaredParameters().get("boost")).doubleValue(), 0.001);
            Assertions.assertEquals(2, registered.getLayers().size());
            Assertions.assertEquals("myweapon:scripts/sound_effect/heavy_whoosh", registered.getLayers().get(0).sound);
            Assertions.assertEquals("minecraft:entity.iron_golem.attack", registered.getLayers().get(1).sound);

            List<SoundLayer> expanded = CombatSoundHelper.expandSoundLayers(
                    List.of(new SoundLayer("myweapon:heavy_cleave_sfx", 1.2f, 0.5f))
            );
            Assertions.assertEquals(2, expanded.size());
            Assertions.assertEquals("myweapon:scripts/sound_effect/heavy_whoosh", expanded.get(0).sound);
            Assertions.assertEquals(0.5f * 0.8f * 0.75f, expanded.get(0).volume, 0.001f);
            Assertions.assertEquals(1.2f * 0.9f * 1.1f, expanded.get(0).pitch, 0.001f);
            Assertions.assertEquals("minecraft:entity.iron_golem.attack", expanded.get(1).sound);
            Assertions.assertEquals(0.5f * 0.8f, expanded.get(1).volume, 0.001f);

            // Multiplayer GZIP sync round-trip preserves SoundEffectDefinition without clearing unrelated domain loaders
            ScriptSyncHelper.SyncBundle bundle = ScriptSyncHelper.captureServerBundle();
            loader.clear();
            Assertions.assertNull(SoundEffectDefinition.resolve("myweapon:heavy_cleave_sfx"));

            ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle));
            loader.applySyncData(decoded.categories.get(HnsObjectSchema.of(SoundEffectDefinition.class).getDirectory()));
            SoundEffectDefinition synced = SoundEffectDefinition.resolve("myweapon:heavy_cleave_sfx");
            Assertions.assertNotNull(synced);
            Assertions.assertEquals(2, synced.getLayers().size());

            // Single scalar sound shorthand works cleanly
            String singleSoundSfx = """
                    sound_effect {
                        setup {
                            layers = [
                                {
                                    sound = "minecraft:block.anvil.land"
                                    volume = 0.6
                                    pitch = 1.4
                                }
                            ]
                        }
                    }
                    """;
            ParsedHnsScript singleParsed = HnsExtensionInterpreter.interpretScript(singleSoundSfx, "myweapon:anvil.hns");
            SoundEffectDefinition singleDef = HnsObjectSchema.of(SoundEffectDefinition.class).fromParsedScript(
                    singleParsed, ResourceLocation.parse("myweapon:anvil_sfx"));
            Assertions.assertNotNull(singleDef);
            Assertions.assertEquals(1, singleDef.getLayers().size());
            Assertions.assertEquals("minecraft:block.anvil.land", singleDef.getLayers().get(0).sound);
            Assertions.assertEquals(0.6f, singleDef.getLayers().get(0).volume, 0.001f);
            Assertions.assertEquals(1.0f, singleDef.getVolume(), 0.001f);

            // Missing both 'layers' and 'sound' fails validation
            String invalidSfx = """
                    sound_effect {
                        setup {
                            volume = 0.5
                        }
                    }
                    """;
            ParsedHnsScript invalidParsed = HnsExtensionInterpreter.interpretScript(invalidSfx, "myweapon:invalid.hns");
            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> HnsObjectSchema.of(SoundEffectDefinition.class).fromParsedScript(invalidParsed));
        } finally {
            loader.clear();
            ResourceHelper.unregisterFallbackByteResolver(resolver);
        }
    }

    @Test
    @DisplayName("Canonical weaponSounds supports multi-layer FightStyle arrays and deep-merged Ability param var overrides")
    public void testCanonicalWeaponSoundsAndParamVarDeepMerge() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        // 1. Multi-layer weaponSounds { swing = [...], impact = [...] } on FightStyle steps
        String styleSource = """
                fightstyle {
                    setup {
                        stances { onIdle = "hackersandslashers:hns_sword_idle" }
                        moveset {
                            onBasicAttack = [
                                {
                                    attack = "hackersandslashers:hnsattack_sword_rightswing"
                                    weaponSounds {
                                        swing = [
                                            "hackersandslashers:base_whoosh",
                                            "hackersandslashers:metal_heavy_swing"
                                        ]
                                        impact = ["hackersandslashers:impact"]
                                    }
                                },
                                {
                                    attack = "hackersandslashers:hnsattack_one_handed_trident_thrust"
                                    weaponSounds {
                                        swing = ["hackersandslashers:thrust1"]
                                    }
                                }
                            ]
                        }
                    }
                }
                """;
        ParsedHnsScript parsedStyle = HnsExtensionInterpreter.interpretScript(styleSource, "hackersandslashers:test_swing_style.hns");
        FightStyle style = HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsedStyle);
        List<WeaponComboStep> steps = style.moveset.onBasicAttack;

        List<SoundLayer> heavyExpanded = CombatSoundHelper.expandSoundLayers(steps.get(0).sounds.get("swing"));
        Assertions.assertEquals(2, heavyExpanded.size());
        Assertions.assertEquals("hackersandslashers:base_whoosh", heavyExpanded.get(0).sound);
        Assertions.assertEquals("hackersandslashers:metal_heavy_swing", heavyExpanded.get(1).sound);
        Assertions.assertEquals("hackersandslashers:impact", steps.get(0).sounds.get("impact").get(0).sound);

        List<SoundLayer> thrustExpanded = CombatSoundHelper.expandSoundLayers(steps.get(1).sounds.get("swing"));
        Assertions.assertEquals(1, thrustExpanded.size());
        Assertions.assertEquals("hackersandslashers:thrust1", thrustExpanded.get(0).sound);

        // 2. Real power_attack.hns + combat_items/staff.hns deep-merge preserves impact when overriding swing only
        String powerAttackSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/abilities/power_attack.hns"));
        ParsedHnsScript parsedPower = HnsExtensionInterpreter.interpretScript(
                powerAttackSource, "hackersandslashers:scripts/abilities/power_attack.hns");
        Ability powerAttack = HnsObjectSchema.of(Ability.class).fromParsedScript(parsedPower);

        String staffSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/staff.hns"));
        ParsedHnsScript parsedStaff = HnsExtensionInterpreter.interpretScript(
                staffSource, "hackersandslashers:scripts/combat_items/staff.hns");
        CombatItem staff = HnsObjectSchema.of(CombatItem.class).fromParsedScript(parsedStaff);

        AbilitiesComponent.AbilityEntry staffPowerEntry = staff.getComponent(AbilitiesComponent.class).getEntries().stream()
                .filter(e -> ResourceLocation.parse("hackersandslashers:power_attack").equals(e.abilityId()))
                .findFirst()
                .orElseThrow();

        Map<String, Object> mergedParams = AbilityHelper.mergeAbilityParameters(powerAttack, staffPowerEntry.parameters());
        Assertions.assertNotNull(mergedParams);
        @SuppressWarnings("unchecked")
        Map<String, Object> mergedWeaponSounds = (Map<String, Object>) mergedParams.get("weaponSounds");
        Assertions.assertNotNull(mergedWeaponSounds);
        Assertions.assertEquals(List.of("hackersandslashers:staff_swing3"), mergedWeaponSounds.get("swing"));
        Assertions.assertEquals(List.of("hackersandslashers:impact"), mergedWeaponSounds.get("impact"));
    }

    @Test
    @DisplayName("All migrated fightstyles, combat_items, abilities, and ultimates on disk parse cleanly with canonical weaponSounds")
    public void testAllDiskCombatScriptsParseCleanly() throws Exception {
        HnsBootstrapManager.ensureBootstrapped();

        for (String dir : List.of("fightstyles", "combat_items", "abilities", "ultimates")) {
            Path rootDir = Path.of("src/main/resources/data/hackersandslashers/scripts/" + dir);
            try (Stream<Path> walk = Files.walk(rootDir)) {
                List<Path> hnsFiles = walk.filter(p -> p.toString().endsWith(".hns")).toList();
                Assertions.assertFalse(hnsFiles.isEmpty(), "Expected .hns files under " + dir);
                for (Path file : hnsFiles) {
                    String rel = Path.of("src/main/resources/data/hackersandslashers").relativize(file).toString().replace('\\', '/');
                    String content = Files.readString(file);
                    ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(content, "hackersandslashers:" + rel);
                    Assertions.assertNotNull(parsed, "Parsed script was null: " + rel);
                    if ("fightstyle".equals(parsed.rootType())) {
                        Assertions.assertNotNull(HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsed), rel);
                    } else if ("combat_item".equals(parsed.rootType())) {
                        Assertions.assertNotNull(HnsObjectSchema.of(CombatItem.class).fromParsedScript(parsed), rel);
                    } else if ("ability".equals(parsed.rootType())) {
                        Assertions.assertNotNull(HnsObjectSchema.of(Ability.class).fromParsedScript(parsed), rel);
                    }
                }
            }
        }
    }
}
