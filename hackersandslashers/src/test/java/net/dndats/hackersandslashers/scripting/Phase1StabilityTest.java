package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.sync.HnsCombatDomainSync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.sync.ScriptSyncHelper;
import net.dndats.hnscript.utils.TickScheduler;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Regression suite verifying Phase 1 stability fixes for HnScript loaders, combo-step AST compilation,
 * multiplayer sync coverage, and delayed tick scheduling.
 */
public class Phase1StabilityTest {

    private Map<ResourceLocation, Ability> savedAbilities;
    private Map<ResourceLocation, MoveDefinition> savedMoves;
    private Map<ResourceLocation, MobModifiersOverride> savedMobOverrides;
    private Map<ResourceLocation, TrailDefinition> savedTrails;

    @BeforeEach
    public void saveLoaderState() {
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        this.savedMoves = new HashMap<>(MoveDefinitionLoader.INSTANCE.moves);
        this.savedMobOverrides = new HashMap<>(MobBehaviorOverrideLoader.INSTANCE.getAllOverrides());
        this.savedTrails = new HashMap<>(TrailDefinitionLoader.INSTANCE.trails);
        ClientScriptActionBridge.Holder.register(null);
        TickScheduler.clear();
    }

    @AfterEach
    public void restoreLoaderState() {
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
        MoveDefinitionLoader.INSTANCE.moves.clear();
        MoveDefinitionLoader.INSTANCE.moves.putAll(this.savedMoves);
        MobBehaviorOverrideLoader.INSTANCE.replaceAll(this.savedMobOverrides);
        TrailDefinitionLoader.INSTANCE.trails.clear();
        TrailDefinitionLoader.INSTANCE.trails.putAll(this.savedTrails);
        ClientScriptActionBridge.Holder.register(null);
        TickScheduler.clear();
    }

