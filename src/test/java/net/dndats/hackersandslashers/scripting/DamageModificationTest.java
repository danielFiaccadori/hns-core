package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.minecraft.world.damagesource.DamageTypes;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

public class DamageModificationTest {

    @Test
    @DisplayName("DamageModifierState stacks add, multiplier, override, clamps, and armor bypass cleanly")
    public void testDamageModifierStateMath() {
        DamageModificationHelper.DamageModifierState state = new DamageModificationHelper.DamageModifierState();
        Assertions.assertFalse(state.isModified());
        Assertions.assertEquals(10.0f, state.applyTo(10.0f), 1.0E-4f);

        state.addFlat(5.0);
        state.multiply(1.5);
        Assertions.assertTrue(state.isModified());
        // (10 + 5) * 1.5 = 22.5
        Assertions.assertEquals(22.5f, state.applyTo(10.0f), 1.0E-4f);

        state.clampMax(20.0);
        Assertions.assertEquals(20.0f, state.applyTo(10.0f), 1.0E-4f);

        state.setOverride(4.0);
        state.clampMin(12.0);
        // clampMax still caps at 20.0, clampMin raises to 12.0
        Assertions.assertEquals(13.5f, state.applyTo(100.0f), 1.0E-4f);

        state.setBypassArmor(true);
        Assertions.assertTrue(state.isBypassArmor());
    }

    @Test
    @DisplayName("DamageModificationHelper resolves built-in aliases and custom namespaced damage types")
    public void testDamageTypeKeyResolution() {
        Assertions.assertEquals(DamageTypes.MAGIC, DamageModificationHelper.resolveDamageTypeKey("magic"));
        Assertions.assertEquals(DamageTypes.IN_FIRE, DamageModificationHelper.resolveDamageTypeKey("fire"));
        Assertions.assertEquals(DamageTypes.LIGHTNING_BOLT, DamageModificationHelper.resolveDamageTypeKey("lightning"));
        Assertions.assertNull(DamageModificationHelper.resolveDamageTypeKey("true_damage"));
        Assertions.assertNull(DamageModificationHelper.resolveDamageTypeKey("player_attack"));
        Assertions.assertEquals("custom:bleed",
                DamageModificationHelper.resolveDamageTypeKey("custom:bleed").location().toString());
    }

    @Test
    @DisplayName("CombatEventRegistry exposes fall/target/hit context parameters for Attack and Ability schemas")
    public void testEventRegistryExposesDamageContextParameters() {
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "fallDistance"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "distanceToGround"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "targetMaxHealth"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "targetMissingHealthPct"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.HIT, "hitType"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.CRIT, "isJumpAttack"));
        Assertions.assertTrue(CombatEventRegistry.ATTACK.hasParameter(EventPhase.INPUT, "fallDistance"));
        Assertions.assertTrue(CombatEventRegistry.ABILITY.hasParameter(EventPhase.PRE, "distanceToGround"));
    }

    @Test
    @DisplayName("HnScript executes modifyDamage inside onAttackHit and rejects damage actions inside weapon_vfx")
    public void testScriptModifyDamageExecutionAndVisualSafetyRejection() throws Exception {
        String weaponPassive = """
                ability {
                    setup {
                        id = "hackersandslashers:execution_edge"
                    }
                    events {
                        onAttackHit {
                            if event.targetMaxHealth > 20 && event.hitType == "SLAM" {
                                modifyDamage {
                                    add = event.targetMaxHealth * 0.1 + event.fallDistance * 2.0
                                    multiplier = 1.25
                                    maxDamage = 50.0
                                    bypassArmor = true
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(weaponPassive, "execution_edge.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock hitBlock = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(hitBlock);

        DamageModificationHelper.DamageModifierState modState = new DamageModificationHelper.DamageModifierState();
        DamageModificationHelper.DamageModifierState prev = DamageModificationHelper.pushAttackModifierScope(modState);
        try {
            Map<String, Object> params = Map.of(
                    "targetMaxHealth", 100.0,
                    "fallDistance", 2.5,
                    "hitType", "SLAM"
            );
            CombatContext combatCtx = new CombatContext(null, null, null, null, null, params);
            ScriptExecutionContext execCtx = new ScriptExecutionContext(
                    null, null, null, null, combatCtx, "test_passive", params, Map.of(), Set.of()
            );
            hitBlock.execute(execCtx);
        } finally {
            DamageModificationHelper.popAttackModifierScope(prev);
        }

        // add = 100 * 0.1 + 2.5 * 2.0 = 15.0; (20 + 15) * 1.25 = 43.75
        Assertions.assertTrue(modState.isModified());
        Assertions.assertTrue(modState.isBypassArmor());
        Assertions.assertEquals(43.75f, modState.applyTo(20.0f), 1.0E-4f);

        String vfxWithModifyDamage = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onImpact {
                            modifyDamage { add = 5.0 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(vfxWithModifyDamage, "invalid_vfx_modify_damage.hns"));

        String vfxWithDealDamage = """
                weapon_vfx {
                    setup { layers = [] }
                    events {
                        onImpact {
                            dealDamage { amount = 5.0 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(vfxWithDealDamage, "invalid_vfx_deal_damage.hns"));

        String dynamicUltimate = """
                ability {
                    setup {
                        id = "hackersandslashers:skyfall_test"
                        duration = 60
                    }
                    events {
                        onAbilityCast {
                            triggerAutoAttack {
                                attack = "hackersandslashers:hnsattack_greatsword_ultimate"
                                hitType = "SLAM"
                                damage_multiplier = 2.0 + event.fallDistance * 0.5
                                tag = "skyfall_slam"
                            }
                        }
                        onAttackHit {
                            if event.attackTag == "skyfall_slam" {
                                modifyDamage {
                                    add = event.distanceToGround * 1.5
                                }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedUlt = HnsExtensionParser.parseScript(dynamicUltimate, "skyfall_test.hns");
        Assertions.assertNotNull(parsedUlt);
        Assertions.assertTrue(parsedUlt.eventBlocks().containsKey("onAbilityCast"));
        Assertions.assertTrue(parsedUlt.eventBlocks().containsKey("onAttackHit"));

        // Verify direct JSON helper parsing aliases too
        JsonObject directJson = new JsonObject();
        directJson.addProperty("flat", 3.0);
        directJson.addProperty("scale", 2.0);
        DamageModificationHelper.DamageModifierState jsonState = new DamageModificationHelper.DamageModifierState();
        DamageModificationHelper.applyParamsToState(jsonState, directJson);
        Assertions.assertEquals(16.0f, jsonState.applyTo(5.0f), 1.0E-4f);
    }
}

