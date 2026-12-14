package net.dndats.hackersandslashers.impl.combat.events;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hnscript.scripting.events.EventDomain;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Builds unified {@link CombatContext} instances and event parameter maps for script execution,
 * enriching expensive spatial parameters only for domains that declare them.
 */
public final class CombatEventContextBuilder {

    private static final double DEFAULT_GROUND_SCAN_DISTANCE = 32.0;

    private CombatEventContextBuilder() {
    }

    /**
     * Resolves the active weapon stack, falling back to the player's main hand item when empty.
     */
    @Nullable
    public static ItemStack resolveActiveWeapon(@Nullable Player player, @Nullable ItemStack weapon) {
        if (weapon != null && !weapon.isEmpty()) {
            return weapon;
        }
        return player != null ? player.getMainHandItem() : null;
    }

    /**
     * Builds a {@link CombatContext} with standard player, target, step, and domain parameters.
     */
    public static CombatContext buildContext(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable ItemStack weapon,
            @Nullable WeaponComboStep step,
            @Nullable EventDomain domain,
            @Nullable Map<String, Object> extraParams
    ) {
        ItemStack activeWeapon = resolveActiveWeapon(player, weapon);
        Map<String, Object> params = buildParameters(player, target, step, domain, extraParams);
        return new CombatContext(player, target, null, activeWeapon, step, params);
    }

    /**
     * Builds the read-only parameter map exposed via {@code event.*} in HnScript blocks.
     * Caller-provided {@code extraParams} take precedence over default bindings.
     */
    public static Map<String, Object> buildParameters(
            @Nullable Player player,
            @Nullable Entity target,
            @Nullable WeaponComboStep step,
            @Nullable EventDomain domain,
            @Nullable Map<String, Object> extraParams
    ) {
        Map<String, Object> params = new HashMap<>();
        if (player != null) {
            params.put("player", player);
            params.put("attacker", player);
            params.put("fallDistance", (double) player.fallDistance);
            params.put("onGround", player.onGround());
            params.put("isJumping", PlayerHelper.hasJumpedFromGround(player));
            params.put("comboIndex", PlayerHelper.getComboIndex(player));
            params.put("isDualWielding", FightStyleHelper.isDualWielding(player));
            params.put("energy", CombatResourceHelper.getCurrent(player, "hackersandslashers:energy"));

            if ((domain == CombatEventRegistry.ATTACK || domain == CombatEventRegistry.ABILITY)
                    && (extraParams == null || !extraParams.containsKey("distanceToGround"))) {
                params.put("distanceToGround", CombatHelper.getDistanceToGround(player, DEFAULT_GROUND_SCAN_DISTANCE));
            }
            if (domain == CombatEventRegistry.ABILITY) {
                params.putIfAbsent("moveForward", 0.0);
                params.putIfAbsent("moveStrafe", 0.0);
                params.putIfAbsent("isAttacking", CombatHelper.isAttacking(player));
            }
        }
        if (target != null) {
            params.put("target", target);
            if (target instanceof LivingEntity living) {
                double health = living.getHealth();
                double maxHealth = Math.max(1.0, living.getMaxHealth());
                double missingPct = Math.max(0.0, Math.min(1.0, (maxHealth - health) / maxHealth));
                params.put("targetHealth", health);
                params.put("targetMaxHealth", maxHealth);
                params.put("targetMissingHealthPct", missingPct);
            }
        }
        if (step != null) {
            params.put("step", step);
            params.put("attackTag", step.tag != null ? step.tag : "");
            params.put("isPowerAttack", Boolean.TRUE.equals(step.isPowerAttack));
            if (step.sourceAbilityId != null && !step.sourceAbilityId.isBlank()) {
                params.putIfAbsent("abilityId", step.sourceAbilityId);
            }
        }
        if (extraParams != null && !extraParams.isEmpty()) {
            params.putAll(extraParams);
        }
        return params;
    }
}
