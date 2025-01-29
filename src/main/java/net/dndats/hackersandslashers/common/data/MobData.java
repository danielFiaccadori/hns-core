package net.dndats.hackersandslashers.common.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.LinkedList;
import java.util.List;

public class MobData implements INBTSerializable<CompoundTag> {

    private List<Player> mobMemory = new LinkedList<>();
    private int alertLevel = 0;
    private boolean isAlert = false;
    private boolean isPatrolling = false;
    private String currentTarget = "";

    public boolean isPatrolling() {
        return isPatrolling;
    }

    public void setPatrolling(boolean patrolling) {
        isPatrolling = patrolling;
    }

    public List<Player> getMobMemory() {
        return mobMemory;
    }

    public Player getLastMemory() {
        if (hasMemories()) {
            return mobMemory.getLast();
        }
        return null;
    }

    public boolean hasMemories() {
        return !mobMemory.isEmpty();
    }

    public void clearMemory() {
        mobMemory.clear();
    }

    public void forgetMemory(Player player) {
        mobMemory.remove(player);
    }

    public void addOnMemory(Player player) {
        if (!mobMemory.contains(player)) {
            mobMemory.add(player);
            if (mobMemory.size() > 3) {
                mobMemory.removeFirst();
            }
        }
    }

    public boolean hasOnMemory(Player player) {
        return mobMemory.contains(player);
    }

    public int getAlertLevel() {
        return alertLevel;
    }

    public void setAlertLevel(int alertLevel) {
        this.alertLevel = alertLevel;
    }

    public boolean isAlert() {
        return isAlert;
    }

    public void setAlert(boolean alert) {
        isAlert = alert;
    }

    public String getCurrentTarget() {
        return currentTarget;
    }

    public void setCurrentTarget(String currentTarget) {
        this.currentTarget = currentTarget;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("alertLevel", alertLevel);
        tag.putBoolean("isAlert", isAlert);
        tag.putBoolean("isPatrolling", isPatrolling);
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        alertLevel = tag.getInt("alertLevel");
        isAlert = tag.getBoolean("isAlert");
        isPatrolling = tag.getBoolean("isPatrolling");
        currentTarget = tag.getString("currentTarget");
    }

}
