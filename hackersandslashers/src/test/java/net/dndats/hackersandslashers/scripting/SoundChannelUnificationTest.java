package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.api.HnsBootstrapManager;
import net.dndats.hnscript.assets.AssetLoader;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;
import java.util.function.Function;

/**
 * Verifies unified HnScript sound resolution across FightStyle steps (declarative swing/impact blocks,
 * shorthand string entries, Base64 .ogg payloads, and script-relative .ogg files).
 */
public class SoundChannelUnificationTest {

    @Test
    @DisplayName("FightStyle combo steps resolve script-relative .ogg and inline Base64 sounds uniformly")
    public void testFightStyleSoundResolution() {
        HnsBootstrapManager.ensureBootstrapped();

        byte[] fakeOgg1 = new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x01, 0x02, 0x03, 0x04};
        byte[] fakeOgg2 = new byte[]{'O', 'g', 'g', 'S', 0x00, 0x02, 0x0A, 0x0B, 0x0C, 0x0D};
        String base64Ogg2 = "data:audio/ogg;base64," + Base64.getEncoder().encodeToString(fakeOgg2);

        ResourceLocation expectedSwingOgg = ResourceLocation.fromNamespaceAndPath(
                "myweapon", "scripts/fightstyles/battleaxe/custom_axe_swing.ogg"
        );
        Function<ResourceLocation, byte[]> resolver = loc -> expectedSwingOgg.equals(loc) ? fakeOgg1 : null;
        ResourceHelper.registerFallbackByteResolver(resolver);
        try {
            String styleSource = """
                    fightstyle {
                        setup {
                            weaponCategory = "MELEE"
                            weaponStyle = "BATTLEAXE"
                            handedness = "TWO_HANDED"
                            stances {
                                onIdle = "hackersandslashers:hns_axe_idle"
                            }
                            moveset {
                                "hackersandslashers:hns_weapon_attack_event" {
                                    oneHanded = [
                                        {
                                            attack = "hackersandslashers:hnsattack_axe_hit"
                                            hitType = "SLASH"
                                            sounds {
                                                swing = [
                                                    {
                                                        sound = "custom_axe_swing.ogg"
                                                        pitch = 0.95
                                                        volume = 1.15
                                                    }
                                                ]
                                                impact = [
                                                    "%s"
                                                ]
                                            }
                                        },
                                        {
                                            attack = "hackersandslashers:hnsattack_axe_hit"
                                            attack_sound = "custom_axe_swing.ogg"
                                        }
                                    ]
                                }
                            }
                        }
                    }
                    """.formatted(base64Ogg2);

            String filePath = "myweapon:scripts/fightstyles/battleaxe/battleaxe.hns";
            ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(styleSource, filePath);
            FightStyle style = HnsObjectSchema.of(FightStyle.class).fromParsedScript(parsed);

            Assertions.assertNotNull(style);
            List<WeaponComboStep> steps = style.moveset.actions.get("hackersandslashers:hns_weapon_attack_event").oneHanded;
            Assertions.assertEquals(2, steps.size());

            SoundLayer swing0 = steps.get(0).sounds.get("swing").get(0);
            Assertions.assertEquals("myweapon:scripts/fightstyles/battleaxe/custom_axe_swing", swing0.sound);
            Assertions.assertEquals(0.95f, swing0.pitch, 0.001f);
            Assertions.assertEquals(1.15f, swing0.volume, 0.001f);

            SoundLayer impact0 = steps.get(0).sounds.get("impact").get(0);
            Assertions.assertTrue(impact0.sound.startsWith("myweapon:inline_sound_"));
            Assertions.assertArrayEquals(fakeOgg2, AssetLoader.INSTANCE.getSound(ResourceLocation.parse(impact0.sound)));

            SoundLayer swing1 = steps.get(1).sounds.get("swing").get(0);
            Assertions.assertEquals("myweapon:scripts/fightstyles/battleaxe/custom_axe_swing", swing1.sound);
        } finally {
            ResourceHelper.unregisterFallbackByteResolver(resolver);
        }
    }
}
