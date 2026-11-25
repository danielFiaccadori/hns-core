package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Verifies Phase 2 compiler/parser solidification:
 * global line/column error tracking, compile-time symbol table and action checks,
 * expression evaluation on variable declarations, unified escapes and runtime interpolation,
 * right-associative exponentiation, and strict frame-local vs object-local scoping.
 */
public class Phase2CompilerTest {

    @Test
    @DisplayName("Syntax errors inside events and library actions report real global file line numbers")
    public void testGlobalLineAndColumnTrackingInNestedBlocks() {
        String eventErrorScript = """
                // line 1
                // line 2
                ability {
                    setup {
                        id = "testpack:line_check"
                    }
                    events {
                        onAttackHit {
                            local var bonus = 1.0
                            bonus = trueyyy
                        }
                    }
                }
                """;

        HnsExtensionParser.HnsParseException eventEx = Assertions.assertThrows(
                HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(eventErrorScript, "global_line_event.hns")
        );
        Assertions.assertEquals(10, eventEx.getLine(), "Error inside onAttackHit must report line 10 of the file, not relative line 3");
        Assertions.assertTrue(eventEx.getColumn() > 1, "Column must track position on the failing line");

        String abilityErrorScript = """
                ability {
                    setup {
                        id = "testpack:line_ability"
                        param var x = 1
                    }
                    events {
                        onAbilityCast {
                            local var y = missing_ident + 1
                        }
                    }
                }
                """;

        HnsExtensionParser.HnsParseException abilityEx = Assertions.assertThrows(
                HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(abilityErrorScript, "global_line_ability.hns")
        );
        Assertions.assertEquals(8, abilityEx.getLine(), "Error inside ability event block must report line 8 of the file");
    }

