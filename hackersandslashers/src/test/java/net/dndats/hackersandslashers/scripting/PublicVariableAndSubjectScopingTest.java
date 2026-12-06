package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper.DamageModifierState;
import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.ast.ScriptStatement;
import net.dndats.hnscript.scripting.execution.PublicScriptRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.utils.FancyLogger;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Map;
import java.util.Set;

/**
 * Unit tests covering Java-style {@code private}/{@code public} variable visibility modifiers,
 * qualified cross-script reads/writes ({@code script_id.var_name}), immutability/privacy guards,
 * and Battleaxe passive ({@code brutal_strike}) + ultimate ({@code battleaxe_ultimate}) integration.
 */
public class PublicVariableAndSubjectScopingTest {

    @BeforeEach
    @AfterEach
    public void resetState() {
        PublicScriptRegistry.clear();
        FancyLogger.flushDatapackDiagnostics(null);
    }

    @Test
    @DisplayName("Parses public and private visibility modifiers with private as default and rejects invalid placements")
    public void testVisibilityModifiersParsingAndValidation() throws Exception {
        String validScript = """
                public static var PUB_CONST = 10
                private static var PRIV_CONST = 20
                static var DEFAULT_CONST = 30

                ability {
                    setup {
                        id = "testpack:visibility_probe"
                        type = "PASSIVE"
                        public param var pub_param = 60
                        private param var priv_param = 5
                        param var default_param = 7
                    }

                    public local var pub_counter = 0
                    private local var priv_counter = 1
                    local var default_counter = 2
                    public persistent var pub_persist = 4
                    public var pub_shorthand = 8

                    events {
                        onAttackHit {
                            local var scratch = pub_counter + PUB_CONST
                            if (scratch > 0) {
                                pub_counter += 1
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(validScript, "visibility_probe.hns");
        Assertions.assertEquals(
                Set.of("PUB_CONST", "pub_param", "pub_counter", "pub_persist", "pub_shorthand"),
                parsed.publicVariables(),
                "Only explicitly 'public'-prefixed declarations must be recorded as public"
        );
        Assertions.assertEquals(60, ((Number) parsed.abilityParameters().get("pub_param")).intValue());
        Assertions.assertEquals(5, ((Number) parsed.abilityParameters().get("priv_param")).intValue());
        Assertions.assertEquals(7, ((Number) parsed.abilityParameters().get("default_param")).intValue());

        String publicInsideEvent = """
                ability {
                    setup { id = "testpack:bad_pub_event" }
                    events {
                        onAttackHit {
                            public local var nope = 1
                        }
                    }
                }
                """;
        Assertions.assertThrows(
                HnsParseException.class,
                () -> HnsExtensionParser.parseScript(publicInsideEvent, "bad_pub_event.hns"),
                "Visibility modifiers must be rejected inside event blocks"
        );

        String multiDotIdent = """
                ability {
                    setup { id = "testpack:bad_multi_dot" }
                    local var out = 0
                    events {
                        onAttackHit {
                            out = a.b.c
                        }
                    }
                }
                """;
        Assertions.assertThrows(
                HnsParseException.class,
                () -> HnsExtensionParser.parseScript(multiDotIdent, "bad_multi_dot.hns"),
                "Nested multi-dot identifiers must be rejected"
        );

        String writeToLibrary = """
                ability {
                    setup { id = "testpack:bad_lib_write" }
                    events {
                        onAttackHit {
                            time.gameTime = 5
                        }
                    }
                }
                """;
        Assertions.assertThrows(
                HnsParseException.class,
                () -> HnsExtensionParser.parseScript(writeToLibrary, "bad_lib_write.hns"),
                "Assigning to a registered library namespace must fail at parse time"
        );
    }

    @Test
    @DisplayName("Cross-script qualified reads/writes enforce public visibility and static/param immutability")
    public void testCrossScriptPublicAccessAndPrivacyGuards() {
        String producerSrc = """
                public static var PUB_RATE = 0.5

                ability {
                    setup {
                        id = "testpack:producer_ability"
                        type = "PASSIVE"
                        public param var duration_ticks = 60
                        param var secret_cap = 3
                    }

                    public local var stacks = 0
                    local var secret_internal = 99
                }
                """;
        ParsedHnsScript producerParsed = HnsExtensionInterpreter.interpretScript(producerSrc, "producer_ability.hns");
        Assertions.assertNotNull(producerParsed);
        Ability producer = AbilityLoader.createAbility(
                producerParsed.rootObject(),
                producerParsed,
                ResourceLocation.fromNamespaceAndPath("testpack", "producer_ability")
        );
        PublicScriptRegistry.register(producer);

        String consumerSrc = """
                ability {
                    setup {
                        id = "testpack:consumer_ability"
                        type = "ACTIVE"
                    }

                    local var readStacks = -1
                    local var readDuration = -1
                    local var readRate = -1.0
                    local var readSecret = 123
                    local var readCap = 123

                    events {
                        onAbilityCast {
                            producer_ability.stacks += 2
                            testpack:producer_ability.stacks += 3
                            readStacks = producer_ability.stacks
                            readDuration = producer_ability.duration_ticks
                            readRate = producer_ability.PUB_RATE

                            // Privacy & immutability violations should fail cleanly and leave state intact
                            readSecret = producer_ability.secret_internal
                            readCap = producer_ability.secret_cap
                            producer_ability.secret_internal = 0
                            producer_ability.duration_ticks = 999
                        }
                    }
                }
                """;
        ParsedHnsScript consumerParsed = HnsExtensionInterpreter.interpretScript(consumerSrc, "consumer_ability.hns");
        Assertions.assertNotNull(consumerParsed);
        ScriptEventBlock castBlock = consumerParsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(castBlock);

        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null,
                null,
                null,
                null,
                null,
                "test_consumer",
                "testpack:consumer_ability",
                Map.of(),
                consumerParsed.staticVariables(),
                consumerParsed.initialLocalVariables(),
                consumerParsed.persistentVariables(),
                consumerParsed.publicVariables()
        );
        castBlock.execute(ctx);

        Assertions.assertEquals(5.0, ScriptExecutionContext.toDouble(ctx.getVariable("readStacks")), 0.001);
        Assertions.assertEquals(60.0, ScriptExecutionContext.toDouble(ctx.getVariable("readDuration")), 0.001);
        Assertions.assertEquals(0.5, ScriptExecutionContext.toDouble(ctx.getVariable("readRate")), 0.001);
        Assertions.assertNull(ctx.getVariable("readSecret"), "Private object local must return null to external callers");
        Assertions.assertNull(ctx.getVariable("readCap"), "Private param var must return null to external callers");
        Assertions.assertEquals(60.0, ScriptExecutionContext.toDouble(ctx.getQualifiedVariable("producer_ability", "duration_ticks")), 0.001);
        Assertions.assertEquals(99.0, ScriptExecutionContext.toDouble(producer.getInitialLocalVariables().get("secret_internal")), 0.001);
        Assertions.assertTrue(FancyLogger.hasPendingDatapackIssues(), "Privacy/immutability violations must record datapack diagnostics");
    }

    @Test
    @DisplayName("Battleaxe brutal_strike and battleaxe_ultimate scripts expose expected public contract and damage formula")
    public void testBattleaxeScriptsLoadAndQualifiedAstContract() throws Exception {
        ParsedHnsScript brutalParsed;
        try (InputStream stream = HackersAndSlashers.class.getResourceAsStream(
                "/data/hackersandslashers/scripts/abilities/brutal_strike.hns")) {
            Assertions.assertNotNull(stream, "brutal_strike.hns resource must exist");
            brutalParsed = HnsExtensionInterpreter.interpretScript(stream, "brutal_strike.hns");
        }
        Assertions.assertNotNull(brutalParsed);
        Assertions.assertEquals(
                Set.of("duration_ticks", "stacks", "last_hit_tick"),
                brutalParsed.publicVariables()
        );
        Ability brutalAbility = AbilityLoader.createAbility(
                brutalParsed.rootObject(),
                brutalParsed,
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "brutal_strike")
        );
        PublicScriptRegistry.register(brutalAbility);

        ParsedHnsScript ultParsed;
        try (InputStream stream = HackersAndSlashers.class.getResourceAsStream(
                "/data/hackersandslashers/scripts/ultimates/battleaxe/battleaxe_ultimate.hns")) {
            Assertions.assertNotNull(stream, "battleaxe_ultimate.hns resource must exist");
            ultParsed = HnsExtensionInterpreter.interpretScript(stream, "battleaxe_ultimate.hns");
        }
        Assertions.assertNotNull(ultParsed);
        ScriptEventBlock ultHitBlock = ultParsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(ultHitBlock, "battleaxe_ultimate must handle onAttackHit to consume Brutal Strike stacks");
        Assertions.assertFalse(ultHitBlock.getStatements().isEmpty());
        Assertions.assertInstanceOf(ScriptStatement.IfStatement.class, ultHitBlock.getStatements().get(0));

        // Verify PlayerScriptData isolation by scope & key for per-entity brutal_strike storage
        PlayerScriptData targetAData = new PlayerScriptData();
        PlayerScriptData targetBData = new PlayerScriptData();
        targetAData.setTransientVariable("hackersandslashers:brutal_strike", "stacks", 4.0);
        targetAData.setTransientVariable("hackersandslashers:brutal_strike", "last_hit_tick", 100.0);
        Assertions.assertEquals(4.0, targetAData.getVariable("hackersandslashers:brutal_strike", "stacks"));
        Assertions.assertFalse(targetBData.hasVariable("hackersandslashers:brutal_strike:stacks"));

        // Verify 0.25/stack multiplier math via DamageModifierState
        DamageModifierState dmgState = new DamageModifierState();
        dmgState.multiply(1.0 + 4.0 * 0.25);
        Assertions.assertEquals(20.0f, dmgState.applyTo(10.0f), 0.001f);
        DamageModificationHelper.DamageModifierState prev = DamageModificationHelper.pushAttackModifierScope(dmgState);
        try {
            DamageModificationHelper.applyModifyComboStepParams(
                    net.dndats.hnscript.scripting.ast.ActionParams.of(Map.of("damageMultiplier", 1.25))
            );
            Assertions.assertEquals(25.0f, dmgState.applyTo(10.0f), 0.001f);
        } finally {
            DamageModificationHelper.popAttackModifierScope(prev);
        }
    }
}
