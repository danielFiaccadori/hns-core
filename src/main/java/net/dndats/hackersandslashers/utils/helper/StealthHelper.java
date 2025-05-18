package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Objects;

public class StealthHelper {

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static double getDynamicSightWeight(Player player, Mob mob) {
        if (player == null) return 0;

        if (isInSight(player)) {
            double weight;

            int lightLevel = getServerSideLightLevel(player);
            boolean isRaining = player.level().isRainingAt(player.blockPosition());

            weight = (100 / (1 + Math.exp(0.2 * (lightLevel - 7.5))) - 50);

            if (isRaining) weight -= 10;            // Rain reduces sight
            if (isOnBush(player)) weight -= 30;     // Bush reduces sight
            if (mob instanceof FlyingMob) weight += 30; // Flying mobs has better sight

            // Walls nearby reduce visibility
            if (player.level().getBlockState(player.blockPosition().west()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                    player.level().getBlockState(player.blockPosition().east()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                    player.level().getBlockState(player.blockPosition().north()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                    player.level().getBlockState(player.blockPosition().south()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above())) weight -= 10;

            if (!(mob instanceof FlyingMob) && isBehind(mob, player)) {
                weight -= 5 + EntityHelper.getDistanceBetweenEntities(player, mob);
            } else {
                weight += 20;
            }

            if (EntityHelper.getIsPatrolling(mob)) weight += 25;
            if (EntityHelper.getIsSearching(mob)) weight += 35;
            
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
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(surroundings, surroundings).inflate(64))) {
            if (EntityHelper.canSee(player, mob)) {
                return true;
            }
        }
        return false;
    }

    public static int getDynamicLightWeight(Entity entity) {
        Level level = entity.level();
        int light = level.isClientSide ? getClientSideLightLevel(entity) : getServerSideLightLevel(entity);

        // Sigmoid scaling: smoothly maps [0-15] to [-50, +50]
        int weight = (int) (100 / (1 + Math.exp(-0.4 * (light - 7.5))) - 50);

        if (entity.level().isNight() && entity.level().getBrightness(LightLayer.SKY, entity.blockPosition()) > 10) {
            if (weight > 0) {
                weight /= 2;
            }
        }

        return weight;
    }

    private static int getServerSideLightLevel(Entity entity) {
        Level level = entity.level();
        BlockPos position = entity.blockPosition();

        return Math.max(
                level.getBrightness(LightLayer.SKY, position),
                level.getBrightness(LightLayer.BLOCK, position)
        );
    }

    @OnlyIn(Dist.CLIENT)
    private static int getClientSideLightLevel(Entity entity) {
        if (Minecraft.getInstance().player == null || Minecraft.getInstance().level == null || entity == null) return 0;
        BlockPos pos = entity.blockPosition();

        int blockLight = Minecraft.getInstance().level.getLightEngine()
                .getLayerListener(LightLayer.BLOCK).getLightValue(pos);
        int skyLight = Minecraft.getInstance().level.getLightEngine()
                .getLayerListener(LightLayer.SKY).getLightValue(pos);

        HackersAndSlashers.LOGGER.info("Got {} of light in the client side", Math.max(blockLight, skyLight));
        return Math.max(blockLight, skyLight);
    }

    public static float getDynamicMovementFactor(Player player) {
        if (player.getSpeed() > 0) {
            float movementFactor;

            if (player.isCrouching() && player.isSprinting()) {
                movementFactor = 15;
            } else if (player.isSprinting()) {
                movementFactor = 50;
            } else if (player.isCrouching()) {
                movementFactor = 10;
            } else {
                movementFactor = 30;
            }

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

    private static float getArmorSound(Player player) {
        float armor = player.getArmorValue();
        if (HackersAndSlashers.serverConfig.armor_impact_stealthiness) {
            return 1 + (armor * 1.5F / 100);
        } else {
            return 1;
        }
    }

    public static boolean isBehind(LivingEntity target, LivingEntity behind) {
        Vec3 mobForward = Vec3.directionFromRotation(0, target.getYRot());
        Vec3 mobToPlayer = new Vec3(
                behind.getX() - target.getX(),
                behind.getY() - target.getY(),
                behind.getZ() - target.getZ()
        ).normalize();
        double angle = Math.acos(mobForward.dot(mobToPlayer)) * (180 / Math.PI);
        return angle > HackersAndSlashers.serverConfig.mob_fov;
    }

}
