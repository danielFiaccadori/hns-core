package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class FightStyleHelper {

    private FightStyleHelper() {
    }

    @Nullable
    public static CombatItem resolveEffectiveMainStats(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        ItemStack mainHand = player.getMainHandItem();
        CombatItem mainOverride = ItemHelper.resolveScriptStats(mainHand, player);
        return resolveEffectiveStats(player, mainHand, mainOverride);
    }

    @Nullable
    public static CombatItem resolveEffectiveStats(
            @Nullable Player player,
            @Nullable ItemStack mainHand,
            @Nullable CombatItem rawMainStats
    ) {
        if (rawMainStats == null) {
            return null;
        }
        if (player != null && FightStyleManager.hasRedirectedStyle(player)) {
            return rawMainStats;
        }
        return SynergyHelper.resolveEffectivePairedStats(mainHand, rawMainStats);
    }

    @Nullable
    public static StancesData resolveEffectiveMainStances(@Nullable Player player) {
        CombatItem effective = resolveEffectiveMainStats(player);
        return effective != null ? effective.stances : null;
    }

    public static boolean isDualWielding(@Nullable Player player) {
        return SynergyHelper.isDualWielding(player);
    }

    public static List<WeaponComboStep> getBasicAttackSteps(@Nullable CombatItem stats) {
        if (stats == null || stats.moveset == null || stats.moveset.onBasicAttack == null) {
            return Collections.emptyList();
        }
        return stats.moveset.onBasicAttack;
    }

    @Nullable
    public static WeaponComboStep resolveCurrentBasicStep(@Nullable Player player, @Nullable CombatItem effectiveOverride) {
        if (player == null) {
            return null;
        }
        List<WeaponComboStep> attackList = getBasicAttackSteps(effectiveOverride);
        if (attackList.isEmpty()) {
            return null;
        }
        int comboIndex = Math.max(0, PlayerHelper.getComboIndex(player));
        return attackList.get(comboIndex % attackList.size());
    }
}
