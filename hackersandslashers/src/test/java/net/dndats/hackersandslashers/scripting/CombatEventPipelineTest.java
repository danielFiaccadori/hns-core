package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.combat.events.CombatEventContextBuilder;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventPipeline;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceProvider;
import net.dndats.hackersandslashers.impl.combat.events.CombatEventSourceRegistry;
import net.dndats.hackersandslashers.impl.combat.events.ResolvedEventSource;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Verifies the modular combat event pipeline, polymorphic {@link CombatEventSourceProvider} registry,
 * and {@link CombatEventContextBuilder} parameter assembly.
 */
public class CombatEventPipelineTest {

    @Test
    @DisplayName("CombatEventPipeline dispatches standalone ScriptableObject triggers and CombatEventContextBuilder merges step params")
    public void testPipelineScriptableDispatchAndContextBuilder() throws Exception {
        CombatEventRegistry.ensureRegistered();

        List<String> capturedLabels = new ArrayList<>();
        ActionExecutor.register("testPipelineCapture", (CombatContext ctx, ActionParams params) ->
                capturedLabels.add(params.getString("label", "") + ":" + ctx.parameters().get("tagCheck")));

        String abilityScript = """
                ability {
                    setup {
                        id = "testpack:pipeline_probe"
                        type = "PASSIVE"
                    }
                    events {
                        onAttackHit {
                            testPipelineCapture {
                                label = "fired"
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(abilityScript, "pipeline_probe.hns");
        Assertions.assertNotNull(parsed);
        Ability ability = HnsObjectSchema.of(Ability.class).fromJson(parsed.rootObject());
        ability.populateFromParsedScript(parsed);

        CombatEventPipeline.dispatchScriptableObject(
                null,
                null,
                null,
                ability,
                "test_probe",
                CombatEventRegistry.ATTACK,
                EventPhase.HIT,
                Map.of("tagCheck", "ok"),
                null
        );

        Assertions.assertEquals(List.of("fired:ok"), capturedLabels);

        WeaponComboStep step = new WeaponComboStep();
        step.tag = "power_attack";
        step.isPowerAttack = Boolean.TRUE;

        Map<String, Object> built = CombatEventContextBuilder.buildParameters(
                null,
                null,
                step,
                CombatEventRegistry.DEFENSE,
                Map.of("damage", 14.5, "attackTag", "overridden_tag")
        );
        Assertions.assertEquals(step, built.get("step"));
        Assertions.assertEquals(Boolean.TRUE, built.get("isPowerAttack"));
        Assertions.assertEquals(14.5, built.get("damage"));
        Assertions.assertEquals("overridden_tag", built.get("attackTag"), "Caller extraParams must override defaults");
    }

    @Test
    @DisplayName("Custom CombatEventSourceProvider registers and unregisters cleanly without breaking defaults")
    public void testCustomProviderRegistrationAndCleanup() {
        CombatEventSourceProvider customProvider = new CombatEventSourceProvider() {
            @Override
            public int priority() {
                return 50;
            }

            @Override
            public boolean isWeaponBound() {
                return false;
            }

            @Override
            public void collectSources(@Nullable Player player, @Nullable ItemStack weapon, List<ResolvedEventSource> out) {
                // Intentionally empty for registration lifecycle check
            }
        };

        CombatEventSourceRegistry.register(customProvider);
        try {
            Assertions.assertTrue(CombatEventSourceRegistry.collectAllSources(null, null).isEmpty());
            Assertions.assertTrue(CombatEventSourceRegistry.collectWeaponBoundSources(null, null).isEmpty());
        } finally {
            CombatEventSourceRegistry.unregister(customProvider);
        }
    }
}
