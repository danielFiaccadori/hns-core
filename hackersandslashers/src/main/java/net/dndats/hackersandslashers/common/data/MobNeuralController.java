package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseStimuli;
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

public class MobNeuralController implements INBTSerializable<CompoundTag> {

    // Changed to final (if it not works, then make it not final :P)
    private final HashMap<UUID, SuspicionEntry> suspicionEntries = new LinkedHashMap<>();
    private final HashMap<LivingEntity, CombatStats> targets = new HashMap<>();
    private final ConcurrentHashMap<UUID, Double> sightLevels = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Byte> lastSyncedSightLevels = new ConcurrentHashMap<>();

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

    public void setInvestigating() {
        alertState = AlertState.INVESTIGATING;
    }

    public void setAlertState(AlertState alertState) {
        this.alertState = alertState;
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

    public void addSuspicionEntry(Entity target, CauseStimuli stimuli) {
        if (target instanceof Player player) {
            if (player.isCreative()) return;
            if (player.isSpectator()) return;
        }

        UUID entityUUID = target.getUUID();

        BlockPos entityBlockPos = target.getOnPos();
        SuspicionEntry suspicionEntry = new SuspicionEntry(entityBlockPos, stimuli);

        suspicionEntries.put(entityUUID, suspicionEntry);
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

    public boolean shouldSyncSightLevel(Player player, byte currentSightLevel) {
        byte lastSynced = lastSyncedSightLevels.getOrDefault(player.getUUID(), (byte) -1);
        
        if (currentSightLevel <= 0 || lastSynced == -1 || Math.abs(currentSightLevel - lastSynced) >= 5 || 
           (lastSynced < 60 && currentSightLevel >= 60) || (lastSynced >= 60 && currentSightLevel < 60)) {
            lastSyncedSightLevels.put(player.getUUID(), currentSightLevel);
            return true;
        }
        return false;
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
