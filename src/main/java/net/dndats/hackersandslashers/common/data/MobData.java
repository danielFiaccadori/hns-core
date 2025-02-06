package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.api.combat.mechanics.targeting.AggroStats;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;

public class MobData implements INBTSerializable<CompoundTag> {

    private List<Entity> mobMemory = new LinkedList<>();
    private HashMap<Player, AggroStats> aggroSelector = new HashMap<>();
    private double sightLevel = 0;
    private boolean isAlert = false;
    private boolean isPatrolling = false;
    private String currentTarget = "";

    public void addTarget(Player player) {
        aggroSelector.put(player, new AggroStats());
    }

    public void removeTarget(Player player) {
        aggroSelector.remove(player);
    }

    public void clearTargets() {
        aggroSelector.clear();
    }

    public HashMap<Player, AggroStats> queryTargets() {
        return aggroSelector;
    }

    public boolean isPatrolling() {
        return isPatrolling;
    }

    public void setPatrolling(boolean patrolling) {
        isPatrolling = patrolling;
    }

    public List<Entity> getMobMemory() {
        return mobMemory;
    }

    public Entity getLastMemory() {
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
//        aggroSelector.clear();
    }

    public void forgetMemory(Entity target) {
        mobMemory.remove(target);
    }

    public void addOnMemory(Entity target) {
        if (!mobMemory.contains(target)) {
            mobMemory.add(target);
            if (mobMemory.size() > 3) {
                mobMemory.removeFirst();
            }
        }
    }

    public boolean hasOnMemory(Entity target) {
        return mobMemory.contains(target);
    }

    public double getSightLevel() {
        return sightLevel;
    }

    public void setSightLevel(double sightLevel) {
        this.sightLevel = sightLevel;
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
        tag.putDouble("sightLevel", sightLevel);
        tag.putBoolean("isAlert", isAlert);
        tag.putBoolean("isPatrolling", isPatrolling);
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        sightLevel = tag.getInt("sightLevel");
        isAlert = tag.getBoolean("isAlert");
        isPatrolling = tag.getBoolean("isPatrolling");
        currentTarget = tag.getString("currentTarget");
    }

}
