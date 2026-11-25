package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCombatResource;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry.ResolvedTarget;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec.CostClause;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Stateless helper exposing unified reads, writes, redirection-aware conversions,
 * fallback chains, {@link ResourceCostSpec} evaluation, and client sync for all combat resources.
 */
public final class CombatResourceHelper {

    private CombatResourceHelper() {
    }

    public static double getCurrent(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        if (entity == null) {
            return 0.0;
        }
        ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (resolved == null) {
            return 0.0;
        }
        return resolved.provider().getCurrent(entity) / resolved.scale();
    }

    public static double getMax(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        if (entity == null) {
            return 0.0;
        }
        ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (resolved == null) {
            return 0.0;
        }
        return resolved.provider().getMax(entity) / resolved.scale();
    }

    public static double getPercent(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        double max = getMax(entity, resourceExpr);
        if (max <= 0.0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, (getCurrent(entity, resourceExpr) / max) * 100.0));
    }

    public static boolean tryConsume(@Nullable LivingEntity entity, @Nullable String resourceExpr, double amount, boolean simulate) {
        return tryConsume(entity, resourceExpr, amount, simulate, false);
    }

    /**
     * Attempts to consume {@code amount} units from the first active resource in {@code resourceExpr}.
     * When no resource in the expression is available/enabled: returns {@code true} (free) unless
     * {@code requireResource} is {@code true}.
     */
    public static boolean tryConsume(
            @Nullable LivingEntity entity,
            @Nullable String resourceExpr,
            double amount,
            boolean simulate,
            boolean requireResource
    ) {
        if (entity == null) {
            return false;
        }
        ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (resolved == null) {
            return !requireResource;
        }
        if (amount <= 0.0) {
            return true;
        }
        double scaledAmount = amount * resolved.scale();
        return resolved.provider().tryConsume(entity, scaledAmount, simulate);
    }

    public static double restore(@Nullable LivingEntity entity, @Nullable String resourceExpr, double amount) {
        if (entity == null || amount <= 0.0) {
            return 0.0;
        }
        ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (resolved == null) {
            return 0.0;
        }
        double restored = resolved.provider().restore(entity, amount * resolved.scale());
        return restored / resolved.scale();
    }

    public static void set(@Nullable LivingEntity entity, @Nullable String resourceExpr, double value) {
        if (entity == null) {
            return;
        }
        ResolvedTarget resolved = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (resolved == null) {
            return;
        }
        resolved.provider().set(entity, Math.max(0.0, value * resolved.scale()));
    }

    /**
     * Atomically evaluates and (unless {@code simulate} is true) deducts all clauses declared inside
     * a {@link ResourceCostSpec}, honoring ordered fallback chains and the {@code requireResource} flag.
     */
    public static boolean consumeCostSpec(
            @Nullable LivingEntity entity,
            @Nullable ResourceCostSpec spec,
            boolean simulate,
            boolean ignoreCreative
    ) {
        if (entity == null) {
            return false;
        }
        if (spec == null || spec.isEmpty()) {
            return !specMissingButRequired(spec);
        }
        if (!ignoreCreative && entity instanceof Player player && player.isCreative()) {
            return true;
        }

        List<PendingConsumption> plan = new ArrayList<>(spec.clauses().size());
        for (CostClause clause : spec.clauses()) {
            ResolvedClauseMatch match = resolveClause(clause);
            if (match == null) {
                if (spec.requireResource()) {
                    return false;
                }
                continue;
            }
            if (match.amount() <= 0.0) {
                continue;
            }
            double scaledAmount = match.amount() * match.target().scale();
            if (!match.target().provider().tryConsume(entity, scaledAmount, true)) {
                return false;
            }
            plan.add(new PendingConsumption(match.target(), scaledAmount));
        }

        if (simulate) {
            return true;
        }

        for (PendingConsumption entry : plan) {
            if (!entry.target().provider().tryConsume(entity, entry.scaledAmount(), false)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks if {@code entity} can afford all clauses in {@code spec} without mutating state.
     */
    public static boolean canAffordCostSpec(@Nullable LivingEntity entity, @Nullable ResourceCostSpec spec) {
        return consumeCostSpec(entity, spec, true, false);
    }

    /**
     * Pushes a player's custom data-driven resource map to their client when connected.
     */
    public static void syncCustomResourcesToClient(@Nullable ServerPlayer player, @Nullable CustomResourcesData data) {
        if (player == null || data == null || player.connection == null) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new S2C_PacketSyncCombatResource(data.getAllValues()));
    }

    private static boolean specMissingButRequired(@Nullable ResourceCostSpec spec) {
        return spec != null && spec.requireResource();
    }

    @Nullable
    private static ResolvedClauseMatch resolveClause(CostClause clause) {
        List<String> chain = clause.resourceChain();
        for (int i = 0; i < chain.size(); i++) {
            ResolvedTarget target = CombatResourceRegistry.resolveFirstAvailable(chain.get(i));
            if (target != null) {
                return new ResolvedClauseMatch(target, clause.amountAt(i));
            }
        }
        return null;
    }

    private record ResolvedClauseMatch(ResolvedTarget target, double amount) {
    }

    private record PendingConsumption(ResolvedTarget target, double scaledAmount) {
    }
}
