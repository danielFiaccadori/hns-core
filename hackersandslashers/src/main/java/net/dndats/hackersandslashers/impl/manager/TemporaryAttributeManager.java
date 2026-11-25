package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketApplyAttributeModifier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manager handling transient attribute modifications applied via scripts to any {@link LivingEntity},
 * supporting hit-based charges and duration-based expiration.
 */
public class TemporaryAttributeManager {

    public static class ActiveModifier {
        private final ResourceLocation modifierId;
        private final Holder.Reference<Attribute> attributeHolder;
        private final double amount;
        private final AttributeModifier.Operation operation;
        private int remainingCharges;
        private int remainingTicks;

        public ActiveModifier(ResourceLocation modifierId, Holder.Reference<Attribute> attributeHolder, double amount,
                              AttributeModifier.Operation operation, int remainingCharges, int remainingTicks) {
            this.modifierId = modifierId;
            this.attributeHolder = attributeHolder;
            this.amount = amount;
            this.operation = operation;
            this.remainingCharges = remainingCharges;
            this.remainingTicks = remainingTicks;
        }

        public ResourceLocation getModifierId() {
            return modifierId;
        }

        public Holder.Reference<Attribute> getAttributeHolder() {
            return attributeHolder;
        }

        public double getAmount() {
            return amount;
        }

        public AttributeModifier.Operation getOperation() {
            return operation;
        }

        public int getRemainingCharges() {
            return remainingCharges;
        }

        public int getRemainingTicks() {
            return remainingTicks;
        }

        public void decrementCharge() {
            if (this.remainingCharges > 0) {
                this.remainingCharges--;
            }
        }

        public void decrementTick() {
            if (this.remainingTicks > 0) {
                this.remainingTicks--;
            }
        }
    }

    private static final Map<UUID, Map<ResourceLocation, ActiveModifier>> SERVER_MODIFIERS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<ResourceLocation, ActiveModifier>> CLIENT_MODIFIERS = new ConcurrentHashMap<>();

    private static Map<UUID, Map<ResourceLocation, ActiveModifier>> getMap(LivingEntity entity) {
        return (entity != null && entity.level().isClientSide()) ? CLIENT_MODIFIERS : SERVER_MODIFIERS;
    }

    /**
     * Checks in O(1) whether the entity currently tracks active temporary modifiers.
     *
     * @param entity The living entity to check.
     * @return {@code true} if tracked modifiers exist.
     */
    public static boolean hasActiveModifiers(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        Map<ResourceLocation, ActiveModifier> mods = getMap(entity).get(entity.getUUID());
        return mods != null && !mods.isEmpty();
    }

    /**
     * Applies a transient attribute modifier to any {@link LivingEntity}, with optional charge count and tick duration.
     * Synchronizes to the client when the target is a {@link ServerPlayer}.
     *
     * @param entity        The target living entity.
     * @param attrId        The attribute identifier.
     * @param amount        The numerical modifier amount.
     * @param operation     The calculation operation.
     * @param charges       Number of attacks this modifier lasts for (0 or less for no charge limit).
     * @param durationTicks Duration in ticks (0 or less for no tick limit).
     * @param customId      Optional custom modifier identifier.
     */
    public static void applyModifier(LivingEntity entity, ResourceLocation attrId, double amount,
                                     AttributeModifier.Operation operation, int charges, int durationTicks,
                                     ResourceLocation customId) {
        if (entity == null || attrId == null) {
            return;
        }

        Optional<Holder.Reference<Attribute>> holderOpt = RuneManager.resolveAttributeHolder(attrId);
        if (holderOpt.isEmpty()) {
            return;
        }

        Holder.Reference<Attribute> holder = holderOpt.get();
        AttributeInstance instance = entity.getAttribute(holder);
        if (instance == null) {
            return;
        }

        ResourceLocation modifierId;
        if (customId != null) {
            modifierId = customId;
        } else {
            String sanitizedAttr = holder.key().location().getPath().replace('.', '_').replace('/', '_');
            modifierId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "temp_attr_" + sanitizedAttr);
        }

        instance.removeModifier(modifierId);
        instance.addTransientModifier(new AttributeModifier(modifierId, amount, operation));

        if (charges > 0 || durationTicks > 0) {
            Map<ResourceLocation, ActiveModifier> entityMods = getMap(entity).computeIfAbsent(entity.getUUID(), k -> new ConcurrentHashMap<>());
            entityMods.put(modifierId, new ActiveModifier(modifierId, holder, amount, operation, charges, durationTicks));
        }