    @Test
    @DisplayName("AbilityLoader discovers datapack passive and active ability .hns files via HnsScriptReloadListener")
    public void testAbilityLoaderDiscoversDatapackAbilities(@TempDir Path tempPackRoot) throws Exception {
        Path passivePath = tempPackRoot.resolve("data/custompack/scripts/abilities/blood_thirst.hns");
        Files.createDirectories(passivePath.getParent());
        Files.writeString(passivePath, """
                ability {
                    setup {
                        id = "custompack:blood_thirst"
                        type = "PASSIVE"
                    }
                    events {
                        onKill {
                            healPlayer { amount = 4.0 }
                        }
                    }
                }
                """, StandardCharsets.UTF_8);

        Path basicPath = tempPackRoot.resolve("data/custompack/scripts/abilities/quick_step.hns");
        Files.writeString(basicPath, """
                ability {
                    setup {
                        id = "custompack:quick_step"
                        type = "ACTIVE"
                        cooldown = 30
                    }
                    events {
                        onAbilityCast {
                            applyImpulse { xyz = [0.0, 0.1, 1.2] }
                        }
                    }
                }
                """, StandardCharsets.UTF_8);

        TestableAbilityLoader loader = new TestableAbilityLoader();
        PackLocationInfo packInfo = new PackLocationInfo("temp_pack", Component.literal("Temp"), PackSource.WORLD, Optional.empty());
        try (PathPackResources pack = new PathPackResources(packInfo, tempPackRoot);
             MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack))) {
            loader.runReload(resourceManager);
        }

        Ability passive = loader.getAbility(ResourceLocation.parse("custompack:blood_thirst"));
        Assertions.assertNotNull(passive);
        Assertions.assertTrue(passive.isPassive());
        Assertions.assertTrue(passive.hasEventBlocks());
        Assertions.assertNotNull(passive.getEventBlock("onKill"));

        Ability basic = loader.getAbility(ResourceLocation.parse("custompack:quick_step"));
        Assertions.assertNotNull(basic);
        Assertions.assertTrue(basic.isActive());
        Assertions.assertEquals(30, basic.getCooldownTicks());
        Assertions.assertTrue(basic.hasEventBlocks());

        Map<ResourceLocation, String> rawSnapshot = loader.getRawHnsSourcesSnapshot();
        Assertions.assertTrue(rawSnapshot.containsKey(ResourceLocation.parse("custompack:blood_thirst")));
        Assertions.assertTrue(rawSnapshot.containsKey(ResourceLocation.parse("custompack:quick_step")));
    }

    @Test
    @DisplayName("WeaponComboStep compiles nested procedural AST (if/else, event.*, repeated actions) and skips legacy resolveActions")
    public void testWeaponComboStepCompilesFullProceduralAst() {
        List<String> log = new ArrayList<>();
        ActionExecutor.register("testStepCapture", (CombatContext ctx, JsonObject params) -> {
            log.add(params.has("label") ? params.get("label").getAsString() : "none");
        });

        String fightStyleHns = """
                fightstyle {
                    setup {
                        weaponCategory = "MELEE"
                        weaponStyle = "GREATSWORD"
                        handedness = "TWO_HANDED"
                        ultimate = null
                        stances {}
                        moveset {
                            "hackersandslashers:hns_weapon_attack_event" {
                                oneHanded = [
                                    {
                                        attack = "hackersandslashers:test_slash"
                                        events {
                                            onAttackHit {
                                                if event.isCrit {
                                                    testStepCapture { label = "crit_branch" }
                                                } else {
                                                    testStepCapture { label = "normal_branch" }
                                                }
                                                testStepCapture { label = "always_after" }
                                            }
                                        }
                                        onPowerAttack {
                                            attack = "hackersandslashers:test_thrust"
                                            events {
                                                onAttackRelease {
                                                    testStepCapture { label = "power_release" }
                                                }
                                            }
                                        }
                                    }
                                ]
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(fightStyleHns, "step_ast_test.hns");
        Assertions.assertNotNull(parsed);
        FightStyle style = HnsObjectSchema.of(FightStyle.class).fromJson(parsed.rootObject());
        WeaponComboStep step = style.moveset.actions
                .get("hackersandslashers:hns_weapon_attack_event")
                .oneHanded.get(0);

        Assertions.assertTrue(step.hasEventBlocks(), "Combo step must compile procedural ScriptEventBlocks");
        Assertions.assertTrue(step.onPowerAttack.hasEventBlocks(), "Nested onPowerAttack must compile procedural ScriptEventBlocks");

        // Ensure legacy resolveActions skips steps that carry compiled AST blocks
        Map<String, JsonObject> legacyResolved = CombatEventDispatcher.resolveActions(
                null, step, null, CombatEventRegistry.ATTACK, EventPhase.HIT);
        Assertions.assertTrue(legacyResolved.isEmpty(), "resolveActions must skip steps that already have compiled AST blocks");

        ScriptEventBlock hitBlock = step.getEventBlocks().get("onAttackHit");
        Assertions.assertNotNull(hitBlock);

        ScriptExecutionContext critCtx = new ScriptExecutionContext(
                null, null, null, null, null, "step",
                Map.of("isCrit", true), Map.of(), Set.of());
        hitBlock.execute(critCtx);
        Assertions.assertEquals(List.of("crit_branch", "always_after"), log);

        log.clear();
        ScriptExecutionContext normalCtx = new ScriptExecutionContext(
                null, null, null, null, null, "step",
                Map.of("isCrit", false), Map.of(), Set.of());
        hitBlock.execute(normalCtx);
        Assertions.assertEquals(List.of("normal_branch", "always_after"), log);
    }

    @Test
    @DisplayName("MoveDefinitionLoader and MobBehaviorOverrideLoader load .hns scripts, preserve subpaths, and prefer higher priority")
    public void testMoveAndMobBehaviorHnsLoaders(@TempDir Path tempPackRoot) throws Exception {
        Path movePath = tempPackRoot.resolve("data/custompack/scripts/moves/mobs/custom_lunge.hns");
        Files.createDirectories(movePath.getParent());
        Files.writeString(movePath, """
                move {
                    animation = "custompack:mobs/custom_lunge"
                    hitType = "THRUST"
                    durationSeconds = 0.8
                }
                """, StandardCharsets.UTF_8);

        Path mobLowPath = tempPackRoot.resolve("data/custompack/scripts/mob_behavior_override/zombie.hns");
        Files.createDirectories(mobLowPath.getParent());
        Files.writeString(mobLowPath, """
                mob_modifiers {
                    setup {
                        priority = 5
                        modifiers = ["hackersandslashers:agile"]
                    }
                    perception {
                        visionRange = 18
                    }
                }
                """, StandardCharsets.UTF_8);

        Path mobHighPath = tempPackRoot.resolve("data/custompack/scripts/mob_modifiers/zombie.hns");
        Files.createDirectories(mobHighPath.getParent());
        Files.writeString(mobHighPath, """
                mob_modifiers {
                    setup {
                        priority = 20
                        modifiers = ["hackersandslashers:berserker"]
                    }
                    perception {
                        visionRange = 40
                    }
                }
                """, StandardCharsets.UTF_8);

        TestableMoveLoader moveLoader = new TestableMoveLoader();
        TestableMobLoader mobLoader = new TestableMobLoader();

        PackLocationInfo packInfo = new PackLocationInfo("temp_pack", Component.literal("Temp"), PackSource.WORLD, Optional.empty());
        try (PathPackResources pack = new PathPackResources(packInfo, tempPackRoot);
             MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(pack))) {
            moveLoader.runReload(resourceManager);
            mobLoader.runReload(resourceManager);
        }

        MoveDefinition loadedMove = moveLoader.getMove(ResourceLocation.parse("custompack:mobs/custom_lunge"));
        Assertions.assertNotNull(loadedMove, "MoveDefinitionLoader must preserve nested subpath 'mobs/custom_lunge'");
        Assertions.assertEquals("custompack:mobs/custom_lunge", loadedMove.animation);

        MobModifiersOverride loadedMob = mobLoader.getOverride(ResourceLocation.parse("custompack:zombie"));
        Assertions.assertNotNull(loadedMob);
        Assertions.assertEquals(20, loadedMob.priority, "Higher priority mob_modifiers override must win");
        Assertions.assertEquals(40, loadedMob.perception.visionRange);
        Assertions.assertEquals(List.of("hackersandslashers:berserker"), loadedMob.modifiers);
    }

    @Test
    @DisplayName("ScriptSyncHelper syncs weapon_vfx ASTs, moves, and mob_modifiers across GZIP bundle round-trip")
    public void testScriptSyncIncludesWeaponVfxMovesAndMobModifiers() {
        ScriptSyncHelper.SyncBundle bundle = new ScriptSyncHelper.SyncBundle();

        String vfxHns = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onImpact {
                            cameraShake { duration = 6, intensity = 1.0 }
                        }
                    }
                }
                """;
        String moveHns = """
                move {
                    animation = "testpack:slash_1"
                    hitType = "SLASH"
                }
                """;
        String mobHns = """
                mob_modifiers {
                    setup {
                        priority = 15
                        modifiers = ["hackersandslashers:agile"]
                    }
                }
                """;

        bundle.categories.put(HnsCombatDomainSync.CATEGORY_WEAPON_VFX,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_vfx", vfxHns), Map.of()));
        bundle.categories.put(HnsCombatDomainSync.CATEGORY_MOVES,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:mobs/remote_move", moveHns), Map.of()));
        bundle.categories.put(HnsCombatDomainSync.CATEGORY_MOB_MODIFIERS,
                new ScriptSyncHelper.CategorySyncData(Map.of("testpack:remote_mob", mobHns), Map.of()));

        ScriptSyncHelper.SyncBundle decoded = ScriptSyncHelper.decompressBundle(ScriptSyncHelper.compressBundle(bundle));
        TrailDefinitionLoader.INSTANCE.trails.clear();
        MoveDefinitionLoader.INSTANCE.moves.clear();
        MobBehaviorOverrideLoader.INSTANCE.replaceAll(Map.of());

        ScriptSyncHelper.applySyncedBundle(decoded);

        TrailDefinition syncedTrail = TrailDefinitionLoader.INSTANCE.getTrail(ResourceLocation.parse("testpack:remote_vfx"));
        Assertions.assertNotNull(syncedTrail);
        Assertions.assertTrue(syncedTrail.hasEventBlocks(), "Synced weapon_vfx must recompile onImpact AST blocks");
        Assertions.assertNotNull(syncedTrail.getEventBlock("onImpact"));

        MoveDefinition syncedMove = MoveDefinitionLoader.INSTANCE.getMove(ResourceLocation.parse("testpack:mobs/remote_move"));
        Assertions.assertNotNull(syncedMove);
        Assertions.assertEquals("testpack:slash_1", syncedMove.animation);

        MobModifiersOverride syncedMob = MobBehaviorOverrideLoader.INSTANCE.getOverride(ResourceLocation.parse("testpack:remote_mob"));
        Assertions.assertNotNull(syncedMob);
        Assertions.assertEquals(15, syncedMob.priority);
    }

    @Test
    @DisplayName("AfterTicksStatement routes null/server context to TickScheduler without touching client classes")
    public void testAfterTicksServerRoutingAndBridgeContract() throws Exception {
        ScriptEventBlock block = HnsExtensionParser.parseScript("""
                ability {
                    setup {
                        id = "testpack:delay_test"
                        type = "ULTIMATE"
                        icon = "testpack:icon.png"
                        duration = 20
                    }
                    local var delayedFlag = false
                    events {
                        onAbilityCast {
                            afterTicks {
                                ticks = 3
                                delayedFlag = true
                            }
                        }
                    }
                }
                """, "delay_test.hns").eventBlocks().get("onAbilityCast");

        Assertions.assertNotNull(block);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null, null, "delay", Map.of(), Set.of());
        block.execute(ctx);
        Assertions.assertEquals(1, TickScheduler.getPendingTaskCount());
        Assertions.assertNull(ctx.getVariable("delayedFlag"));

        TickScheduler.tick(null);
        TickScheduler.tick(null);
        Assertions.assertEquals(1, TickScheduler.getPendingTaskCount());

        TickScheduler.tick(null);
        Assertions.assertEquals(0, TickScheduler.getPendingTaskCount());
        Assertions.assertEquals(Boolean.TRUE, ctx.getVariable("delayedFlag"));

        // Verify bridge contract method exists and can be registered cleanly
        List<Integer> clientScheduledDelays = new ArrayList<>();
        ClientScriptActionBridge.Holder.register(new StubBridge(clientScheduledDelays));
        ClientScriptActionBridge.Holder.get().scheduleClientTicks(() -> {}, 7);
        Assertions.assertEquals(List.of(7), clientScheduledDelays);
    }

    private static final class TestableAbilityLoader extends AbilityLoader {
        void runReload(ResourceManager resourceManager) {
            Map<ResourceLocation, JsonElement> prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }

    private static final class TestableMoveLoader extends MoveDefinitionLoader {
        void runReload(ResourceManager resourceManager) {
            Map<ResourceLocation, JsonElement> prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }

    private static final class TestableMobLoader extends MobBehaviorOverrideLoader {
        void runReload(ResourceManager resourceManager) {
            Map<ResourceLocation, JsonElement> prepared = prepare(resourceManager, InactiveProfiler.INSTANCE);
            apply(prepared, resourceManager, InactiveProfiler.INSTANCE);
        }
    }

    private static final class StubBridge implements ClientScriptActionBridge {
        private final List<Integer> recordedDelays;

        private StubBridge(List<Integer> recordedDelays) {
            this.recordedDelays = recordedDelays;
        }

        @Override
        public boolean shouldCancelMovementImpulse(Player player) { return false; }

        @Override
        public void applyClientImpulseEffects(Player player, Vec3 targetVelocity, boolean canPassThroughTargets) {}

        @Override
        public void triggerEnvelopment(Player player, JsonObject params) {}

        @Override
        public void replaceCrosshair(String texture, @Nullable String track) {}

        @Override
        public boolean triggerCustomAttackStep(Player player, JsonObject stepObj) { return false; }

        @Override
        public void triggerComboAutoAttack(Player player, int count, boolean isPowerAttack, int comboIndex) {}

        @Override
        public void spawnClientVfxEntity(Entity anchor, JsonObject params) {}

        @Override
        public void attachPlayerVfx(Entity anchor, JsonObject params) {}

        @Override
        public void playCameraShake(int duration, float intensity) {}

        @Override
        public void triggerHitStop(@Nullable Entity target, int ticks) {}

        @Override
        public void scheduleClientTicks(Runnable action, int ticks) {
            this.recordedDelays.add(ticks);
        }
    }
}

