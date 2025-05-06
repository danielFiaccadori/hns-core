package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.api.combat.mechanics.targeting.CombatStats;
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
    private HashMap<Player, CombatStats> targets = new HashMap<>();
    private double sightLevel = 0;
    private boolean isPatrolling = false;
    private boolean isLookingAround = false;
    private String currentTarget = "";

    public void addTarget(Player player) {
        targets.putIfAbsent(player, new CombatStats());
    }

    public void removeTarget(Player player) {
        targets.remove(player);
    }

    public void clearTargets() {
        targets.clear();
    }

    public HashMap<Player, CombatStats> queryTargets() {
        return targets;
    }

    public boolean isPatrolling() {
        return isPatrolling;
    }

    public void setPatrolling(boolean patrolling) {
        isPatrolling = patrolling;
    }

    public boolean isLookingAround() {
        return isLookingAround;
    }

    public void setLookingAround(boolean lookingAround) {
        isLookingAround = lookingAround;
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
//        targets.clear();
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
        tag.putBoolean("isPatrolling", isPatrolling);
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        sightLevel = tag.getInt("sightLevel");
        isPatrolling = tag.getBoolean("isPatrolling");
        currentTarget = tag.getString("currentTarget");
    }

}
