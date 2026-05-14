package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayerComboData;
import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public class PlayerComboData implements INBTSerializable<CompoundTag> {

    private int comboIndex = 0; // index of the current attack in the chain
    private final Deque<WeaponComboStep> comboQueue = new ArrayDeque<>();

    private WeaponComboStep lastStep;
    private boolean lastWasLeftHand = false;
    private ItemStack lastAttackItem = ItemStack.EMPTY;

    private int serverAttackTimer = 0;
    private boolean isAttackActive = false;

    // -------- ATTACK ----------

    public void tick(ServerPlayer player) {
        if (isAttackActive) {
            if (serverAttackTimer > 0) {
                serverAttackTimer--;
            } else {
                isAttackActive = false;
                this.syncData(player);
            }
        }
    }

    public boolean isAttackActive() {
        return isAttackActive;
    }

    public void setAttackActive(boolean active, int duration) {
        this.isAttackActive = active;
        this.serverAttackTimer = active ? duration : 0;
    }
    // -------- INDEX ----------
    public int getComboIndex() {
        return comboIndex;
    }

    public void incrementIndex() {
        comboIndex++;
    }

    public void resetIndex() {
        comboIndex = 0;
    }

    public void setComboIndex(int value) {
        comboIndex = value;
    }

    // -------- HAND ----------
    public void setLastHandLeft(boolean left) {
        this.lastWasLeftHand = left;
    }

    public boolean wasLastHandLeft() {
        return lastWasLeftHand;
    }

    public void setLastAttackItem(ItemStack stack) {
        this.lastAttackItem = stack.copy();
    }

    public ItemStack getLastAttackItem() {
        return this.lastAttackItem;
    }

    // -------- STEP ----------
    public void setLastStep(WeaponComboStep step) {
        this.lastStep = step;
    }

    public WeaponComboStep getLastStep() {
        return lastStep;
    }

    // -------- QUEUE ----------
    public boolean isEmpty() {
        return comboQueue.isEmpty();
    }

    public WeaponComboStep nextStep() {
        if (comboQueue.isEmpty()) return null;
        return comboQueue.pop();
    }

    public void setQueue(List<WeaponComboStep> list) {
        comboQueue.clear();
        comboQueue.addAll(list);
    }

    // ------------ NBT ------------

    @Override
    public CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();

        tag.putInt("comboIndex", comboIndex);
        tag.putBoolean("lastWasLeftHand", lastWasLeftHand);
        tag.putBoolean("isAttackActive", isAttackActive);

        if (!lastAttackItem.isEmpty()) {
            try {
                var savedTag = lastAttackItem.save(provider);
                tag.put("lastAttackItem", savedTag);
            } catch (Exception e) {
                FancyLogger.log(e);
            }
        }

        if (lastStep != null) {
            CompoundTag stepTag = new CompoundTag();
            stepTag.putString("attack", lastStep.moveId);
            stepTag.putFloat("damageMultiplier", lastStep.damageMultiplier);
            stepTag.putFloat("haste", lastStep.haste);
            tag.put("lastStep", stepTag);
        }

        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        comboIndex = tag.getInt("comboIndex");
        lastWasLeftHand = tag.getBoolean("lastWasLeftHand");
        isAttackActive = tag.getBoolean("isAttackActive");

        if (tag.contains("lastAttackItem")) {
            CompoundTag itemTag = tag.getCompound("lastAttackItem");

            if (!itemTag.isEmpty()) {
                lastAttackItem = ItemStack.parse(provider, itemTag).orElse(ItemStack.EMPTY);
            } else {
                lastAttackItem = ItemStack.EMPTY;
            }
        } else {
            lastAttackItem = ItemStack.EMPTY;
        }

        if (tag.contains("lastStep")) {
            CompoundTag stepTag = tag.getCompound("lastStep");
            WeaponComboStep step = new WeaponComboStep();
            step.moveId = stepTag.getString("moveId");
            step.damageMultiplier = stepTag.getFloat("damageMultiplier");
            step.haste = stepTag.getFloat("haste");
            lastStep = step;
        } else {
            lastStep = null;
        }
    }

    // -------- SYNC ----------
    public void syncData(Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketPlayerComboData(this));
        } else if (entity instanceof LocalPlayer) {
            PacketDistributor.sendToServer(new C2S_PacketPlayerComboData(this));
        }
    }
}
