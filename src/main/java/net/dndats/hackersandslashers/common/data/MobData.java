package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.*;

public class MobData implements INBTSerializable<CompoundTag> {

    private List<Entity> potentialTargets = new LinkedList<>();
    private HashMap<LivingEntity, CombatStats> targets = new HashMap<>();
    private HashMap<UUID, Double> sightLevels = new HashMap<>();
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

    public void addTarget(LivingEntity player) {
        targets.putIfAbsent(player, new CombatStats());
    }

    public void removeTarget(LivingEntity player) {
        targets.remove(player);
    }

    public void clearTargets() {
        targets.clear();
    }

    public HashMap<LivingEntity, CombatStats> queryTargets() {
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

    public Map<UUID, Double> getSightedPlayers() {
        return sightLevels;
    }

    public double getAlertForPlayer(Player player) {
        return sightLevels.getOrDefault(player.getUUID(), 0.0);
    }

    public void setAlertForPlayer(Player player, double alertLevel) {
        double clampedAlert = Mth.clamp(alertLevel, 0, 100);

        if (clampedAlert <= 0) {
            sightLevels.remove(player.getUUID());
        } else {
            sightLevels.put(player.getUUID(), clampedAlert);
        }
    }

    public void increaseAlertForPlayer(Player player, double amount) {
        double currentAlert = getAlertForPlayer(player);
        setAlertForPlayer(player, currentAlert + amount);
    }

    public Optional<Player> getHighestAlertTarget(Level level) {
        if (sightLevels.isEmpty()) {
            return Optional.empty();
        }

        return sightLevels.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(entry -> level.getPlayerByUUID(entry.getKey()));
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
        tag.putString("alertState", alertState.name().toUpperCase());
        tag.putString("currentTarget", currentTarget);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        String state = tag.getString("alertState");
        if (state.isEmpty()) {
            alertState = AlertState.IDLING;
        } else {
            try {
                alertState = AlertState.valueOf(state.toUpperCase());
            } catch (IllegalArgumentException e) {
                alertState = AlertState.IDLING;
            }
        }

        currentTarget = tag.getString("currentTarget");
    }

}
