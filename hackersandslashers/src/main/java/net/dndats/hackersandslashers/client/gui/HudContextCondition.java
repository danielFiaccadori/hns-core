package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Polymorphic client-side predicate registry evaluating contextual visibility conditions
 * for Combat HUD slots and contextual ability replacements.
 */
@OnlyIn(Dist.CLIENT)
public enum HudContextCondition {

    ALWAYS(player -> true, "always"),
    NEVER(player -> false, "never"),
    IS_GUARDING(PlayerHelper::isGuarding,
            "is_guarding", "isguarding", "guarding", "is_blocking", "blocking"),
    NOT_GUARDING(player -> !PlayerHelper.isGuarding(player),
            "not_guarding", "notguarding"),
    IS_HOLDING_ATTACK(player -> {
        ClientCombatState state = ComboManager.getState(player);
        return state != null && state.isPowerAttackCharging;
    }, "is_holding_attack", "isholdingattack", "holding_attack", "is_charging", "charging"),
    IS_AIRBORNE(player -> !player.onGround() && !player.isInWater(),
            "is_airborne", "isairborne", "airborne"),
    IS_SNEAKING(Player::isCrouching,
            "is_sneaking", "issneaking", "sneaking", "is_crouching"),
    IS_MOUNTED(Player::isPassenger,
            "is_mounted", "ismounted", "mounted");

    private static final Map<String, HudContextCondition> BY_ALIAS = buildLookup();

    private final Predicate<Player> predicate;
    private final String[] aliases;

    HudContextCondition(Predicate<Player> predicate, String... aliases) {
        this.predicate = predicate;
        this.aliases = aliases;
    }

    /**
     * Evaluates whether this contextual condition currently holds for {@code player}.
     *
     * @param player The local client player.
     * @return {@code true} if active.
     */
    public boolean matches(@Nullable Player player) {
        return player != null && this.predicate.test(player);
    }

    /**
     * Resolves a condition expression string into its matching {@link HudContextCondition}.
     * Unrecognized or blank values default to {@link #ALWAYS}.
     *
     * @param raw Condition identifier string.
     * @return Resolved {@link HudContextCondition}.
     */
    public static HudContextCondition fromString(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return ALWAYS;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
        return BY_ALIAS.getOrDefault(normalized, ALWAYS);
    }

    private static Map<String, HudContextCondition> buildLookup() {
        Map<String, HudContextCondition> map = new HashMap<>();
        for (HudContextCondition value : values()) {
            for (String alias : value.aliases) {
                map.put(alias, value);
            }
        }
        return Map.copyOf(map);
    }
}
