package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class StealthHelper {

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static int calculateVisionPenalties(Mob mob) {
        int totalPenalty = 0;

        int visionRange = DatapackHelper.getMobVisionRange(mob);

        if (mob.level().isRaining()) {
            totalPenalty += Math.max(0, visionRange / 3);
        }

        if (mob.isSleeping()) {
            totalPenalty += visionRange;
        }

        return totalPenalty;
    }

    public static int calculateListeningPenalties(Mob mob) {
        int totalPenalty = 0;

        double listeningRange = DatapackHelper.getMobListeningRange(mob);
        if (mob.level().isRaining()) {
            totalPenalty += (int) Math.max(0, listeningRange / 3);
        }

        return totalPenalty;
    }

    public static double getDynamicSightWeight(Player player, Mob mob) {
        if (player == null) return 0;

        double visionAccuracy = DatapackHelper.getMobVisualAccuracy(mob);

        double weight = 0;

        // Prevents loss of target while in combat
        if (TargetSelectorHelper.containsTarget(player, mob) || EntityHelper.isInCombatWithPlayer(player, mob)) weight += 100;

        // World-specific sight modifiers ----------------------------------------------------------

        if (isOnBush(player)) {
            double finalBushEffect = -80 * (1.0 - visionAccuracy);
            weight += finalBushEffect;
        }

        if (player.level().getBlockState(player.blockPosition().west()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().east()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().north()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().south()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above())) {
            double finalCoverEffect = -10 * (1.0 - visionAccuracy);
            weight += finalCoverEffect;
        }

        // Entity-specific sight modifiers ----------------------------------------------------------

        if (EntityHelper.getIsPatrolling(mob)) {
            weight += 20;
        }

        if (EntityHelper.getIsSearching(mob)) {
            weight += 30;
        }

        if (EntityHelper.getIsPanicking(mob)) {
            weight += 40;
        }

        if (mob instanceof NeutralMob || mob instanceof AgeableMob) {
            if (isOnViewRange(mob, player) && isOnFov(mob, player)) {
                weight += 50;
            }
        }

        return Math.max(-50, Math.min(50, weight));
    }

    // TODO: improve this to be more intelligent
    public static double getDynamicDecayRate(Player player, Mob mob) {
        if (player == null || mob == null) return 0;

        double visionAccuracy = DatapackHelper.getMobVisualAccuracy(mob);
        double sightWeight = getDynamicSightWeight(player, mob);

        // Decay rate is inversely proportional to sight weight and vision accuracy
        double decayRate = Math.max(0, 50 - (sightWeight * 2) - (visionAccuracy * 10));

        // Ensure decay rate is within reasonable bounds
        return Mth.clamp(decayRate / 10, 1, 1);
    }

    public static boolean isOnPersonalSpace(Player player, Mob mob) {
        if (player == null || mob == null) return false;

        AABB personalSpace = mob.getBoundingBox();
        AABB playerBoundingBox = player.getBoundingBox();

        return personalSpace.inflate(0.5).intersects(playerBoundingBox);
    }

    private static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    public static boolean isOnViewRange(Mob mob, LivingEntity observed) {
        int mobVisionRange = DatapackHelper.getMobVisionRange(mob);

        return mob.distanceToSqr(observed) <= mobVisionRange * mobVisionRange;
    }

    public static boolean isOnFov(LivingEntity target, LivingEntity behind) {
        double fieldOfView = DatapackHelper.getMobFov(target);

        Vec3 mobForward3D = Vec3.directionFromRotation(0, target.getYHeadRot());
        Vec3 mobForward2D = new Vec3(mobForward3D.x, 0, mobForward3D.z).normalize();

        Vec3 mobToPlayer2D = new Vec3(
                behind.getX() - target.getX(),
                0.0,
                behind.getZ() - target.getZ()
        ).normalize();

        double angle = Math.acos(mobForward2D.dot(mobToPlayer2D)) * (180 / Math.PI);

        return angle <= (fieldOfView / 2) && EntityHelper.hasLoS(behind, target);
    }

    public static int getDynamicLightWeight(Entity entity, Mob observer) {
        Level level = entity.level();
        int actualLightLevel = level.isClientSide ? getLightLevelAtEntityClient(entity) : getLightLevelAtEntity(entity);
        int lightSensibility = DatapackHelper.getMobLightSensibility(observer);

        int effectiveLightLevel = Mth.clamp(actualLightLevel * lightSensibility, 0, 15);

        // Sigmoid scaling: smoothly maps [0-15] to [-50, +50]
        int weight = (int) (100 / (1 + Math.exp(-0.4 * (effectiveLightLevel - 7.5))) - 50);

        if (entity.level().isNight() && entity.level().getBrightness(LightLayer.SKY, entity.blockPosition()) > 10) {
            if (weight > 0) {
                weight /= 2;
            }
        }

        return weight;
    }

    private static int getLightLevelAtEntity(Entity entity) {
        Level level = entity.level();
        BlockPos position = entity.blockPosition();

        return Math.max(
                level.getBrightness(LightLayer.SKY, position),
                level.getBrightness(LightLayer.BLOCK, position)
        );
    }

    @OnlyIn(Dist.CLIENT)
    private static int getLightLevelAtEntityClient(Entity entity) {
        if (Minecraft.getInstance().player == null || Minecraft.getInstance().level == null || entity == null) return 0;
        if (entity.level().isClientSide()) {
            BlockPos pos = entity.blockPosition();

            int blockLight = Minecraft.getInstance().level.getLightEngine()
                    .getLayerListener(LightLayer.BLOCK).getLightValue(pos);
            int skyLight = Minecraft.getInstance().level.getLightEngine()
                    .getLayerListener(LightLayer.SKY).getLightValue(pos);

            return Math.max(blockLight, skyLight);
        }
        return 0;
    }

    public static float getPerceivedMovementFactor(Player player, Mob mob) {
        double auditiveAccuracy = DatapackHelper.getMobAuditiveAccuracy(mob);

        float baseMovementSoundScore;
        if (player.isCrouching() && player.isSprinting()) {
            baseMovementSoundScore = 30;
        } else if (player.isSprinting()) {
            baseMovementSoundScore = 50;
        } else if (player.isCrouching()) {
            baseMovementSoundScore = 20;
        } else {
            baseMovementSoundScore = 40;
        }

        if (hasMuffledMovement(player)) baseMovementSoundScore *= 0.5f;

        baseMovementSoundScore *= getArmorSound(player);
        return Math.max(0, (float) (baseMovementSoundScore * auditiveAccuracy) - EntityHelper.getDistanceBetweenEntities(player, mob));
    }

    public static boolean hasMuffledMovement(Player player) {
        Level level = player.level();
        BlockPos blockPos = player.blockPosition().below();
        BlockState blockState = level.getBlockState(blockPos);
        SoundType soundType = blockState.getSoundType(level, blockPos, player);
        return soundType == SoundType.WOOL;
    }

    public static float getArmorSound(Player player) {
        float armor = player.getArmorValue();
        if (HackersAndSlashers.serverConfig.armor_impact_stealthiness) {
            return 1 + (armor * 2F / 100);
        } else {
            return 1;
        }
    }

}
