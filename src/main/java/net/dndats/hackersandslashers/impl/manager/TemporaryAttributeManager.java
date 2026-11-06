package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketApplyAttributeModifier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
 * Manager handling transient attribute modifications applied via scripts,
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

    private static Map<UUID, Map<ResourceLocation, ActiveModifier>> getMap(Player player) {
        return (player != null && player.level().isClientSide()) ? CLIENT_MODIFIERS : SERVER_MODIFIERS;
    }

    /**
     * Applies a transient attribute modifier to the player, with optional charge count and tick duration.
     *
     * @param player        The target player.
     * @param attrId        The attribute identifier.
     * @param amount        The numerical modifier amount.
     * @param operation     The calculation operation (ADD_VALUE, ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL).
     * @param charges       Number of attacks this modifier lasts for (0 or less for no charge limitation).
     * @param durationTicks Safety timeout in ticks (0 or less for no tick limitation).
     * @param customId      Optional custom modifier identifier.
     */
    public static void applyModifier(Player player, ResourceLocation attrId, double amount,
                                     AttributeModifier.Operation operation, int charges, int durationTicks,
                                     ResourceLocation customId) {
        if (player == null || attrId == null) {
            return;
        }

        Optional<Holder.Reference<Attribute>> holderOpt = RuneManager.resolveAttributeHolder(attrId);
        if (holderOpt.isEmpty()) {
            return;
        }

        Holder.Reference<Attribute> holder = holderOpt.get();
        AttributeInstance instance = player.getAttribute(holder);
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
            Map<ResourceLocation, ActiveModifier> playerMods = getMap(player).computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
            playerMods.put(modifierId, new ActiveModifier(modifierId, holder, amount, operation, charges, durationTicks));
        }

        if (player instanceof ServerPlayer sp) {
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
    public static void applyModifierLocally(Player player, ResourceLocation modifierId, ResourceLocation attrId,
                                           double amount, AttributeModifier.Operation operation, int charges, int durationTicks) {
        if (player == null || modifierId == null || attrId == null) {
            return;
        }

        Optional<Holder.Reference<Attribute>> holderOpt = RuneManager.resolveAttributeHolder(attrId);
        if (holderOpt.isEmpty()) {
            return;
        }

        Holder.Reference<Attribute> holder = holderOpt.get();
        AttributeInstance instance = player.getAttribute(holder);
        if (instance == null) {
            return;
        }

        instance.removeModifier(modifierId);
        instance.addTransientModifier(new AttributeModifier(modifierId, amount, operation));

        if (charges > 0 || durationTicks > 0) {
            Map<ResourceLocation, ActiveModifier> playerMods = getMap(player).computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
            playerMods.put(modifierId, new ActiveModifier(modifierId, holder, amount, operation, charges, durationTicks));
        }
    }

    /**
     * Consumes one attack charge from all active charge-based modifiers on the player.
     * Modifiers whose charges reach zero are removed immediately.
     */
    public static void consumeAttackCharge(Player player) {
        if (player == null) {
            return;
        }

        Map<ResourceLocation, ActiveModifier> playerMods = getMap(player).get(player.getUUID());
        if (playerMods == null || playerMods.isEmpty()) {
            return;
        }

        List<ResourceLocation> toRemove = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ActiveModifier> entry : playerMods.entrySet()) {
            ActiveModifier mod = entry.getValue();
            if (mod.getRemainingCharges() > 0) {
                mod.decrementCharge();
                if (mod.getRemainingCharges() <= 0) {
                    toRemove.add(entry.getKey());
                }
            }
        }

        for (ResourceLocation id : toRemove) {
            removeModifier(player, id);
        }
    }

    /**
     * Updates duration timers for active modifiers, removing any that have elapsed.
     */
    public static void tick(Player player) {
        if (player == null) {
            return;
        }

        Map<ResourceLocation, ActiveModifier> playerMods = getMap(player).get(player.getUUID());
        if (playerMods == null || playerMods.isEmpty()) {
            return;
        }

        List<ResourceLocation> toRemove = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ActiveModifier> entry : playerMods.entrySet()) {
            ActiveModifier mod = entry.getValue();
            if (mod.getRemainingTicks() > 0) {
                mod.decrementTick();
                if (mod.getRemainingTicks() <= 0) {
                    toRemove.add(entry.getKey());
                }
            }
        }

        for (ResourceLocation id : toRemove) {
            removeModifier(player, id);
        }
    }

    /**
     * Removes an active modifier from the player and registry.
     */
    public static void removeModifier(Player player, ResourceLocation modifierId) {
        if (player == null || modifierId == null) {
            return;
        }

        Map<UUID, Map<ResourceLocation, ActiveModifier>> targetMap = getMap(player);
        Map<ResourceLocation, ActiveModifier> playerMods = targetMap.get(player.getUUID());
        if (playerMods != null) {
            ActiveModifier mod = playerMods.remove(modifierId);
            if (mod != null && mod.getAttributeHolder() != null) {
                AttributeInstance instance = player.getAttribute(mod.getAttributeHolder());
                if (instance != null) {
                    instance.removeModifier(modifierId);
                }
            }
            if (playerMods.isEmpty()) {
                targetMap.remove(player.getUUID());
            }
        }
    }

    /**
     * Clears all temporary modifiers for the specified player.
     */
    public static void clearPlayer(Player player) {
        if (player == null) {
            return;
        }

        Map<UUID, Map<ResourceLocation, ActiveModifier>> targetMap = getMap(player);
        Map<ResourceLocation, ActiveModifier> playerMods = targetMap.remove(player.getUUID());
        if (playerMods != null) {
            for (ActiveModifier mod : playerMods.values()) {
                if (mod.getAttributeHolder() != null) {
                    AttributeInstance instance = player.getAttribute(mod.getAttributeHolder());
                    if (instance != null) {
                        instance.removeModifier(mod.getModifierId());
                    }
                }
            }
        }
    }
}