        if (entity instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketApplyAttributeModifier(
                    modifierId,
                    attrId,
                    amount,
                    operation.ordinal(),
                    charges,
                    durationTicks
            ));
        }
    }

    /**
     * Local client-side receiver for synchronized transient modifiers.
     */
    public static void applyModifierLocally(LivingEntity entity, ResourceLocation modifierId, ResourceLocation attrId,
                                            double amount, AttributeModifier.Operation operation, int charges, int durationTicks) {
        if (entity == null || modifierId == null || attrId == null) {
            return;
        }

        Optional<Holder.Reference<Attribute>> holderOpt = RuneManager.resolveAttributeHolder(attrId);
        if (holderOpt.isEmpty()) {
            return;
        }

        Holder.Reference<Attribute> holder = holderOpt.get();
        AttributeInstance instance = entity.getAttribute(holder);
        if (instance == null) {
            return;
        }

        instance.removeModifier(modifierId);
        instance.addTransientModifier(new AttributeModifier(modifierId, amount, operation));

        if (charges > 0 || durationTicks > 0) {
            Map<ResourceLocation, ActiveModifier> entityMods = getMap(entity).computeIfAbsent(entity.getUUID(), k -> new ConcurrentHashMap<>());
            entityMods.put(modifierId, new ActiveModifier(modifierId, holder, amount, operation, charges, durationTicks));
        }
    }

    /**
     * Consumes one attack charge from all active charge-based modifiers on the entity.
     * Modifiers whose charges reach zero are removed immediately.
     */
    public static void consumeAttackCharge(LivingEntity entity) {
        if (entity == null) {
            return;
        }

        Map<ResourceLocation, ActiveModifier> entityMods = getMap(entity).get(entity.getUUID());
        if (entityMods == null || entityMods.isEmpty()) {
            return;
        }

        List<ResourceLocation> toRemove = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ActiveModifier> entry : entityMods.entrySet()) {
            ActiveModifier mod = entry.getValue();
            if (mod.getRemainingCharges() > 0) {
                mod.decrementCharge();
                if (mod.getRemainingCharges() <= 0) {
                    toRemove.add(entry.getKey());
                }
            }
        }

        for (ResourceLocation id : toRemove) {
            removeModifier(entity, id);
        }
    }

    /**
     * Updates duration timers for active modifiers, removing any that have elapsed.
     */
    public static void tick(LivingEntity entity) {
        if (entity == null) {
            return;
        }

        Map<ResourceLocation, ActiveModifier> entityMods = getMap(entity).get(entity.getUUID());
        if (entityMods == null || entityMods.isEmpty()) {
            return;
        }

        List<ResourceLocation> toRemove = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ActiveModifier> entry : entityMods.entrySet()) {
            ActiveModifier mod = entry.getValue();
            if (mod.getRemainingTicks() > 0) {
                mod.decrementTick();
                if (mod.getRemainingTicks() <= 0) {
                    toRemove.add(entry.getKey());
                }
            }
        }

        for (ResourceLocation id : toRemove) {
            removeModifier(entity, id);
        }
    }

    /**
     * Removes an active modifier from the entity and registry.
     */
    public static void removeModifier(LivingEntity entity, ResourceLocation modifierId) {
        if (entity == null || modifierId == null) {
            return;
        }

        Map<UUID, Map<ResourceLocation, ActiveModifier>> targetMap = getMap(entity);
        Map<ResourceLocation, ActiveModifier> entityMods = targetMap.get(entity.getUUID());
        if (entityMods != null) {
            ActiveModifier mod = entityMods.remove(modifierId);
            if (mod != null && mod.getAttributeHolder() != null) {
                AttributeInstance instance = entity.getAttribute(mod.getAttributeHolder());
                if (instance != null) {
                    instance.removeModifier(modifierId);
                }
            }
            if (entityMods.isEmpty()) {
                targetMap.remove(entity.getUUID());
            }
        }
    }

    /**
     * Clears all temporary modifiers for the specified living entity.
     */
    public static void clearEntity(LivingEntity entity) {
        if (entity == null) {
            return;
        }

        Map<UUID, Map<ResourceLocation, ActiveModifier>> targetMap = getMap(entity);
        Map<ResourceLocation, ActiveModifier> entityMods = targetMap.remove(entity.getUUID());
        if (entityMods != null) {
            for (ActiveModifier mod : entityMods.values()) {
                if (mod.getAttributeHolder() != null) {
                    AttributeInstance instance = entity.getAttribute(mod.getAttributeHolder());
                    if (instance != null) {
                        instance.removeModifier(mod.getModifierId());
                    }
                }
            }
        }
    }

    /**
     * Clears all temporary modifiers for the specified player.
     */
    public static void clearPlayer(Player player) {
        clearEntity(player);
    }
}
