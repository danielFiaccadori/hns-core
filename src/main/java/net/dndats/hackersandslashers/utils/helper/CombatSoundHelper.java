package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.WeaponMaterial;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Utility helper class responsible for resolving fallback combat sound effects (e.g. swings, thrusts).
 */
public class CombatSoundHelper {

    private static final String[] THRUST_FALLBACK_SOUNDS = {
            "hackersandslashers:thrust1",
            "hackersandslashers:thrust2",
            "hackersandslashers:thrust3"
    };

    /**
     * Resolves fallback swing sounds when neither the MoveDefinition nor the WeaponComboStep specifies custom swing/release sounds.
     *
     * @param player     The attacking player.
     * @param attackItem The item stack used in the attack.
     * @param move       The current move definition (if any).
     * @param moveId     The move identifier string.
     * @return List of fallback SoundLayer objects to play.
     */
    public static List<SoundLayer> getFallbackSwingSounds(Player player, ItemStack attackItem, MoveDefinition move, String moveId) {
        List<SoundLayer> fallbackSounds = new ArrayList<>();

        if (player != null && (player.isInWater() || player.isInLava())) {
            fallbackSounds.add(new SoundLayer("hackersandslashers:underwater_swing", 1.0f, 1.0f));
            return fallbackSounds;
        }

        boolean isThrust = (move != null && move.hitType == HitType.THRUST)
                || (moveId != null && moveId.toLowerCase().contains("thrust"));

        if (isThrust) {
            int index = player != null ? player.getRandom().nextInt(THRUST_FALLBACK_SOUNDS.length)
                    : ThreadLocalRandom.current().nextInt(THRUST_FALLBACK_SOUNDS.length);
            fallbackSounds.add(new SoundLayer(THRUST_FALLBACK_SOUNDS[index], 1.0f, 1.0f));
            return fallbackSounds;
        }

        WeaponMaterial mat = ItemHelper.getWeaponMaterial(attackItem);
        WeaponWeight weight = ItemHelper.getWeaponWeight(player, attackItem);
        String swingSound;

        if (mat == WeaponMaterial.WOOD) {
            if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:wooden_light_swing";
            else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:wooden_medium_swing";
            else swingSound = "hackersandslashers:wooden_heavy_swing";
        } else {
            if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:metal_light_swing";
            else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:metal_medium_swing";
            else swingSound = "hackersandslashers:metal_heavy_swing";
        }

        fallbackSounds.add(new SoundLayer("hackersandslashers:base_whoosh", 1.0f, 1.0f));
        fallbackSounds.add(new SoundLayer(swingSound, 1.0f, 1.0f));
        return fallbackSounds;
    }
}
