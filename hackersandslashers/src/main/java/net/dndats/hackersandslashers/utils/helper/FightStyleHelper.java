package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyleOverrideData;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetData;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Centralizes bidirectional {@code withOffhand} fight-style pair resolution, stance/moveset merging,
 * and shared combo step lookup helpers.
 */
public final class FightStyleHelper {

    public static final String EMPTY_HAND_KEY = "empty";

    /**
     * Matched pair override along with whether it was resolved reciprocally from the offhand's
     * {@code withOffhand} table (requiring {@code RIGHT <-> LEFT} handedness mirroring).
     */
    public record ResolvedPair(FightStyleOverrideData override, boolean swappedHands) {
    }

    private FightStyleHelper() {
    }

    /**
     * Resolves the effective main-hand {@link CombatItem} statistics for {@code player},
     * including active style redirections and any matching bidirectional {@code withOffhand} pair override.
     */
    @Nullable
    public static CombatItem resolveEffectiveMainStats(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        CombatItem mainOverride = ItemHelper.resolveScriptStats(mainHand, player);
        if (mainOverride == null) {
            return null;
        }
        CombatItem offOverride = offHand.isEmpty() ? null : ItemHelper.resolveScriptStats(offHand, player);
        return resolveEffectiveStats(player, mainOverride, offHand, offOverride);
    }

    /**
     * Applies any matching {@code withOffhand} pair override onto {@code mainOverride}.
     */
    @Nullable
    public static CombatItem resolveEffectiveStats(
            @Nullable Player player,
            @Nullable CombatItem mainOverride,
            @Nullable ItemStack offHand,
            @Nullable CombatItem offOverride
    ) {
        return resolveEffectiveStats(player, mainOverride, offHand == null || offHand.isEmpty(), offOverride);
    }

    /**
     * Applies any matching {@code withOffhand} pair override onto {@code mainOverride}.
     */
    @Nullable
    public static CombatItem resolveEffectiveStats(
            @Nullable Player player,
            @Nullable CombatItem mainOverride,
            boolean offhandEmpty,
            @Nullable CombatItem offOverride
    ) {
        if (mainOverride == null) {
            return null;
        }
        ResolvedPair pair = findOffhandPair(player, mainOverride, offhandEmpty, offOverride);
        return applyPairOverride(mainOverride, pair);
    }

    /**
     * Resolves effective {@link StancesData} for {@code player}, factoring in any {@code withOffhand} stance overrides.
     */
    @Nullable
    public static StancesData resolveEffectiveMainStances(@Nullable Player player) {
        CombatItem effective = resolveEffectiveMainStats(player);
        return effective != null ? effective.stances : null;
    }

    /**
     * Resolves a bidirectional {@code withOffhand} match between {@code mainOverride} and {@code offHand}/{@code offOverride}:
     * <ol>
     *   <li>Direct match on {@code mainOverride.withOffhand} ({@code "empty"} when offhand is empty, else {@code fightstyle} ID with {@code :}, else {@code weaponStyle}).</li>
     *   <li>Reciprocal match on {@code offOverride.withOffhand} against {@code mainOverride} (with {@code swappedHands = true}), skipped while a style redirection is active.</li>
     * </ol>
     */
    @Nullable
    public static ResolvedPair findOffhandPair(
            @Nullable Player player,
            @Nullable CombatItem mainOverride,
            @Nullable ItemStack offHand,
            @Nullable CombatItem offOverride
    ) {
        return findOffhandPair(player, mainOverride, offHand == null || offHand.isEmpty(), offOverride);
    }

    /**
     * Resolves a bidirectional {@code withOffhand} match between {@code mainOverride} and {@code offOverride}:
     * <ol>
     *   <li>Direct match on {@code mainOverride.withOffhand} ({@code "empty"} when offhand is empty, else {@code fightstyle} ID with {@code :}, else {@code weaponStyle}).</li>
     *   <li>Reciprocal match on {@code offOverride.withOffhand} against {@code mainOverride} (with {@code swappedHands = true}), skipped while a style redirection is active.</li>
     * </ol>
     */
    @Nullable
    public static ResolvedPair findOffhandPair(
            @Nullable Player player,
            @Nullable CombatItem mainOverride,
            boolean offhandEmpty,
            @Nullable CombatItem offOverride
    ) {
        if (mainOverride == null) {
            return null;
        }

        if (mainOverride.withOffhand != null && !mainOverride.withOffhand.isEmpty()) {
            FightStyleOverrideData direct = offhandEmpty
                    ? findEmptyOverride(mainOverride.withOffhand)
                    : findPartnerOverride(mainOverride.withOffhand, offOverride);
            if (direct != null) {
                return new ResolvedPair(direct, false);
            }
        }

        boolean redirected = player != null && FightStyleManager.hasRedirectedStyle(player);
        if (!offhandEmpty && !redirected && offOverride != null
                && offOverride.withOffhand != null && !offOverride.withOffhand.isEmpty()) {
            FightStyleOverrideData reciprocal = findPartnerOverride(offOverride.withOffhand, mainOverride);
            if (reciprocal != null) {
                return new ResolvedPair(reciprocal, true);
            }
        }

        return null;
    }

