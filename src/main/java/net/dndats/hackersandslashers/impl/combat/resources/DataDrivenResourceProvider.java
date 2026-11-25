package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Generic {@link ICombatResourceProvider} backed by a datapack {@link CombatResourceDefinition}
 * and persisted in {@link ModDataAttachments#CUSTOM_RESOURCES}.
 */
public class DataDrivenResourceProvider implements ICombatResourceProvider {

    private static final int MAX_MIRROR_DEPTH = 4;
    private static final ThreadLocal<Integer> MIRROR_DEPTH = ThreadLocal.withInitial(() -> 0);

    private final ResourceLocation id;
    private final CombatResourceDefinition definition;

    public DataDrivenResourceProvider(ResourceLocation id, CombatResourceDefinition definition) {
        this.id = id;
        this.definition = definition;
    }

    @Override
    public ResourceLocation getId() {
        return this.id;
    }

    @Override
    public List<String> getAliases() {
        return this.definition.getAliases();
    }

    @Override
    public boolean isEnabled() {
        return this.definition.isEnabled();
    }

    public CombatResourceDefinition getDefinition() {
        return this.definition;
    }

    @Override
    public double getCurrent(LivingEntity entity) {
        String mirrorTarget = this.definition.getMirrorOf();
        if (mirrorTarget != null && !mirrorTarget.isBlank()) {
            int depth = MIRROR_DEPTH.get();
            if (depth >= MAX_MIRROR_DEPTH) {
                return 0.0;
            }
            MIRROR_DEPTH.set(depth + 1);
            try {
                return CombatResourceHelper.getCurrent(entity, mirrorTarget);
            } finally {
                MIRROR_DEPTH.set(depth);
            }
        }
        if (!(entity instanceof Player player)) {
            return 0.0;
        }
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        float fallback = (float) this.definition.getInitial();
        return Math.min(this.definition.getMax(), Math.max(0.0, data.getValue(this.id, fallback)));
    }

    @Override
    public double getMax(LivingEntity entity) {
        String mirrorTarget = this.definition.getMirrorOf();
        if (mirrorTarget != null && !mirrorTarget.isBlank()) {
            int depth = MIRROR_DEPTH.get();
            if (depth >= MAX_MIRROR_DEPTH) {
                return 0.0;
            }
            MIRROR_DEPTH.set(depth + 1);
            try {
                return CombatResourceHelper.getMax(entity, mirrorTarget);
            } finally {
                MIRROR_DEPTH.set(depth);
            }
        }
        return this.definition.getMax();
    }

    @Override
    public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
        if (!isEnabled() || !(entity instanceof Player player)) {
            return false;
        }
        if (amount <= 0.0) {
            return true;
        }
        if (player.isCreative()) {
            return true;
        }
        double current = getCurrent(player);
        if (current < amount) {
            return false;
        }
        if (simulate) {
            return true;
        }
        setInternal(player, current - amount, true);
        return true;
    }

    @Override
    public double restore(LivingEntity entity, double amount) {
        if (!isEnabled() || !(entity instanceof Player player) || amount <= 0.0) {
            return 0.0;
        }
        double before = getCurrent(player);
        double max = getMax(player);
        double after = Math.min(max, before + amount);
        setInternal(player, after, false);
        return Math.max(0.0, after - before);
    }

    @Override
    public void set(LivingEntity entity, double value) {
        if (!(entity instanceof Player player)) {
            return;
        }
        setInternal(player, value, false);
    }

    private void setInternal(Player player, double value, boolean markUsage) {
        double clamped = Math.max(0.0, Math.min(this.definition.getMax(), value));
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        data.setValue(this.id, (float) clamped);
        if (markUsage && player.level() != null) {
            data.markUsage(this.id, player.level().getGameTime());
        }
        if (player instanceof ServerPlayer serverPlayer && !player.level().isClientSide()) {
            CombatResourceHelper.syncCustomResourcesToClient(serverPlayer, data);
        }
    }
}
