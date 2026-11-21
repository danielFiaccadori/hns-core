package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.ast.ScriptStatement;
import net.dndats.hackersandslashers.scripting.events.ActionAudience;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.CombatEventTrigger;
import net.dndats.hackersandslashers.scripting.events.EventDomain;
import net.dndats.hackersandslashers.scripting.events.EventParameterSpec;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.events.ExecutionSide;
import net.dndats.hackersandslashers.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.dndats.hackersandslashers.utils.helper.CombatEventParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

/**
 * Tests for unified Defense events, extensible EventDomain schemas, {@code at <param>} target scoping,
 * and {@code for self}/{@code for all} action audience parsing and execution.
 */
public class EventParametersAndScopingTest {

    @Test
    @DisplayName("CombatEventRegistry unifies Defense/Attack crit domains and exposes schemas for all domains")
    public void testCombatEventRegistrySchemasAndDefenseDomain() {
        Assertions.assertNull(CombatEventRegistry.getDomain("parry"), "Legacy Parry domain should be removed");
        Assertions.assertNull(CombatEventRegistry.getDomain("block"), "Legacy Block domain should be removed");
        Assertions.assertNull(CombatEventRegistry.getDomain("riposte"), "Legacy Riposte domain should be unified under Attack critical hits");

        EventDomain attack = CombatEventRegistry.getDomain("attack");
        Assertions.assertNotNull(attack, "Attack domain should be registered");
        Map<String, EventParameterSpec> attackCritParams = attack.getParameters(EventPhase.CRIT);
        Assertions.assertTrue(attackCritParams.containsKey("critType"));
        Assertions.assertEquals(String.class, attackCritParams.get("critType").type());
        Assertions.assertTrue(attackCritParams.containsKey("critTypes"));
        Assertions.assertTrue(attackCritParams.containsKey("critMultiplier"));
        Assertions.assertEquals(Double.class, attackCritParams.get("critMultiplier").type());

        EventDomain defense = CombatEventRegistry.getDomain("defense");
        Assertions.assertNotNull(defense, "Defense domain should be registered");
        Assertions.assertEquals(ExecutionSide.SERVER, defense.getExecutionSide(EventPhase.HIT));
        Assertions.assertEquals("player", defense.getDefaultSubject(EventPhase.PRE));
        Assertions.assertEquals("defender", defense.getDefaultSubject(EventPhase.HIT));
        Assertions.assertEquals("player", defense.getDefaultSubject(EventPhase.BREAK));
        Assertions.assertEquals("player", defense.getDefaultSubject(EventPhase.POST));

        Map<String, EventParameterSpec> hitParams = defense.getParameters(EventPhase.HIT);
        Assertions.assertTrue(hitParams.containsKey("defender"));
        Assertions.assertTrue(hitParams.get("defender").entityTarget());
        Assertions.assertTrue(hitParams.containsKey("attacker"));
        Assertions.assertTrue(hitParams.get("attacker").entityTarget());
        Assertions.assertEquals(Double.class, hitParams.get("damage").type());
        Assertions.assertEquals(Double.class, hitParams.get("mitigatedDamage").type());
        Assertions.assertEquals(Integer.class, hitParams.get("defenseElapsedTicks").type());
        Assertions.assertEquals(Boolean.class, hitParams.get("isProjectile").type());
        Assertions.assertEquals(Boolean.class, hitParams.get("isMelee").type());

        CombatEventTrigger startTrigger = CombatEventParser.parse("onDefenseStart");
        CombatEventTrigger hitTrigger = CombatEventParser.parse("onDefenseHit");
        CombatEventTrigger breakTrigger = CombatEventParser.parse("onDefenseBreak");
        CombatEventTrigger endTrigger = CombatEventParser.parse("onDefenseEnd");

        Assertions.assertNotNull(startTrigger);
        Assertions.assertEquals(EventPhase.PRE, startTrigger.phase());
        Assertions.assertNotNull(hitTrigger);
        Assertions.assertEquals(EventPhase.HIT, hitTrigger.phase());
        Assertions.assertNotNull(breakTrigger);
        Assertions.assertEquals(EventPhase.BREAK, breakTrigger.phase());
        Assertions.assertNotNull(endTrigger);
        Assertions.assertEquals(EventPhase.POST, endTrigger.phase());

        for (EventDomain domain : CombatEventRegistry.getAllDomains()) {
            Assertions.assertFalse(domain.getSupportedPhases().isEmpty(), domain.getName() + " should declare supported phases");
            for (EventPhase phase : domain.getSupportedPhases()) {
                Assertions.assertNotNull(domain.getExecutionSide(phase), domain.getName() + " " + phase + " execution side should not be null");
                Assertions.assertNotNull(domain.getDefaultSubject(phase), domain.getName() + " " + phase + " default subject should not be null");
            }
        }
    }

