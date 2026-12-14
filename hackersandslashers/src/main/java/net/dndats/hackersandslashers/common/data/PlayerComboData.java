package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayerComboData;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.utils.FancyLogger;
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
    private boolean isGrappling = false;
    private int grappledTargetId = -1;
    private boolean isGrappledToBack = false;

    public boolean isGrappling() {
        return isGrappling;
    }

    public void setGrappling(boolean grappling) {
        this.isGrappling = grappling;
    }
    
    public int getGrappledTargetId() {
        return grappledTargetId;
    }
    
    public void setGrappledTargetId(int id) {
        this.grappledTargetId = id;
    }

    public boolean isGrappledToBack() {
        return isGrappledToBack;
    }

    public void setGrappledToBack(boolean grappledToBack) {
        isGrappledToBack = grappledToBack;
    }

    // -------- ATTACK ----------

    public void tick(ServerPlayer player) {
        // Attack active state is now managed directly by packets, not duration.
    }

    public boolean isAttackActive() {
        return isAttackActive;
    }

    public void setAttackActive(boolean active) {
        this.isAttackActive = active;
        this.serverAttackTimer = 0;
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
        tag.putBoolean("isGrappling", isGrappling);
        tag.putInt("grappledTargetId", grappledTargetId);
        tag.putBoolean("isGrappledToBack", isGrappledToBack);

        if (!lastAttackItem.isEmpty()) {
            try {
                var savedTag = lastAttackItem.save(provider);
                tag.put("lastAttackItem", savedTag);
            } catch (Exception e) {
                FancyLogger.log(e);
            }
        }

        if (lastStep != null) {
            tag.put("lastStep", serializeStep(lastStep));
        }

        return tag;
    }

    /**
     * Serializes a {@link WeaponComboStep} into an NBT compound for network or persistence transport.
     */
    public static CompoundTag serializeStep(WeaponComboStep step) {
        CompoundTag stepTag = new CompoundTag();
        stepTag.putString("moveId", step.moveId != null ? step.moveId : "");
        stepTag.putFloat("damageMultiplier", step.damageMultiplier != null ? step.damageMultiplier : 1.0f);
        stepTag.putFloat("knockbackMultiplier", step.knockbackMultiplier != null ? step.knockbackMultiplier : 1.0f);
        stepTag.putFloat("haste", step.haste != null ? step.haste : 1.0f);
        if (step.hitType != null) {
            stepTag.putString("hitType", step.hitType.name());
        }
        if (step.tag != null && !step.tag.isEmpty()) {
            stepTag.putString("tag", step.tag);
        }
        if (step.sourceAbilityId != null && !step.sourceAbilityId.isEmpty()) {
            stepTag.putString("sourceAbilityId", step.sourceAbilityId);
        }
        if (step.isCrit != null) {
            stepTag.putBoolean("isCrit", step.isCrit);
        }
        return stepTag;
    }

    /**
     * Deserializes a {@link WeaponComboStep} from an NBT compound previously written by {@link #serializeStep}.
     */
    public static WeaponComboStep deserializeStep(CompoundTag stepTag) {
        WeaponComboStep step = new WeaponComboStep();
        step.moveId = stepTag.getString("moveId");
        step.damageMultiplier = stepTag.getFloat("damageMultiplier");
        step.knockbackMultiplier = stepTag.contains("knockbackMultiplier") ? stepTag.getFloat("knockbackMultiplier") : null;
        step.haste = stepTag.getFloat("haste");
        if (stepTag.contains("hitType")) {
            step.hitType = HitType.fromString(stepTag.getString("hitType"));
        }
        if (stepTag.contains("tag")) {
            step.tag = stepTag.getString("tag");
        }
        if (stepTag.contains("sourceAbilityId")) {
            step.sourceAbilityId = stepTag.getString("sourceAbilityId");
        }
        if (stepTag.contains("isCrit")) {
            step.isCrit = stepTag.getBoolean("isCrit");
        }
        return step;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        comboIndex = tag.getInt("comboIndex");
        lastWasLeftHand = tag.getBoolean("lastWasLeftHand");
        isAttackActive = tag.getBoolean("isAttackActive");
        isGrappling = tag.getBoolean("isGrappling");
        grappledTargetId = tag.getInt("grappledTargetId");
        isGrappledToBack = tag.getBoolean("isGrappledToBack");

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
            lastStep = deserializeStep(tag.getCompound("lastStep"));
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
