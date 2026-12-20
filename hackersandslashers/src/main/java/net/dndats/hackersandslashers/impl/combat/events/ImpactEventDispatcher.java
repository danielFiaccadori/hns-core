package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Specialized dispatcher for {@link CombatEventRegistry#IMPACT} events ({@code onImpact}),
 * including active weapon trail resolution and parameter override merging.
 */
public final class ImpactEventDispatcher {

    private ImpactEventDispatcher() {
    }

    /**
     * Dispatches a discrete blade/weapon impact event ({@code onImpact}) across registered sources,
     * global emitters, and the active weapon trail resolved for the strike.
     */
    public static void dispatchImpact(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId,
            @Nullable Map<String, Object> impactParams,
            @Nullable Map<String, Object> packetParamOverrides
    ) {
        if (player == null) {
            return;
        }
        ItemStack activeWeapon = CombatEventContextBuilder.resolveActiveWeapon(player, weapon);
        CombatContext context = CombatEventContextBuilder.buildContext(
                player, target, activeWeapon, step, CombatEventRegistry.IMPACT, impactParams
        );

        CombatEventPipeline.dispatch(player, target, activeWeapon, step, CombatEventRegistry.IMPACT, EventPhase.INSTANT, impactParams);

        ResourceLocation effectiveTrailId = resolveEffectiveTrailId(player, activeWeapon, step, trailOverrideId);
        if (effectiveTrailId != null) {
            TrailDefinition trail = TrailDefinitionLoader.INSTANCE.getTrail(effectiveTrailId);
            if (trail != null) {
                Map<String, Object> trailParamOverrides = resolveEffectiveTrailOverrides(
                        player, activeWeapon, step, effectiveTrailId, packetParamOverrides
                );
                CombatEventPipeline.dispatchSingleOwner(
                        player,
                        target,
                        activeWeapon,
                        context,
                        "trail_" + effectiveTrailId,
                        trail,
                        null,
                        CombatEventRegistry.IMPACT,
                        EventPhase.INSTANT,
                        false,
                        trailParamOverrides
                );
            }
        }
    }

    @Nullable
    private static Map<String, Object> resolveEffectiveTrailOverrides(
            Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            ResourceLocation effectiveTrailId,
            @Nullable Map<String, Object> packetParamOverrides
    ) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (weapon != null && !weapon.isEmpty()) {
            CombatItem weaponItem = SynergyHelper.resolveEffectivePairedStats(weapon, ItemHelper.resolveScriptStats(weapon, player));
            if (weaponItem != null
                    && weaponItem.handling != null
                    && weaponItem.handling.weaponVfx != null
                    && effectiveTrailId.equals(weaponItem.handling.weaponVfx.base_vfx)
                    && weaponItem.handling.weaponVfx.paramOverrides != null) {
                merged.putAll(weaponItem.handling.weaponVfx.paramOverrides);
            }
        }
        if (step != null && step.weaponVfx != null && step.weaponVfx.paramOverrides != null) {
            merged.putAll(step.weaponVfx.paramOverrides);
        }
        if (packetParamOverrides != null && !packetParamOverrides.isEmpty()) {
            merged.putAll(packetParamOverrides);
        }
        return merged.isEmpty() ? null : merged;
    }

    @Nullable
    private static ResourceLocation resolveEffectiveTrailId(
            Player player,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable ResourceLocation trailOverrideId
    ) {
        if (trailOverrideId != null) {
            return trailOverrideId;
        }
        if (step != null && step.weaponVfx != null && step.weaponVfx.base_vfx != null) {
            return step.weaponVfx.base_vfx;
        }
        if (weapon != null && !weapon.isEmpty()) {
            CombatItem weaponItem = SynergyHelper.resolveEffectivePairedStats(weapon, ItemHelper.resolveScriptStats(weapon, player));
            if (weaponItem != null
                    && weaponItem.handling != null
                    && weaponItem.handling.weaponVfx != null
                    && weaponItem.handling.weaponVfx.base_vfx != null) {
                return weaponItem.handling.weaponVfx.base_vfx;
            }
        }
        return null;
    }
}