    @Test
    @DisplayName("Parser supports 'at <param>' scoping and lowercase 'for self'/'for all' on multi-audience actions")
    public void testTargetScopingAndAudienceParsing() {
        String script = """
                combat_item {
                    events {
                        onDefenseHit {
                            if (event.damage > 5 && event.isProjectile == false) {
                                at attacker {
                                    applyFlinch { duration = 20 }
                                    knockback { strength = [0.0, 0.2, 1.0] }
                                }
                                at defender {
                                    spawnVfxEntity for self {
                                        model = "hackersandslashers:vfx/parry_flash"
                                        duration = 12
                                    }
                                    playSound for all {
                                        sound = "minecraft:item.shield.block"
                                        volume = 1.0
                                    }
                                    spawnParticle {
                                        particle = "minecraft:crit"
                                    }
                                }
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "defense_scoping_test.hns");
        Assertions.assertNotNull(parsed);
        ScriptEventBlock hitBlock = parsed.eventBlocks().get("onDefenseHit");
        Assertions.assertNotNull(hitBlock);

        ScriptStatement.IfStatement ifStmt = Assertions.assertInstanceOf(
                ScriptStatement.IfStatement.class,
                hitBlock.getStatements().get(0)
        );
        Assertions.assertEquals(2, ifStmt.thenBranch().size());

        ScriptStatement.TargetScopeStatement attackerScope = Assertions.assertInstanceOf(
                ScriptStatement.TargetScopeStatement.class,
                ifStmt.thenBranch().get(0)
        );
        Assertions.assertEquals("attacker", attackerScope.targetParam());
        Assertions.assertEquals(2, attackerScope.statements().size());

        ScriptStatement.TargetScopeStatement defenderScope = Assertions.assertInstanceOf(
                ScriptStatement.TargetScopeStatement.class,
                ifStmt.thenBranch().get(1)
        );
        Assertions.assertEquals("defender", defenderScope.targetParam());
        Assertions.assertEquals(3, defenderScope.statements().size());

        ScriptStatement.ActionStatement vfxAction = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class,
                defenderScope.statements().get(0)
        );
        Assertions.assertEquals("spawnVfxEntity", vfxAction.actionName());
        Assertions.assertEquals(ActionAudience.SELF, vfxAction.audience());

        ScriptStatement.ActionStatement soundAction = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class,
                defenderScope.statements().get(1)
        );
        Assertions.assertEquals("playSound", soundAction.actionName());
        Assertions.assertEquals(ActionAudience.ALL, soundAction.audience());

        ScriptStatement.ActionStatement defaultParticleAction = Assertions.assertInstanceOf(
                ScriptStatement.ActionStatement.class,
                defenderScope.statements().get(2)
        );
        Assertions.assertEquals("spawnParticle", defaultParticleAction.actionName());
        Assertions.assertNull(defaultParticleAction.audience());
    }

    @Test
    @DisplayName("Parser rejects 'for' modifier on single-side or server-only actions and rejects unknown audiences")
    public void testAudienceValidationRejectsUnsupportedActions() {
        Assertions.assertTrue(ActionExecutor.supportsAudience("playSound"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("spawnParticle"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("spawnParticleShape"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("spawnSingleParticle"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("spawnVfxEntity"));
        Assertions.assertTrue(ActionExecutor.supportsAudience("playAnimation"));

        Assertions.assertFalse(ActionExecutor.supportsAudience("heal"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("healPlayer"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("restoreEnergy"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("consumeEnergy"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("knockback"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("replaceCrosshair"));
        Assertions.assertFalse(ActionExecutor.supportsAudience("applyFlinch"));

        Assertions.assertTrue(ActionExecutor.isRegistered("restoreEnergy"));
        Assertions.assertTrue(ActionExecutor.isRegistered("consumeEnergy"));

        String disallowedActionAudience = """
                combat_item {
                    events {
                        onDefenseHit {
                            heal for self { amount = 4.0 }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(disallowedActionAudience, "invalid_heal_audience.hns"),
                "heal must reject 'for self' modifier at parse time"
        );

        String disallowedClientOnlyAudience = """
                combat_item {
                    events {
                        onDefenseHit {
                            replaceCrosshair for all { texture = "hackersandslashers:test" }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(disallowedClientOnlyAudience, "invalid_crosshair_audience.hns"),
                "replaceCrosshair must reject 'for all' modifier at parse time"
        );

        String unknownAudience = """
                combat_item {
                    events {
                        onDefenseHit {
                            playSound for team { sound = "minecraft:item.shield.block" }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(unknownAudience, "invalid_audience_token.hns"),
                "Unknown audience token must fail at parse time"
        );
    }

    @Test
    @DisplayName("ScriptExecutionContext evaluates event parameters and CombatContext preserves scoped metadata")
    public void testRuntimeEventParameterAndContextScoping() {
        String script = """
                combat_item {
                    local var result = ""
                    events {
                        onDefenseHit {
                            if (event.damage >= 10 && event.defenseElapsedTicks <= 7) {
                                result = "parry"
                            } else {
                                result = "block"
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(script, "runtime_params_test.hns");
        ScriptEventBlock hitBlock = parsed.eventBlocks().get("onDefenseHit");

        Map<String, Object> parryParams = Map.of(
                "damage", 12.5,
                "defenseElapsedTicks", 4,
                "customLabel", "perfect"
        );
        CombatContext combatContext = new CombatContext(null, null, null, null, null, parryParams);
        Assertions.assertFalse(combatContext.hasExplicitSubject());
        Assertions.assertEquals("perfect", combatContext.getParameter("customLabel"));

        ScriptExecutionContext execCtx = new ScriptExecutionContext(
                null, null, null, null, combatContext, "test", parryParams, null, null
        );
        hitBlock.execute(execCtx);
        Assertions.assertEquals("parry", execCtx.getVariable("result"));

        Map<String, Object> lateBlockParams = Map.of(
                "damage", 12.5,
                "defenseElapsedTicks", 15
        );
        ScriptExecutionContext lateCtx = new ScriptExecutionContext(
                null, null, null, null, combatContext, "test", lateBlockParams, null, null
        );
        hitBlock.execute(lateCtx);
        Assertions.assertEquals("block", lateCtx.getVariable("result"));

        JsonObject json = HnsExtensionInterpreter.interpret(script, "runtime_params_test.hns");
        Assertions.assertNotNull(json);

        String critScript = """
                combat_item {
                    local var matchedCrit = ""
                    events {
                        onAttackCrit {
                            if (event.critType == "riposte") {
                                matchedCrit = "riposte_branch"
                            } else if (event.critType == "headshot") {
                                matchedCrit = "headshot_branch"
                            } else {
                                matchedCrit = "other_crit"
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedCrit = HnsExtensionInterpreter.interpretScript(critScript, "crit_type_test.hns");
        ScriptEventBlock critBlock = parsedCrit.eventBlocks().get("onAttackCrit");
        Assertions.assertNotNull(critBlock);

        Map<String, Object> riposteParams = Map.of("critType", "riposte", "critMultiplier", 2.0, "isCrit", true);
        ScriptExecutionContext riposteCtx = new ScriptExecutionContext(null, null, null, null, null, "test", riposteParams, null, null);
        critBlock.execute(riposteCtx);
        Assertions.assertEquals("riposte_branch", riposteCtx.getVariable("matchedCrit"));

        Map<String, Object> headshotParams = Map.of("critType", "headshot", "critMultiplier", 1.75, "isCrit", true);
        ScriptExecutionContext headshotCtx = new ScriptExecutionContext(null, null, null, null, null, "test", headshotParams, null, null);
        critBlock.execute(headshotCtx);
        Assertions.assertEquals("headshot_branch", headshotCtx.getVariable("matchedCrit"));
    }

    @Test
    @DisplayName("Strict event.<param> namespace rejects unknown/read-only misuse and isolates bare variables")
    public void testEventNamespaceValidationAndIsolation() {
        String isolationScript = """
                combat_item {
                    local var damage = 0
                    local var bareResolved = false
                    local var prefixedResolved = false
                    events {
                        onDefenseHit {
                            if (damage > 5) {
                                bareResolved = true
                            } else {
                                bareResolved = false
                            }
                            if (event.isMelee && event.damage > 5) {
                                prefixedResolved = true
                            } else {
                                prefixedResolved = false
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsedIsolation = HnsExtensionInterpreter.interpretScript(isolationScript, "event_isolation_test.hns");
        Assertions.assertNotNull(parsedIsolation);
        ScriptEventBlock block = parsedIsolation.eventBlocks().get("onDefenseHit");

        Map<String, Object> params = Map.of("damage", 15.0, "isMelee", true);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null, null, "test", params, null, null);
        block.execute(ctx);
        Assertions.assertEquals(false, ctx.getVariable("bareResolved"), "Unprefixed variable must NOT read event parameters");
        Assertions.assertEquals(true, ctx.getVariable("prefixedResolved"), "Prefixed event.<param> must read event parameters");

        String atEventPrefixScript = """
                ability {
                    events {
                        onDefenseHit {
                            at event.defender {
                                playSound { sound = "hackersandslashers:player_parry" }
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedAtEvent = HnsExtensionInterpreter.interpretScript(atEventPrefixScript, "at_event_prefix.hns");
        Assertions.assertNotNull(parsedAtEvent);
        ScriptStatement.TargetScopeStatement scopeStmt = Assertions.assertInstanceOf(
                ScriptStatement.TargetScopeStatement.class,
                parsedAtEvent.eventBlocks().get("onDefenseHit").getStatements().get(0)
        );
        Assertions.assertEquals("defender", scopeStmt.targetParam());

        String unknownEventParam = """
                combat_item {
                    events {
                        onDefenseHit {
                            if (event.nonExistentParam) {
                                flag = true
                            }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(unknownEventParam, "unknown_event_param.hns"),
                "Unknown event.<param> on a registered event must fail at parse time"
        );

        String nonEntityTarget = """
                combat_item {
                    events {
                        onDefenseHit {
                            at event.damage {
                                applyFlinch { duration = 10 }
                            }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(nonEntityTarget, "non_entity_target.hns"),
                "Non-entity parameter in 'at' scope must fail at parse time"
        );

        String unknownTarget = """
                combat_item {
                    events {
                        onDefenseHit {
                            at nonexistentTarget {
                                applyFlinch { duration = 10 }
                            }
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(unknownTarget, "unknown_target.hns"),
                "Unknown target parameter in 'at' scope must fail at parse time"
        );

        String writeToEventParam = """
                combat_item {
                    events {
                        onDefenseHit {
                            event.damage = 0
                        }
                    }
                }
                """;
        Assertions.assertNull(
                HnsExtensionInterpreter.interpretScript(writeToEventParam, "readonly_event_write.hns"),
                "Assigning to read-only event.* namespace must fail at parse time"
        );
    }
}

