package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class MobData implements INBTSerializable<CompoundTag> {

    private List<Entity> potentialTargets = new LinkedList<>();
    private HashMap<LivingEntity, CombatStats> targets = new HashMap<>();
    private ConcurrentHashMap<UUID, Double> sightLevels = new ConcurrentHashMap<>();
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
        tag.put("SightLevels", sightLevelsTag);;

        ListTag potentialTargetsTag = new ListTag();
        this.potentialTargets.forEach(entity -> potentialTargetsTag.add(NbtUtils.createUUID(entity.getUUID())));
        tag.put("PotentialTargets", potentialTargetsTag);

        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        this.sightLevels.clear();
        this.potentialTargets.clear();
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
