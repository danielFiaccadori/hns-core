package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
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
    private AlertState alertState = AlertState.IDLING;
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

    public void setPatrolling() {
        alertState = AlertState.PATROLLING;
    }

    public void setIdling() {
        alertState = AlertState.IDLING;
    }

    public void setSearching() {
        alertState = AlertState.SEARCHING;
    }

    public AlertState getAlertState() {
        return alertState;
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
        tag.putString("alertState", alertState.name().toUpperCase());
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        sightLevel = tag.getDouble("sightLevel");

        String state = tag.getString("alertState");
        if (state.isEmpty()) {
            alertState = AlertState.IDLING;
        } else {
            try {
                alertState = AlertState.valueOf(state.toUpperCase());
            } catch (IllegalArgumentException e) {
                System.err.println("Invalid AlertState: " + state + ". Defaulting to IDLING.");
                alertState = AlertState.IDLING;
            }
        }

        currentTarget = tag.getString("currentTarget");
    }


}
