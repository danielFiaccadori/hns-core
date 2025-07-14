package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseStimuli;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseType;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.SuspicionEntry;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MobData implements INBTSerializable<CompoundTag> {

    // Changed to final (if it not works, then remove the final)
    private final HashMap<UUID, SuspicionEntry> suspicionEntries = new LinkedHashMap<>(3);
    private final HashMap<LivingEntity, CombatStats> targets = new HashMap<>();
    private final ConcurrentHashMap<UUID, Double> sightLevels = new ConcurrentHashMap<>();

    private double patience = 100;
    private AlertState alertState = AlertState.IDLING;

    private double visionRangePenalty;
    private double listeningRangePenalty;

    public double getVisionRangePenalty() {
        return visionRangePenalty;
    }

    public void setVisionRangePenalty(double visionRangePenalty) {
        this.visionRangePenalty = visionRangePenalty;
    }

    public double getListeningRangePenalty() {
        return listeningRangePenalty;
    }

    public void setListeningRangePenalty(double hearingRangePenalty) {
        this.listeningRangePenalty = hearingRangePenalty;
    }

    public Double getPatience() {
        return patience;
    }

    public void setPatience(Double patience) {
        this.patience = Mth.clamp(patience, 0.0, 100.0);
    }

    public void addTarget(LivingEntity player) {
        targets.putIfAbsent(player, new CombatStats());
    }

    public void removeTarget(LivingEntity entity) {
        targets.remove(entity);
    }

    public void clearTargets() {
        targets.clear();
    }

    public HashMap<LivingEntity, CombatStats> queryTargets() {
        return targets;
    }

    public void setPatrolling() {
        alertState = AlertState.INVESTIGATING;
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

    public Map<UUID, SuspicionEntry> getSuspicionEntries() {
        return suspicionEntries;
    }

    public boolean hasSuspicionEntries() {
        return !suspicionEntries.isEmpty();
    }

    public void clearSuspicionEntries() {
        suspicionEntries.clear();
    }

    public void forgetSuspicionEntry(UUID target) {
        suspicionEntries.remove(target);
    }

    // TODO: lógica de mais de 3 removidas, dessa forma, na InvestigateSuspiciousActionGoal, adicionar lógica de tempo máximo de busca, que limpará automaticamente o map
    public void addSuspicionEntry(Entity target, CauseStimuli stimuli) {
        UUID entityUUID = target.getUUID();

        if (!suspicionEntries.containsKey(entityUUID)) {
            BlockPos entityBlockPos = target.getOnPos();
            SuspicionEntry suspicionEntry = new SuspicionEntry(entityBlockPos, stimuli);

            suspicionEntries.put(entityUUID, suspicionEntry);
        }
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


    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();

        tag.putString("alertState", alertState.name().toUpperCase());

        CompoundTag sightLevelsTag = new CompoundTag();
        this.sightLevels.forEach((uuid, alertLevel) -> sightLevelsTag.putDouble(uuid.toString(), alertLevel));
        tag.put("SightLevels", sightLevelsTag);

        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        this.sightLevels.clear();
        this.suspicionEntries.clear();
        this.alertState = AlertState.valueOf(tag.getString("alertState"));

        if (tag.contains("SightLevels", Tag.TAG_COMPOUND)) {
            CompoundTag sightLevelsTag = tag.getCompound("SightLevels");
            for (String key : sightLevelsTag.getAllKeys()) {
                UUID uuid = UUID.fromString(key);
                double alertLevel = sightLevelsTag.getDouble(key);
                this.sightLevels.put(uuid, alertLevel);
            }
        }
    }

}
