package net.dndats.hackersandslashers.common.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class MobDetectabilityData implements INBTSerializable<CompoundTag> {

    private Set<UUID> mobMemory = new HashSet<>();
    private boolean isSearchingTarget = false;
    private int alertLevel = 0;
    private boolean isAlert = false;
    private String currentTarget = "";

    public boolean isSearchingTarget() {
        return isSearchingTarget;
    }

    public void setSearchingTarget(boolean searchingTarget) {
        isSearchingTarget = searchingTarget;
    }

    public void forgetMemory(Player player) {
        mobMemory.remove(player.getUUID());
    }

    public void addOnMemory(Player player) {
        mobMemory.add(player.getUUID());
    }

    public boolean hasOnMemory(Player player) {
        return mobMemory.contains(player.getUUID());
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
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        alertLevel = tag.getInt("alertLevel");
        isAlert = tag.getBoolean("isAlert");
        currentTarget = tag.getString("currentTarget");
    }

}
