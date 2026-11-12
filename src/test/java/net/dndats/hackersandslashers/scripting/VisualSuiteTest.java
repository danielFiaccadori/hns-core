package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.ast.ScriptEventBlock;
import net.dndats.hackersandslashers.scripting.parser.HnsExtensionParser;
import net.dndats.hackersandslashers.scripting.parser.ParsedHnsScript;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

public class VisualSuiteTest {

    private final UUID testUuid = UUID.randomUUID();

    @BeforeEach
    public void setup() {
        FightStyleManager.clearPlayer(testUuid);
    }

    @Test
    @DisplayName("Verify that FightStyleManager strictly enforces Depth-1 lock on style redirections")
    public void testFightStyleManagerDepth1Lock() {
        ResourceLocation styleA = ResourceLocation.parse("fannamod:katana_awakened");
        ResourceLocation styleB = ResourceLocation.parse("fannamod:katana_void");

        // 1. Initial redirection succeeds
        boolean firstApplied = FightStyleManager.setRedirectedStyle(testUuid, styleA);
        Assertions.assertTrue(firstApplied, "Initial redirection should succeed");
        Assertions.assertTrue(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // 2. Second redirection is rejected by Depth-1 safety lock
        boolean secondApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertFalse(secondApplied, "Second redirection must be rejected by Depth-1 lock");
        Assertions.assertEquals(styleA, FightStyleManager.getRedirectedStyle(testUuid));

        // 3. Clear redirection unlocks the player
        FightStyleManager.clearPlayer(testUuid);
        Assertions.assertFalse(FightStyleManager.hasRedirectedStyle(testUuid));
        Assertions.assertNull(FightStyleManager.getRedirectedStyle(testUuid));

        // 4. Now a new redirection can be set
        boolean thirdApplied = FightStyleManager.setRedirectedStyle(testUuid, styleB);
        Assertions.assertTrue(thirdApplied, "Redirection should succeed after clearing previous one");
        Assertions.assertEquals(styleB, FightStyleManager.getRedirectedStyle(testUuid));
    }

    @Test
    @DisplayName("Verify that HnScript parses visual suite actions and redirection statements")
    public void testParseVisualSuiteStatements() throws Exception {
        String script = """
                ultimate {
                    id = "fannamod:fate_sealed"
                    duration = 80
                    
                    events {
                        onAbilityCast {
                            spawnParticleShape {
                                shape = "line"
                                particle = "minecraft:sweep_attack"
                                length = 12.0
                                density = 24
                                offset = [0.0, 0.2, 0.0]
                            }
                            spawnSingleParticle {
                                particle = "minecraft:flash"
                                count = 1
                            }
                            spawnVfxEntity {
                                model = "fannamod:ground_slash"
                                animation = "fannamod:slash_burst"
                                duration = 40
                                scale = 1.5
                                damage = 20.0
                                radius = 4.0
                                pull = true
                            }
                            redirectFightstyle {
                                style = "fannamod:katana_awakened"
                            }
                        }
                        onAbilityEnd {
                            resetFightstyle {}
                        }
                    }
                }
                """;

        ParsedHnsScript parsed = HnsExtensionParser.parseScript(script, "fate_sealed.hns");
        Assertions.assertNotNull(parsed);
        Assertions.assertEquals("ultimate", parsed.rootType());
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityCast"));
        Assertions.assertTrue(parsed.eventBlocks().containsKey("onAbilityEnd"));

        ScriptEventBlock castBlock = parsed.eventBlocks().get("onAbilityCast");
        Assertions.assertNotNull(castBlock);
        Assertions.assertEquals(4, castBlock.getStatements().size());

        ScriptEventBlock endBlock = parsed.eventBlocks().get("onAbilityEnd");
        Assertions.assertNotNull(endBlock);
        Assertions.assertEquals(1, endBlock.getStatements().size());
    }
}
