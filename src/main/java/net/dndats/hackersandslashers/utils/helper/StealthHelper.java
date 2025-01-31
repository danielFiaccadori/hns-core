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

public class StealthHelper {

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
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

    public static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    public static int getMovementFactor(Player player) {
        int movementFactor = 0;

        if (player.getSpeed() > 0) {
            movementFactor = player.isSprinting() ? 30 : (player.isCrouching() ? 10 : 20);
        }
        if (hasMuffledMovement(player)) movementFactor /= 2;

        return movementFactor;
    }

    private static boolean hasMuffledMovement(Player player) {
        Level level = player.level();
        BlockPos blockPos = player.blockPosition().below();
        BlockState blockState = level.getBlockState(blockPos);
        SoundType soundType = blockState.getSoundType(level, blockPos, player);
        return soundType == SoundType.WOOL;
    }

    public static float getArmorStealthReductionFactor(Player player) {
        int armor = player.getArmorValue();
        return 1.0f + (armor / 20.0f);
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

    public static boolean isInSight(Player player) {
        if (player == null) return false;
        final Vec3 surroundings = new Vec3(player.getX(), player.getY(), player.getZ());
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(32))) {
            if (EntityHelper.canSee(player, mob)) {
                return true;
            }
        }
        return false;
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
