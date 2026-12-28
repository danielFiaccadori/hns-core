package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public abstract class AbstractCustomCombatResource implements ICombatResourceProvider {

    protected double getInitialValue(LivingEntity entity) {
        return getMax(entity);
    }

    @Override
    public double getCurrent(LivingEntity entity) {
        ResourceLocation id = getId();
        if (id == null || !(entity instanceof Player player)) {
            return 0.0;
        }
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        double max = getMax(entity);
        return Math.clamp(data.getValue(id, (float) getInitialValue(entity)), 0.0f, (float) max);
    }

    @Override
    public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
        if (!isEnabled() || !(entity instanceof Player player)) {
            return false;
        }
        if (amount <= 0.0 || player.isCreative()) {
            return true;
        }
        ResourceLocation id = getId();
        if (id == null) {
            return false;
        }
        double current = getCurrent(player);
        if (current < amount) {
            return false;
        }
        if (!simulate) {
            CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
            data.setValue(id, (float) Math.max(0.0, current - amount));
            if (player.level() != null && !player.level().isClientSide()) {
                data.markUsage(id, player.level().getGameTime());
                syncIfServerPlayer(player, data);
            }
        }
        return true;
    }

    @Override
    public double restore(LivingEntity entity, double amount) {
        if (!isEnabled() || !(entity instanceof Player player) || amount <= 0.0) {
            return 0.0;
        }
        ResourceLocation id = getId();
        if (id == null) {
            return 0.0;
        }
        double current = getCurrent(player);
        double next = Math.min(getMax(player), current + amount);
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        data.setValue(id, (float) next);
        if (player.level() != null && !player.level().isClientSide()) {
            syncIfServerPlayer(player, data);
        }
        return Math.max(0.0, next - current);
    }

    @Override
    public void set(LivingEntity entity, double value) {
        if (!(entity instanceof Player player)) {
            return;
        }
        ResourceLocation id = getId();
        if (id == null) {
            return;
        }
        double clamped = Math.clamp(value, 0.0, getMax(player));
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        data.setValue(id, (float) clamped);
        if (player.level() != null && !player.level().isClientSide()) {
            syncIfServerPlayer(player, data);
        }
    }

    private static void syncIfServerPlayer(Player player, CustomResourcesData data) {
        if (player instanceof ServerPlayer serverPlayer) {
            CombatResourceHelper.syncCustomResourcesToClient(serverPlayer, data);
        }
    }
}
