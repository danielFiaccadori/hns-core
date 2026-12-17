package net.dndats.hnscript;

import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.api.HnsEventBinding;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsEvent;
import net.dndats.hnscript.api.annotations.HnsObject;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.api.annotations.HnsProperty;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.events.ScriptEventRegistry;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.ScriptActionRegistry;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class HnsErgonomicApiTest {

    @HnsObject(value = "spell", events = {"onCast", "onEnd"})
    public static class TestSpell extends ScriptableObject {
        @HnsProperty(value = "healAmount", scope = PropertyScope.SETUP_ONLY)
        public double healAmount = 4.0;
    }

    @HnsEvent(domain = "ritual", aliases = {"onRitual"}, params = {"multiplier"})
    public record RitualCastEvent(Player player, double power) implements HnsEventBinding {
        @Override
        public Player getEventPlayer() {
            return this.player;
        }

        @Override
        public Map<String, Object> toEventParams() {
            return Map.of("power", this.power);
        }
    }

    @HnsObject(value = "ritual_scroll")
    public static class TestRitualScroll extends ScriptableObject {
        @HnsProperty(value = "baseBonus", scope = PropertyScope.SETUP_ONLY)
        public double baseBonus = 2.0;
    }

    public static final class CaptureActions {
        static final AtomicReference<Double> CAPTURED_HEAL = new AtomicReference<>(0.0);
        static final AtomicBoolean END_FIRED = new AtomicBoolean(false);
        static final AtomicReference<Double> CAPTURED_RITUAL_POWER = new AtomicReference<>(0.0);

        @HnsAction("captureHeal")
        public static void captureHeal(@HnsParam("amount") double amount) {
            CAPTURED_HEAL.set(amount);
        }

        @HnsAction("markSpellEnd")
        public static void markEnd() {
            END_FIRED.set(true);
        }

        @HnsAction("captureRitual")
        public static void captureRitual(@HnsParam("total") double total) {
            CAPTURED_RITUAL_POWER.set(total);
        }
    }

    @Test
    @DisplayName("@HnsEvent, @HnsObject.events, ScriptableObject.fire(), and core actions work without HnsEngineBootstrap")
    public void testZeroBootstrapErgonomicWorkflow() {
        CaptureActions.CAPTURED_HEAL.set(0.0);
        CaptureActions.END_FIRED.set(false);
        CaptureActions.CAPTURED_RITUAL_POWER.set(0.0);

        HnsAnnotationManager.registerAnnotatedClass(
                TestSpell.class,
                RitualCastEvent.class,
                TestRitualScroll.class,
                CaptureActions.class
        );
        HnsBootstrapManager.ensureBootstrapped();

        for (String coreAction : new String[]{
                "heal", "igniteTarget", "applyEffect",
                "spawnParticle", "spawnSingleParticle", "spawnParticleShape", "playSound"
        }) {
            Assertions.assertTrue(
                    ScriptActionRegistry.isRegistered(coreAction),
                    "Core action missing: " + coreAction
            );
        }

        Assertions.assertEquals("scripts/spells", HnsObjectSchema.of(TestSpell.class).getDirectory());
        Assertions.assertNotNull(ScriptEventRegistry.resolveByAlias("onCast"));
        Assertions.assertNotNull(ScriptEventRegistry.resolveByAlias("onEnd"));
        Assertions.assertNotNull(ScriptEventRegistry.resolveByAlias("onRitual"));

        String spellScript = """
                spell {
                    setup {
                        id = "test:healing_wave"
                        healAmount = 12.5
                    }
                    events {
                        onCast {
                            captureHeal {
                                amount = event.healAmount
                            }
                        }
                        onEnd {
                            markSpellEnd {}
                        }
                    }
                }
                """;
        ParsedHnsScript parsedSpell = HnsExtensionInterpreter.interpretScript(spellScript, "healing_wave.hns");
        TestSpell spell = HnsObjectSchema.of(TestSpell.class)
                .fromParsedScript(parsedSpell, ResourceLocation.fromNamespaceAndPath("test", "healing_wave"));

        spell.fire("onCast", (Player) null);
        Assertions.assertEquals(12.5, CaptureActions.CAPTURED_HEAL.get(), 1.0E-4);
        Assertions.assertFalse(CaptureActions.END_FIRED.get(), "onEnd must not fire when firing onCast");

        spell.fire("onEnd", (Player) null);
        Assertions.assertTrue(CaptureActions.END_FIRED.get());

        String ritualScript = """
                ritual_scroll {
                    setup {
                        id = "test:sun_ritual"
                        baseBonus = 3.5
                    }
                    events {
                        onRitual {
                            captureRitual {
                                total = event.power + event.baseBonus
                            }
                        }
                    }
                }
                """;
        ParsedHnsScript parsedRitual = HnsExtensionInterpreter.interpretScript(ritualScript, "sun_ritual.hns");
        TestRitualScroll scroll = HnsObjectSchema.of(TestRitualScroll.class)
                .fromParsedScript(parsedRitual, ResourceLocation.fromNamespaceAndPath("test", "sun_ritual"));

        scroll.fire(new RitualCastEvent(null, 6.5));
        Assertions.assertEquals(10.0, CaptureActions.CAPTURED_RITUAL_POWER.get(), 1.0E-4);
    }
}
