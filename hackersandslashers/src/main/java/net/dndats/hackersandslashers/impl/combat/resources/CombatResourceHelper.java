package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCombatResource;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec.CostClause;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class CombatResourceHelper {

    private CombatResourceHelper() {
    }

    public static double getCurrent(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        if (entity == null) {
            return 0.0;
        }
        ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        return provider != null ? provider.getCurrent(entity) : 0.0;
    }

    public static double getMax(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        if (entity == null) {
            return 0.0;
        }
        ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        return provider != null ? provider.getMax(entity) : 0.0;
    }

    public static double getPercent(@Nullable LivingEntity entity, @Nullable String resourceExpr) {
        double max = getMax(entity, resourceExpr);
        if (max <= 0.0) {
            return 0.0;
        }
        return Math.clamp((getCurrent(entity, resourceExpr) / max) * 100.0, 0.0, 100.0);
    }

    public static boolean tryConsume(@Nullable LivingEntity entity, @Nullable String resourceExpr, double amount, boolean simulate) {
        return tryConsume(entity, resourceExpr, amount, simulate, false);
    }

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
        ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (provider == null) {
            return !requireResource;
        }
        if (amount <= 0.0) {
            return true;
        }
        return provider.tryConsume(entity, amount, simulate);
    }

    public static double restore(@Nullable LivingEntity entity, @Nullable String resourceExpr, double amount) {
        if (entity == null || amount <= 0.0) {
            return 0.0;
        }
        ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        return provider != null ? provider.restore(entity, amount) : 0.0;
    }

    public static void set(@Nullable LivingEntity entity, @Nullable String resourceExpr, double value) {
        if (entity == null) {
            return;
        }
        ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(resourceExpr);
        if (provider != null) {
            provider.set(entity, Math.max(0.0, value));
        }
    }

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
            return spec == null || !spec.requireResource();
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
            if (!match.provider().tryConsume(entity, match.amount(), true)) {
                return false;
            }
            plan.add(new PendingConsumption(match.provider(), match.amount()));
        }

        if (simulate) {
            return true;
        }

        for (PendingConsumption entry : plan) {
            if (!entry.provider().tryConsume(entity, entry.amount(), false)) {
                return false;
            }
        }
        return true;
    }

    public static boolean canAffordCostSpec(@Nullable LivingEntity entity, @Nullable ResourceCostSpec spec) {
        return consumeCostSpec(entity, spec, true, false);
    }

    public static void syncCustomResourcesToClient(@Nullable ServerPlayer player, @Nullable CustomResourcesData data) {
        if (player == null || data == null || player.connection == null) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new S2C_PacketSyncCombatResource(data.getAllValues()));
    }

    @Nullable
    private static ResolvedClauseMatch resolveClause(CostClause clause) {
        List<String> chain = clause.resourceChain();
        for (int i = 0; i < chain.size(); i++) {
            ICombatResourceProvider provider = CombatResourceRegistry.resolveFirstAvailable(chain.get(i));
            if (provider != null) {
                return new ResolvedClauseMatch(provider, clause.amountAt(i));
            }
        }
        return null;
    }

    private record ResolvedClauseMatch(ICombatResourceProvider provider, double amount) {
    }

    private record PendingConsumption(ICombatResourceProvider provider, double amount) {
    }
}
