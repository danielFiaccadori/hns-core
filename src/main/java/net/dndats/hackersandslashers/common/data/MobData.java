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

    private List<Entity> potentialTargets = new LinkedList<>();
    private HashMap<Player, CombatStats> targets = new HashMap<>();
    private double sightLevel = 0;
    private AlertState alertState = AlertState.IDLING;

    private int visionRangePenalty;
    private int listeningRangePenalty;

    private String currentTarget = "";

    public int getVisionRangePenalty() {
        return visionRangePenalty;
    }

    public void setVisionRangePenalty(int visionRangePenalty) {
        this.visionRangePenalty = visionRangePenalty;
    }

    public int getListeningRangePenalty() {
        return listeningRangePenalty;
    }

    public void setListeningRangePenalty(int hearingRangePenalty) {
        this.listeningRangePenalty = hearingRangePenalty;
    }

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

    public List<Entity> getPotentialTargets() {
        return potentialTargets;
    }

    public Entity getLastPotentialTarget() {
        if (hasPotentialTargets()) {
            return potentialTargets.getLast();
        }
        return null;
    }

    public boolean hasPotentialTargets() {
        return !potentialTargets.isEmpty();
    }

    public void clearPotentialTargets() {
        potentialTargets.clear();
//        targets.clear();
    }

    public void forgetPotentialTarget(Entity target) {
        potentialTargets.remove(target);
    }

    public void addPotentialTarget(Entity target) {
        if (!potentialTargets.contains(target)) {
            potentialTargets.add(target);
            if (potentialTargets.size() > 3) {
                potentialTargets.removeFirst();
            }
        }
    }

    public boolean hasPotentialTarget(Entity target) {
        return potentialTargets.contains(target);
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