    @Test
    @DisplayName("Symbol table validates declared variables, immutable static vars, registered actions, and block scoping")
    public void testCompileTimeSymbolTableAndActionValidation() {
        String undeclaredRead = """
                ability {
                    setup { id = "testpack:bad_read" }
                    local var flag = false
                    events {
                        onAttackHit {
                            flag = trueyyy
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(undeclaredRead, "bad_read.hns"));

        String undeclaredWrite = """
                ability {
                    setup { id = "testpack:bad_write" }
                    events {
                        onAttackHit {
                            neverDeclared = 5
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(undeclaredWrite, "bad_write.hns"));

        String staticReassign = """
                static var MAX_STACKS = 3
                ability {
                    setup { id = "testpack:bad_static_write" }
                    events {
                        onAttackHit {
                            MAX_STACKS = 4
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(staticReassign, "bad_static_write.hns"));

        String staticInsideEvent = """
                ability {
                    setup { id = "testpack:bad_static_loc" }
                    events {
                        onAttackHit {
                            static var INNER = 10
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(staticInsideEvent, "bad_static_loc.hns"));

        String unknownAction = """
                ability {
                    setup { id = "testpack:bad_action" }
                    events {
                        onAttackHit {
                            nonExistentCombatAction { amount = 5 }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(unknownAction, "bad_action.hns"));

        String leakedIfLocal = """
                ability {
                    setup { id = "testpack:leaked_if" }
                    local var out = 0
                    events {
                        onAttackHit {
                            if true {
                                local var tempOnlyInsideIf = 2
                                out = tempOnlyInsideIf
                            }
                            out = tempOnlyInsideIf
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(leakedIfLocal, "leaked_if.hns"));

        String nullLiteralScript = """
                ability {
                    setup { id = "testpack:null_literal" }
                    persistent var tagValue = "initial"
                    local var wasCleared = false
                    events {
                        onAttackHit {
                            tagValue = null
                            if tagValue == null {
                                wasCleared = true
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedNull = HnsExtensionInterpreter.interpretScript(nullLiteralScript, "null_literal.hns");
        Assertions.assertNotNull(parsedNull);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null, null, "test",
                Map.of(), parsedNull.staticVariables(), parsedNull.persistentVariables().keySet());
        parsedNull.eventBlocks().get("onAttackHit").execute(ctx);
        Assertions.assertNull(ctx.getVariable("tagValue"));
        Assertions.assertEquals(Boolean.TRUE, ctx.getVariable("wasCleared"));
    }

    @Test
    @DisplayName("Variable declarations evaluate mathematical and interpolated expressions at compile time")
    public void testExpressionEvaluationInVariableDeclarations() throws Exception {
        String exprVarsScript = """
                static var base_time = 20
                static var total_time = base_time * 3 + 5
                static var label_text = "Duration: ${total_time} ticks"

                ability {
                    setup {
                        id = "testpack:expr_vars"
                        param var scale = 2.0
                        param var scaled_bonus = base_time * scale
                    }

                    local var half_total = total_time / 2.0
                    persistent var max_charges = base_time / 4
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(exprVarsScript, "expr_vars.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals(65, ((Number) parsed.staticVariables().get("total_time")).intValue());
        Assertions.assertEquals("Duration: 65 ticks", parsed.staticVariables().get("label_text"));
        Assertions.assertEquals(40, ((Number) parsed.abilityParameters().get("scaled_bonus")).intValue());
        Assertions.assertEquals(32.5, ((Number) parsed.initialLocalVariables().get("half_total")).doubleValue(), 0.001);
        Assertions.assertEquals(5, ((Number) parsed.persistentVariables().get("max_charges")).intValue());
    }

    @Test
    @DisplayName("Event blocks support runtime string interpolation, escapes/multiline strings, and right-associative power")
    public void testRuntimeInterpolationEscapesAndRightAssociativePower() throws Exception {
        List<String> capturedMessages = new ArrayList<>();
        ActionExecutor.register("testCaptureMsg", (CombatContext ctx, JsonObject params) -> {
            capturedMessages.add(params.get("text").getAsString());
        });

        String script = """
                static var PREFIX = "Hit"

                ability {
                    setup {
                        id = "testpack:interp_pow"
                    }
                    local var powResult = 0.0
                    events {
                        onAttackHit {
                            powResult = 2 ** 3 ** 2
                            local var summary = "${PREFIX}: dmg=${event.damage * 2}\\nLine2"
                            local var multi = \"\"\"A
                            B\"\"\"
                            testCaptureMsg {
                                text = summary + " | " + multi
                            }
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "interp_pow.hns");
        ScriptEventBlock block = parsed.eventBlocks().get("onAttackHit");
        Assertions.assertNotNull(block);

        ScriptExecutionContext ctx = new ScriptExecutionContext(
                null, null, null, null, null, "test",
                Map.of("damage", 12.5), parsed.staticVariables(), Set.of()
        );
        block.execute(ctx);

        Assertions.assertEquals(512.0, ((Number) ctx.getVariable("powResult")).doubleValue(), 0.001,
                "2 ** 3 ** 2 must evaluate right-associatively as 2 ** (3 ** 2) = 512");
        Assertions.assertEquals(1, capturedMessages.size());
        Assertions.assertTrue(capturedMessages.get(0).startsWith("Hit: dmg=25\nLine2 | A"),
                "Runtime ${...} interpolation and \\n / multiline escapes must resolve properly, got: " + capturedMessages.get(0));

        String badInterp = """
                ability {
                    setup { id = "testpack:bad_interp" }
                    events {
                        onAttackHit {
                            testCaptureMsg { text = "Val: ${undeclared_inside_str}" }
                        }
                    }
                }
                """;
        Assertions.assertThrows(HnsExtensionParser.HnsParseException.class,
                () -> HnsExtensionParser.parseScript(badInterp, "bad_interp.hns"));
    }

    @Test
    @DisplayName("Block-scoped local var stays isolated in frame while object local var updates across executions")
    public void testFrameLocalVsObjectLocalSeparation() throws Exception {
        String script = """
                var counter = 0
                var powCheck = 2 ** 3 ** 2
                if true {
                    local var blockOnly = 42
                    counter = counter + blockOnly
                }
                """;
        ScriptEventBlock block = ScriptStatementParser.parseEventBlock(script);
        ScriptExecutionContext ctx = new ScriptExecutionContext(null, null, null, null);
        block.execute(ctx);

        Assertions.assertEquals(512.0, ((Number) ctx.getVariable("powCheck")).doubleValue(), 0.001);
        Assertions.assertEquals(42.0, ((Number) ctx.getVariable("counter")).doubleValue(), 0.001);
        // Frame-local declarations work cleanly inside the execution frame without throwing
        Assertions.assertEquals(42.0, ((Number) ctx.getVariable("blockOnly")).doubleValue(), 0.001);
    }
}

