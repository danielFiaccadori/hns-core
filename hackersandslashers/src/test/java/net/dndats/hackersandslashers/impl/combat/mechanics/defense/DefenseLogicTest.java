package net.dndats.hackersandslashers.impl.combat.mechanics.defense;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pure unit tests for base defense directional cone validation and post-mitigation energy cost calculation.
 */
public class DefenseLogicTest {

    @Test
    @DisplayName("isFrontalAttack accepts 180-degree frontal arc and rejects back, null, fall, and below-feet attacks")
    public void testDirectionalArcChecks() {
        Vec3 playerPos = new Vec3(0.0, 64.0, 0.0);
        Vec3 lookSouth = new Vec3(0.0, 0.0, 1.0); // Facing +Z

        Assertions.assertTrue(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(0.0, 64.0, 2.0), false),
                "Direct frontal attack should be blockable"
        );
        Assertions.assertTrue(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(2.0, 64.0, 0.01), false),
                "Attack just inside 180-degree frontal arc should be blockable"
        );
        Assertions.assertTrue(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(0.0, 63.6, 1.8), false),
                "Slightly lower enemy standing in front on stairs/slopes should be blockable"
        );

        Assertions.assertFalse(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(0.0, 64.0, -2.0), false),
                "Attack from behind must not be blocked"
        );
        Assertions.assertFalse(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(0.0, 63.0, 0.1), false),
                "Attack originating directly beneath the player must not be blocked"
        );
        Assertions.assertFalse(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, new Vec3(0.0, 64.0, 2.0), true),
                "Fall damage must never be blocked"
        );
        Assertions.assertFalse(
                DefenseManager.isFrontalAttack(playerPos, lookSouth, null, false),
                "Non-directional damage without a source position must not be blocked"
        );
    }

    @Test
    @DisplayName("applyPostArmorMitigation reduces energy cost via Resistance effect and Protection enchantments")
    public void testPostArmorMitigationMath() {
        float baseAfterArmor = 10.0f;

        Assertions.assertEquals(
                10.0f,
                DefenseManager.applyPostArmorMitigation(baseAfterArmor, 0.0f, -1, false, false),
                0.001f
        );
        Assertions.assertEquals(
                8.0f,
                DefenseManager.applyPostArmorMitigation(baseAfterArmor, 0.0f, 0, false, false),
                0.001f,
                "Resistance I reduces incoming damage (and energy cost) by 20%"
        );
        Assertions.assertEquals(
                6.0f,
                DefenseManager.applyPostArmorMitigation(baseAfterArmor, 0.0f, 1, false, false),
                0.001f,
                "Resistance II reduces incoming damage (and energy cost) by 40%"
        );
        Assertions.assertEquals(
                0.0f,
                DefenseManager.applyPostArmorMitigation(baseAfterArmor, 0.0f, 4, false, false),
                0.001f,
                "Resistance V negates damage and energy cost completely"
        );
        Assertions.assertEquals(
                10.0f,
                DefenseManager.applyPostArmorMitigation(baseAfterArmor, 10.0f, 1, true, true),
                0.001f,
                "Damage sources bypassing effects/enchantments keep unmitigated cost"
        );

        float afterProtectionAndResistance = DefenseManager.applyPostArmorMitigation(10.0f, 10.0f, 0, false, false);
        Assertions.assertTrue(
                afterProtectionAndResistance < 8.0f && afterProtectionAndResistance > 0.0f,
                "Combined Resistance and Protection should further lower the energy cost"
        );
    }
}

