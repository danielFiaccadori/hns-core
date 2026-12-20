package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.data.PairedWeaponData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.SynergyData;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class SynergyHelper {

    private record SynergyCacheKey(ResourceLocation rightId, ResourceLocation leftId) {
    }

    private static final Map<SynergyCacheKey, CombatItem> RESOLVED_SYNERGY_CACHE = new ConcurrentHashMap<>();

    private SynergyHelper() {
    }

    public static void clearCache() {
        RESOLVED_SYNERGY_CACHE.clear();
    }

    public static boolean hasPairedWeapon(@Nullable ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.has(ModDataComponents.PAIRED_WEAPON.get());
    }

    public static ItemStack peekSecondaryWeapon(@Nullable ItemStack mainHand) {
        if (!hasPairedWeapon(mainHand)) {
            return ItemStack.EMPTY;
        }
        PairedWeaponData data = mainHand.get(ModDataComponents.PAIRED_WEAPON.get());
        return data != null ? data.secondary() : ItemStack.EMPTY;
    }

    public static ItemStack getSecondaryWeaponCopy(@Nullable ItemStack mainHand) {
        if (!hasPairedWeapon(mainHand)) {
            return ItemStack.EMPTY;
        }
        PairedWeaponData data = mainHand.get(ModDataComponents.PAIRED_WEAPON.get());
        return data != null ? data.secondaryCopy() : ItemStack.EMPTY;
    }

    public static ItemStack getEffectiveSecondaryWeapon(@Nullable LivingEntity entity) {
        if (entity == null) {
            return ItemStack.EMPTY;
        }
        ItemStack mainHand = entity.getMainHandItem();
        if (hasPairedWeapon(mainHand)) {
            return peekSecondaryWeapon(mainHand);
        }
        return entity.getOffhandItem();
    }

    public static ItemStack getWeaponForHand(@Nullable LivingEntity entity, boolean isLeftHand) {
        if (entity == null) {
            return ItemStack.EMPTY;
        }
        return isLeftHand ? getEffectiveSecondaryWeapon(entity) : entity.getMainHandItem();
    }

    public static boolean isDualWielding(@Nullable Player player) {
        return player != null && hasPairedWeapon(player.getMainHandItem());
    }

    public static boolean isActiveHandStack(
            @Nullable LivingEntity entity,
            @Nullable ItemStack stack,
            boolean isLeftHand
    ) {
        if (entity == null || stack == null || stack.isEmpty()) {
            return false;
        }
        if (!isLeftHand) {
            return stack == entity.getMainHandItem() || ItemStack.isSameItemSameComponents(stack, entity.getMainHandItem());
        }
        ItemStack mainHand = entity.getMainHandItem();
        if (hasPairedWeapon(mainHand)) {
            return ItemStack.isSameItemSameComponents(stack, peekSecondaryWeapon(mainHand));
        }
        return stack == entity.getOffhandItem();
    }

    public static boolean canPair(@Nullable ItemStack first, @Nullable ItemStack second) {
        if (first == null || second == null || first.isEmpty() || second.isEmpty()) {
            return false;
        }
        if (first.getCount() != 1 || second.getCount() != 1) {
            return false;
        }
        if (hasPairedWeapon(first) || hasPairedWeapon(second)) {
            return false;
        }
        CombatItem firstStats = ItemHelper.resolveScriptStats(first);
        CombatItem secondStats = ItemHelper.resolveScriptStats(second);
        return canPairStats(firstStats, secondStats);
    }

    public static boolean canPairStats(@Nullable CombatItem firstStats, @Nullable CombatItem secondStats) {
        if (firstStats == null || secondStats == null) {
            return false;
        }
        if (firstStats.weaponCategory != WeaponCategory.MELEE || secondStats.weaponCategory != WeaponCategory.MELEE) {
            return false;
        }
        return resolveEffectiveSynergy(firstStats, secondStats) != null;
    }

    @Nullable
    public static SynergyData resolveEffectiveSynergy(
            @Nullable CombatItem rightStats,
            @Nullable CombatItem leftStats
    ) {
        if (rightStats == null || leftStats == null) {
            return null;
        }
        SynergyData direct = findSynergyData(rightStats, leftStats);
        if (direct != null) {
            return direct;
        }
        return findSynergyData(leftStats, rightStats);
    }

    @Nullable
    public static SynergyData findSynergyData(
            @Nullable CombatItem owner,
            @Nullable CombatItem partner
    ) {
        if (owner == null || partner == null || owner.synergies == null || owner.synergies.isEmpty()) {
            return null;
        }
        ResourceLocation partnerId = partner.getId();
        if (partnerId == null) {
            return null;
        }
        for (Map.Entry<String, SynergyData> entry : owner.synergies.entrySet()) {
            ResourceLocation keyId = resolveSynergyPartnerId(owner.getId(), entry.getKey());
            if (partnerId.equals(keyId)) {
                return entry.getValue();
            }
        }
        return null;
    }

    @Nullable
    public static CombatItem resolveEffectivePairedStats(
            @Nullable ItemStack mainHand,
            @Nullable CombatItem baseMainStats
    ) {
        if (baseMainStats == null || !hasPairedWeapon(mainHand)) {
            return baseMainStats;
        }
        ItemStack secondary = peekSecondaryWeapon(mainHand);
        if (secondary.isEmpty()) {
            return baseMainStats;
        }
        CombatItem leftStats = ItemHelper.resolveScriptStats(secondary);
        if (leftStats == null) {
            return baseMainStats;
        }

        ResourceLocation rightId = baseMainStats.getId();
        ResourceLocation leftId = leftStats.getId();
        if (rightId != null && leftId != null) {
            SynergyCacheKey key = new SynergyCacheKey(rightId, leftId);
            CombatItem cached = RESOLVED_SYNERGY_CACHE.get(key);
            if (cached != null) {
                return cached;
            }
            SynergyData synergy = resolveEffectiveSynergy(baseMainStats, leftStats);
            if (synergy == null) {
                return baseMainStats;
            }
            CombatItem applied = synergy.applyTo(baseMainStats);
            if (applied != null) {
                RESOLVED_SYNERGY_CACHE.put(key, applied);
                return applied;
            }
            return baseMainStats;
        }

        SynergyData synergy = resolveEffectiveSynergy(baseMainStats, leftStats);
        return synergy != null ? synergy.applyTo(baseMainStats) : baseMainStats;
    }

    @Nullable
    public static ResourceLocation resolveSynergyPartnerId(@Nullable ResourceLocation ownerId, @Nullable String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String trimmed = rawKey.trim();
        if (trimmed.contains(":")) {
            return ScriptIdHelper.resolveScriptId(trimmed);
        }
        if (ownerId != null && !ownerId.getNamespace().isBlank()) {
            ResourceLocation sameNs = ScriptIdHelper.resolveScriptId(trimmed, ownerId.getNamespace());
            if (sameNs != null && CombatItemLoader.INSTANCE.hasItem(sameNs)) {
                return sameNs;
            }
        }
        return ScriptIdHelper.resolveScriptId(trimmed);
    }

    public static Set<ResourceLocation> getCompatibleSynergyIds(@Nullable CombatItem target) {
        if (target == null || target.getId() == null) {
            return Collections.emptySet();
        }
        ResourceLocation targetId = target.getId();
        Set<ResourceLocation> compatible = new LinkedHashSet<>();

        if (target.synergies != null) {
            for (String key : target.synergies.keySet()) {
                ResourceLocation partnerId = resolveSynergyPartnerId(targetId, key);
                if (partnerId != null && CombatItemLoader.INSTANCE.hasItem(partnerId)) {
                    compatible.add(partnerId);
                }
            }
        }

        for (CombatItem candidate : CombatItemLoader.INSTANCE.items.values()) {
            if (candidate == null || candidate.getId() == null || candidate.synergies == null) {
                continue;
            }
            for (String key : candidate.synergies.keySet()) {
                ResourceLocation partnerId = resolveSynergyPartnerId(candidate.getId(), key);
                if (targetId.equals(partnerId)) {
                    compatible.add(candidate.getId());
                }
            }
        }

        return compatible;
    }

    public static boolean isSynergyEligible(@Nullable CombatItem item) {
        return !getCompatibleSynergyIds(item).isEmpty();
    }
}
