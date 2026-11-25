package net.dndats.hackersandslashers.impl.combat.resources.reward;

import net.dndats.hackersandslashers.impl.combat.mechanics.targeting.CombatStats;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Handles the proportional XP distribution calculation for group combat.
 *
 * Formula:
 *   XP Base        = mob's default experience reward
 *   Group Bonus    = (numPlayers - 1) × 20%  (only players count, not allies)
 *   Total Pool     = XP Base × (1 + Group Bonus)
 *   Per-player XP  = Total Pool × (playerScore / totalScore)
 *
 * Allies (wolves, tamed entities) contribute to their owner's combat score
 * but with a diminishing factor based on the number of allies, and they
 * do NOT count towards the group bonus nor receive their own orb.
 *
 * Players with less than 5% participation do not receive a RewardOrb.
 */
public class RewardManager {

    private static final double GROUP_BONUS_PER_PLAYER = 0.20;
    private static final double MINIMUM_PARTICIPATION = 0.05;

    /**
     * Additional entity types that should be treated as players for reward purposes.
     * This allows compatibility with testing mods like Fake Players.
     */
    private static final Set<ResourceLocation> ACCEPTED_PLAYER_TYPES = Set.of(
            ResourceLocation.fromNamespaceAndPath("players", "fake_player"),
            ResourceLocation.fromNamespaceAndPath("player", "fake_players")
    );

    /**
     * Checks whether a LivingEntity should be treated as a player for
     * reward distribution purposes. Accepts real players and configured
     * fake player entity types.
     */
    public static boolean isPlayerLike(LivingEntity entity) {
        if (entity instanceof Player) return true;

        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return ACCEPTED_PLAYER_TYPES.contains(typeId);
    }

    /**
     * Checks if a mob death should trigger group XP distribution and spawns RewardOrbs.
     * Returns true if group rewards were distributed (so vanilla XP should be cancelled).
     */
    public static boolean tryDistributeGroupRewards(Mob mob, Entity killer) {
        if (mob.level().isClientSide()) return false;
        if (!(mob.level() instanceof ServerLevel serverLevel)) return false;
        if (!TargetSelectorHelper.hasTargets(mob)) return false;

        HashMap<LivingEntity, CombatStats> targets = TargetSelectorHelper.getTargets(mob);

        // Separate player-like entities from allies and build the consolidated score map
        Map<LivingEntity, Double> playerScores = new HashMap<>();
        Set<LivingEntity> allPlayers = new HashSet<>();
        Map<LivingEntity, Integer> allyCountPerPlayer = new HashMap<>();

        for (Map.Entry<LivingEntity, CombatStats> entry : targets.entrySet()) {
            LivingEntity entity = entry.getKey();
            CombatStats stats = entry.getValue();

            if (isPlayerLike(entity)) {
                allPlayers.add(entity);
                playerScores.merge(entity, stats.getCombatScore(), Double::sum);
            } else if (entity instanceof OwnableEntity ownable && ownable.getOwner() instanceof LivingEntity owner && isPlayerLike(owner)) {
                // Ally entity — attribute score to owner with diminishing returns
                allPlayers.add(owner);
                allyCountPerPlayer.merge(owner, 1, Integer::sum);
                playerScores.merge(owner, stats.getCombatScore(), Double::sum);
            }
        }

        // Only distribute group rewards if 2+ players participated
        if (allPlayers.size() < 2) return false;

        // Apply ally diminishing factor: reduce ally contributions proportionally
        for (Map.Entry<LivingEntity, Integer> entry : allyCountPerPlayer.entrySet()) {
            LivingEntity owner = entry.getKey();
            int numAllies = entry.getValue();

            // Get the owner's personal combat stats
            CombatStats ownerStats = targets.get(owner);
            double ownerPersonalScore = ownerStats != null ? ownerStats.getCombatScore() : 0;

            // Recalculate: personal score stays full, ally portion gets reduced
            double currentTotal = playerScores.getOrDefault(owner, 0.0);
            double allyPortion = currentTotal - ownerPersonalScore;
            double allyReductionFactor = 1.0 / (1.0 + numAllies); // diminishing: 1/2, 1/3, 1/4...
            double adjustedTotal = ownerPersonalScore + (allyPortion * allyReductionFactor);

            playerScores.put(owner, adjustedTotal);
        }

        // Calculate total combined score
        double totalScore = playerScores.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalScore <= 0) return false;

        // XP formula
        int xpBase = mob.getExperienceReward(serverLevel, killer);
        int numPlayers = allPlayers.size();
        double groupBonus = (numPlayers - 1) * GROUP_BONUS_PER_PLAYER;
        double totalPool = xpBase * (1.0 + groupBonus);

        // Spawn a RewardOrb for each qualifying player
        Vec3 spawnPos = mob.position().add(0, 0.5, 0);

        for (LivingEntity playerLike : allPlayers) {
            double score = playerScores.getOrDefault(playerLike, 0.0);
            double participation = score / totalScore;

            // Skip players below minimum participation threshold
            if (participation < MINIMUM_PARTICIPATION) continue;

            int xpReward = Math.max(1, (int) Math.round(totalPool * participation));

            // Get the color from the player's CombatStats
            CombatStats stats = targets.get(playerLike);
            Vec3 color = stats != null ? stats.getRGBColorWeighted() : new Vec3(1, 1, 1);

            RewardOrbEntity orb = new RewardOrbEntity(
                    mob.level(),
                    spawnPos.x, spawnPos.y, spawnPos.z,
                    xpReward,
                    playerLike.getUUID(),
                    (float) color.x, (float) color.y, (float) color.z,
                    (float) participation
            );

            mob.level().addFreshEntity(orb);
        }

        return true;
    }
}