    /**
     * Merges a resolved {@link ResolvedPair} override onto a base {@link CombatItem}.
     */
    @Nullable
    public static CombatItem applyPairOverride(@Nullable CombatItem base, @Nullable ResolvedPair pair) {
        if (base == null || pair == null || pair.override() == null) {
            return base;
        }
        CombatItem effective = base.mergeWith(base);
        FightStyleOverrideData override = pair.override();

        if (override.stances != null) {
            effective.stances = base.stances != null
                    ? override.stances.mergeWith(base.stances)
                    : override.stances;
        }

        if (override.moveset != null && !override.moveset.isEmpty()) {
            MovesetData pairMoveset = pair.swappedHands()
                    ? override.moveset.copyWithSwappedHands()
                    : override.moveset;
            effective.moveset = base.moveset != null
                    ? pairMoveset.mergeWith(base.moveset)
                    : pairMoveset;
        }

        return effective;
    }

    /**
     * Returns {@code true} when {@code player} holds a non-empty offhand participating in a paired style
     * or sharing the main hand's {@code weaponStyle}.
     */
    public static boolean isDualWielding(@Nullable Player player) {
        if (player == null || player.getOffhandItem().isEmpty()) {
            return false;
        }
        CombatItem mainOverride = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
        CombatItem offOverride = ItemHelper.resolveScriptStats(player.getOffhandItem(), player);
        if (findOffhandPair(player, mainOverride, player.getOffhandItem(), offOverride) != null) {
            return true;
        }
        return ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
    }

    /**
     * Returns the basic attack step list from {@code stats}, or an empty list if none are defined.
     */
    public static List<WeaponComboStep> getBasicAttackSteps(@Nullable CombatItem stats) {
        if (stats == null || stats.moveset == null || stats.moveset.onBasicAttack == null) {
            return Collections.emptyList();
        }
        return stats.moveset.onBasicAttack;
    }

    /**
     * Resolves the active basic attack step for {@code player}'s current combo index.
     */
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

    @Nullable
    private static FightStyleOverrideData findEmptyOverride(Map<String, FightStyleOverrideData> table) {
        for (Map.Entry<String, FightStyleOverrideData> entry : table.entrySet()) {
            if (entry.getKey() != null && EMPTY_HAND_KEY.equalsIgnoreCase(entry.getKey().trim())) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Nullable
    private static FightStyleOverrideData findPartnerOverride(
            Map<String, FightStyleOverrideData> table,
            @Nullable CombatItem partner
    ) {
        if (partner == null || table == null || table.isEmpty()) {
            return null;
        }

        // Priority 1: explicit namespaced fightstyle ID key (keys containing ':')
        ResourceLocation partnerStyleId = resolveFightStyleId(partner);
        if (partnerStyleId != null) {
            String canonicalId = partnerStyleId.toString();
            for (Map.Entry<String, FightStyleOverrideData> entry : table.entrySet()) {
                String key = entry.getKey();
                if (key != null && key.contains(":") && key.trim().equalsIgnoreCase(canonicalId)) {
                    return entry.getValue();
                }
            }
        }

        // Priority 2: weaponStyle key (keys without ':' and distinct from "empty")
        String partnerWeaponStyle = partner.weaponStyle;
        if (partnerWeaponStyle != null && !partnerWeaponStyle.isBlank()) {
            String trimmedStyle = partnerWeaponStyle.trim();
            for (Map.Entry<String, FightStyleOverrideData> entry : table.entrySet()) {
                String key = entry.getKey();
                if (key == null) {
                    continue;
                }
                String trimmedKey = key.trim();
                if (!trimmedKey.contains(":")
                        && !EMPTY_HAND_KEY.equalsIgnoreCase(trimmedKey)
                        && trimmedKey.equalsIgnoreCase(trimmedStyle)) {
                    return entry.getValue();
                }
            }
        }

        return null;
    }

    @Nullable
    private static ResourceLocation resolveFightStyleId(CombatItem item) {
        if (item.fightstyle != null && !item.fightstyle.isBlank()) {
            ResourceLocation resolved = ScriptIdHelper.resolveScriptId(item.fightstyle);
            if (resolved != null) {
                return resolved;
            }
        }
        return item.getId();
    }
}
