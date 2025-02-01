package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

public class StealthHelper {

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static double getDynamicSightWeight(Player player, Mob mob) {
        if (player == null) return 0;

        if (isInSight(player)) {
            double weight;
            int lightLevel = lightLevel(player);
            boolean isNight = player.level().isNight();
            boolean isRaining = player.level().isRaining();
            boolean isThundering = player.level().isThundering();

            weight = (100 / (1 + Math.exp(0.2 * (lightLevel - 7.5))) - 50);

            if (isNight) weight -= 5;              // Night increases visibility weight
            if (isRaining) weight -= 10;            // Rain makes it harder to stay unseen
            if (isThundering) weight -= 15;         // Thunderstorms make visibility even worse
            if (isOnBush(player)) weight -= 15;     // Staying on bushes makes player harder to see

            if (isPlayerBehind(mob, player)) {
                weight -= 20;
            } else {
                weight += 10;
            }

            if (EntityHelper.getIsPatrolling(mob)) weight += 20;
            
            // Sigmoid scaling: smoothly maps [0-15] to [-50, +50]
            if (Objects.equals(HackersAndSlashers.serverConfig.stealth_difficulty, "HARD")) {
                return Math.max(-50, Math.min(50, weight)) + 20;
            } else if (Objects.equals(HackersAndSlashers.serverConfig.stealth_difficulty, "MEDIUM")) {
                return Math.max(-50, Math.min(50, weight)) + 10;
            } else {
                return Math.max(-50, Math.min(50, weight));
            }
        }
        return 0;
    }

    private static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    private static boolean isInSight(Player player) {
        if (player == null) return false;
        final Vec3 surroundings = new Vec3(player.getX(), player.getY(), player.getZ());
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32))) {
            if (EntityHelper.canSee(player, mob)) {
                return true;
            }
        }
        return false;
    }

    public static int getDynamicLightWeight(Entity entity) {
        int light = lightLevel(entity);

        // Sigmoid scaling: smoothly maps [0-15] to [-50, +50]
        int weight = (int) (100 / (1 + Math.exp(-0.4 * (light - 7.5))) - 50);

        if (entity.level().isNight() && entity.level().getBrightness(LightLayer.SKY, entity.blockPosition()) > 10) {
            if (weight > 0) {
                weight /= 2;
            }
        }

        return weight;
    }

    private static int lightLevel(Entity entity) {
        Level level = entity.level();
        BlockPos position = entity.blockPosition();

        return Math.max(
                level.getBrightness(LightLayer.SKY, position),
                level.getBrightness(LightLayer.BLOCK, position)
        );
    }

    public static double getDynamicMovementFactor(Player player) {
        if (player.getSpeed() > 0) {
            double movementFactor = player.isSprinting() ? 50 : (player.isCrouching() ? 20 : 30);
            if (hasMuffledMovement(player)) movementFactor /= 2;

            return movementFactor * getArmorSound(player);
        }
        return 0;
    }

    private static boolean hasMuffledMovement(Player player) {
        Level level = player.level();
        BlockPos blockPos = player.blockPosition().below();
        BlockState blockState = level.getBlockState(blockPos);
        SoundType soundType = blockState.getSoundType(level, blockPos, player);
        return soundType == SoundType.WOOL;
    }

    private static double getArmorSound(Player player) {
        double armor = player.getArmorValue();
        if (HackersAndSlashers.serverConfig.armor_impact_stealthiness) {
            return 1.0 + (armor / 100);
        } else {
            return 1;
        }
    }

    public static boolean isPlayerBehind(LivingEntity target, Player player) {
        Vec3 mobForward = Vec3.directionFromRotation(0, target.getYRot());
        Vec3 mobToPlayer = new Vec3(
                player.getX() - target.getX(),
                player.getY() - target.getY(),
                player.getZ() - target.getZ()
        ).normalize();
        double angle = Math.acos(mobForward.dot(mobToPlayer)) * (180 / Math.PI);
        return angle > HackersAndSlashers.serverConfig.mob_fov;
    }

    public static void mobAlertSetter(Player player) {
        if (player == null) return;
        final Vec3 surroundings = new Vec3(player.getX(), player.getY(), player.getZ());
        player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32)).forEach(mob -> {
            if (mob.getPersistentData().contains("is_alert")) {
                EntityHelper.setAlert(mob, EntityHelper.canSee(player, mob));
            }
        });

    }

}
