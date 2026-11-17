package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.client.assets.AssetCache;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncAssets;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.AssetLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.EnvelopmentDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.ScriptLibraryLoader;
import net.dndats.hackersandslashers.scripting.loaders.UltimateLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.EnvelopmentDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptLibrary;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.OnlyIn;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MultiplayerSyncArchitectureTest {

    private Map<ResourceLocation, CombatItem> savedItems;
    private Map<ResourceLocation, FightStyle> savedStyles;
    private Map<ResourceLocation, UltimateAbility> savedUltimates;
    private Map<ResourceLocation, Ability> savedAbilities;
    private Map<ResourceLocation, EnvelopmentDefinition> savedEnvelopments;
    private Map<ResourceLocation, RuneDefinition> savedRunes;
    private Map<ResourceLocation, ScriptLibrary> savedLibraries;

    @BeforeEach
    public void resetState() {
        savedItems = new HashMap<>(CombatItemLoader.INSTANCE.items);
        savedStyles = new HashMap<>(FightStyleLoader.INSTANCE.fightStyles);
        savedUltimates = new HashMap<>(UltimateLoader.INSTANCE.ultimates);
        savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        savedEnvelopments = new HashMap<>(EnvelopmentDefinitionLoader.INSTANCE.envelopments);
        savedRunes = new HashMap<>(RuneDefinitionLoader.INSTANCE.runes);
        savedLibraries = new HashMap<>(ScriptLibraryLoader.INSTANCE.getAllLibraries());

        AssetCache.INSTANCE.clear();
        ClientScriptActionBridge.Holder.register(null);
    }

    @AfterEach
    public void restoreLoaderState() {
        CombatItemLoader.INSTANCE.items.clear();
        CombatItemLoader.INSTANCE.items.putAll(savedItems);
        FightStyleLoader.INSTANCE.fightStyles.clear();
        FightStyleLoader.INSTANCE.fightStyles.putAll(savedStyles);
        UltimateLoader.INSTANCE.ultimates.clear();
        UltimateLoader.INSTANCE.ultimates.putAll(savedUltimates);
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(savedAbilities);
        EnvelopmentDefinitionLoader.INSTANCE.envelopments.clear();
        EnvelopmentDefinitionLoader.INSTANCE.envelopments.putAll(savedEnvelopments);
        RuneDefinitionLoader.INSTANCE.runes.clear();
        RuneDefinitionLoader.INSTANCE.runes.putAll(savedRunes);
        ScriptLibraryLoader.INSTANCE.replaceAll(savedLibraries);
        ClientScriptActionBridge.Holder.register(null);
    }

    @Test
    @DisplayName("Verify GZIP ScriptSyncHelper reconstructs all loader categories and compiled eventBlocks on remote client")
    public void testGzipScriptSyncRoundTripAndAstReconstruction() {
        ScriptSyncHelper.SyncBundle serverBundle = new ScriptSyncHelper.SyncBundle();

        String combatItemHns = """
                combat_item {
                    setup {
                        applyTo { byKeywords = ["katana"] }
                        itemCategory = "TOOL"
                        handedness = "ONE_HANDED"
                    }
                    events {
                        onAttackHit {
                            playSound { sound = "entity.player.attack.crit" }
                        }
                    }
                }
                """;
        String fightStyleHns = """
                fightstyle {
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "SWORD"
                        handedness = "ONE_HANDED"
                        ultimate = null
                        stances {}
                        moveset {}
                    }
                    events {
                        onAttackHit {
                            playSound { sound = "entity.player.attack.sweep" }
                        }
                    }
                }
                """;
        String ultimateHns = """
                ultimate {
                    setup {
                        id = "testpack:remote_ult"
                        icon = "hackersandslashers:textures/gui/icons/test.png"
                        duration = 100
                    }
                    events {
                        onAbilityCast {
                            afterTicks {
                                ticks = 10
                                playSound { sound = "entity.lightning_bolt.thunder" }
                            }
                        }
                    }
                }
                """;
        String abilityHns = """
                basic_ability {
                    setup {
                        id = "testpack:remote_dash"
                        icon = "hackersandslashers:textures/gui/icons/test.png"
                        keybind = "ability_1"
                        cooldown = 40
                    }
                    events {
                        onAbilityCast {
                            applyImpulse { xyz = [0.0, 0.2, 1.0] }
                        }
                    }
                }
                """;
        String envelopmentHns = """
                envelopment {
                    setup {
                        layers = [
                            {
                                name = "coat"
                                texture = "testpack:textures/vfx/coat.png"
                            }
                        ]
                    }
                }
                """;
        String runeHns = """
                augment {
                    setup {
                        name = "Remote Rune"
                        augmentType = "RUNE"
                        color_modifier = "#FFFFFF"
                    }
                    events {
                        onAttackHit {
                            playSound { sound = "entity.blaze.shoot" }
                        }
                    }
                }
                """;

        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_COMBAT_ITEMS,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_katana", combatItemHns), Map.of()));
        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_FIGHT_STYLES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_style", fightStyleHns), Map.of()));
        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_ULTIMATES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_ult", ultimateHns), Map.of()));
        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_ABILITIES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_dash", abilityHns), Map.of()));
        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_ENVELOPMENTS,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_env", envelopmentHns), Map.of()));
        serverBundle.categories.put(ScriptSyncHelper.CATEGORY_RUNES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_rune", runeHns), Map.of()));

        byte[] compressed = ScriptSyncHelper.compressBundle(serverBundle);
        Assertions.assertTrue(compressed.length > 0);
        ScriptSyncHelper.SyncBundle clientDecoded = ScriptSyncHelper.decompressBundle(compressed);

        // Simulate clean remote client state (no local datapacks, plus pre-populated JSON rune metadata)
        CombatItemLoader.INSTANCE.items.clear();
        FightStyleLoader.INSTANCE.fightStyles.clear();
        UltimateLoader.INSTANCE.ultimates.clear();
        AbilityLoader.INSTANCE.abilities.clear();
        EnvelopmentDefinitionLoader.INSTANCE.envelopments.clear();
        RuneDefinitionLoader.INSTANCE.runes.clear();

        ResourceLocation runeId = ResourceLocation.parse("testpack:remote_rune");
        RuneDefinition preSyncedMeta = new RuneDefinition(runeId, "Remote Rune", 0xFFFFFF);
        preSyncedMeta.setItemTexture("data:image/png;base64,AAA");
        RuneDefinitionLoader.INSTANCE.runes.put(runeId, preSyncedMeta);

        ScriptSyncHelper.applySyncedBundle(clientDecoded);

        CombatItem item = CombatItemLoader.INSTANCE.getItem(ResourceLocation.parse("testpack:remote_katana"));
        Assertions.assertNotNull(item);
        Assertions.assertTrue(item.hasEventBlocks());
        Assertions.assertNotNull(item.getEventBlock("onAttackHit"));

        FightStyle style = FightStyleLoader.INSTANCE.getStyle(ResourceLocation.parse("testpack:remote_style"));
        Assertions.assertNotNull(style);
        Assertions.assertTrue(style.hasEventBlocks());

        UltimateAbility ultimate = UltimateLoader.INSTANCE.getUltimate(ResourceLocation.parse("testpack:remote_ult"));
        Assertions.assertNotNull(ultimate);
        Assertions.assertTrue(ultimate.hasEventBlocks());
        Assertions.assertEquals(100, ultimate.getDurationTicks());

        Ability ability = AbilityLoader.INSTANCE.getAbility(ResourceLocation.parse("testpack:remote_dash"));
        Assertions.assertNotNull(ability);
        Assertions.assertTrue(ability.hasEventBlocks());
        Assertions.assertNotNull(AbilityLoader.INSTANCE.getAbility("ignition_strike"), "Built-in fallback abilities must remain intact");

        EnvelopmentDefinition envelopment = EnvelopmentDefinitionLoader.INSTANCE.getEnvelopment(ResourceLocation.parse("testpack:remote_env"));
        Assertions.assertNotNull(envelopment);

        RuneDefinition rune = RuneDefinitionLoader.INSTANCE.getRune(runeId);
        Assertions.assertNotNull(rune);
        Assertions.assertTrue(rune.hasEventBlocks(), "Synced rune script should attach eventBlocks");
        Assertions.assertEquals("data:image/png;base64,AAA", rune.itemTexture(), "Existing resolved Base64 texture must be preserved");
    }

    @Test
    @DisplayName("Verify AssetLoader.createSyncPackets chunks oversized payloads into bounded batches and reassembles losslessly")
    public void testAssetChunkSplittingAndReassembly() {
        Map<ResourceLocation, byte[]> sounds = new LinkedHashMap<>();
        byte[] sound1 = new byte[700];
        Arrays.fill(sound1, (byte) 11);
        byte[] sound2 = new byte[700];
        Arrays.fill(sound2, (byte) 22);
        sounds.put(ResourceLocation.parse("testpack:sound_a"), sound1);
        sounds.put(ResourceLocation.parse("testpack:sound_b"), sound2);

        Map<ResourceLocation, byte[]> textures = new LinkedHashMap<>();
        byte[] tex1 = new byte[700];
        Arrays.fill(tex1, (byte) 33);
        textures.put(ResourceLocation.parse("testpack:tex_a"), tex1);

        List<S2C_PacketSyncAssets> packets = AssetLoader.createSyncPackets(sounds, textures, 1024);
        Assertions.assertEquals(3, packets.size(), "3x 700-byte assets with 1024-byte limit must split into 3 sequential batches");

        Map<ResourceLocation, byte[]> reassembledSounds = new HashMap<>();
        Map<ResourceLocation, byte[]> reassembledTextures = new HashMap<>();
        for (int i = 0; i < packets.size(); i++) {
            S2C_PacketSyncAssets packet = packets.get(i);
            Assertions.assertEquals(i, packet.batchIndex());
            Assertions.assertEquals(3, packet.totalBatches());
            reassembledSounds.putAll(packet.sounds());
            reassembledTextures.putAll(packet.textures());
        }

        Assertions.assertArrayEquals(sound1, reassembledSounds.get(ResourceLocation.parse("testpack:sound_a")));
        Assertions.assertArrayEquals(sound2, reassembledSounds.get(ResourceLocation.parse("testpack:sound_b")));
        Assertions.assertArrayEquals(tex1, reassembledTextures.get(ResourceLocation.parse("testpack:tex_a")));

        List<S2C_PacketSyncAssets> emptyPackets = AssetLoader.createSyncPackets(Map.of(), Map.of(), 1024);
        Assertions.assertEquals(1, emptyPackets.size());
        Assertions.assertEquals(0, emptyPackets.get(0).batchIndex());
        Assertions.assertEquals(1, emptyPackets.get(0).totalBatches());
    }

    @Test
    @DisplayName("Verify ActionExecutor has no direct @OnlyIn(Dist.CLIENT) dependencies and delegates cleanly without a client bridge")
    public void testActionExecutorServerSafeClassloadingAndExecution() {
        Assertions.assertNull(ActionExecutor.class.getAnnotation(OnlyIn.class));
        for (Field field : ActionExecutor.class.getDeclaredFields()) {
            String typeName = field.getType().getName();
            Assertions.assertFalse(typeName.contains(".client."), "ActionExecutor must not declare client fields: " + typeName);
            Assertions.assertFalse(typeName.endsWith("ClientCombatState"), "ActionExecutor must not declare ClientCombatState fields");
        }

        // Verify ActionExecutor.<clinit>() and registerDefaults() initialize cleanly on non-client JVM
        JsonObject intervalParams = new JsonObject();
        intervalParams.addProperty("ticks", 15);
        Assertions.assertEquals(15, ActionExecutor.resolveActionInterval(intervalParams));

        // Executing without a CombatContext or client bridge must fail-safe cleanly without NoClassDefFoundError
        ActionExecutor.executeAction((CombatContext) null, "applyEnvelopment", new JsonObject());
        ActionExecutor.executeAction((CombatContext) null, "replaceCrosshair", new JsonObject());

        Assertions.assertNull(ClientScriptActionBridge.Holder.get());
    }
}
