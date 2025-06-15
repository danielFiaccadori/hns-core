package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverride;
import net.dndats.hackersandslashers.datapacks.MobBehaviorOverrideLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.Objects;

public class StealthHelper {

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static int calculateStealthPenalties(Mob mob) {
        int totalPenalties = 0;

        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        double visionAccuracy = DatapackHelper.getOrDefault(override, o -> o.perception.visualAccuracy, 0.5);

        if (mob.level().isRaining()) {
            totalPenalties += (int) (10 * (1.0 - visionAccuracy));
        }

        return totalPenalties;
    }

    public static double getDynamicSightWeight(Player player, Mob mob) {
        if (player == null) return 0;

        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        double visionAccuracy = DatapackHelper.getOrDefault(override, o -> o.perception.visualAccuracy, 0.5);

        double weight;
        int lightLevel = getServerSideLightLevel(player);
        boolean isRaining = player.level().isRainingAt(player.blockPosition());

        weight = (100 / (1 + Math.exp(0.2 * (lightLevel - 7.5))) - 50);

        if (mob.isSleeping()) weight -= 50;     // Sleeping is a state, so mobs get globally less aware
        if (TargetSelectorHelper.containsTarget(player, mob)) weight += 50;

        // World-specific sight modifiers ----------------------------------------------------------

//        if (isRaining) {
//            double finalRainEffect = -10 * (1.0 - visionAccuracy);
//            weight += finalRainEffect;
//        }

        if (isOnBush(player)) {
            double finalBushEffect = -30 * (1.0 - visionAccuracy);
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

        if (isOnFov(mob, player)) {
            weight += 20;
        } else {
            weight -= 5 + EntityHelper.getDistanceBetweenEntities(player, mob);
        }

        if (EntityHelper.getIsPatrolling(mob)) {
            weight += DatapackHelper.getOrDefault(override, o -> o.perception.patrollingAwareness, 25);
        }

        if (EntityHelper.getIsSearching(mob)) {
            weight += DatapackHelper.getOrDefault(override, o -> o.perception.searchingAwareness, 35);
        }

        if (EntityHelper.getIsPanicking(mob)) {
            weight += DatapackHelper.getOrDefault(override, o -> o.perception.panickingAwareness, 40);
        }

        // Sigmoid scaling: smoothly maps [0-15] to [-50, +50]

        if (Objects.equals(HackersAndSlashers.serverConfig.stealth_difficulty, "HARD")) {
            return Math.max(-50, Math.min(50, weight)) + 20;
        } else if (Objects.equals(HackersAndSlashers.serverConfig.stealth_difficulty, "MEDIUM")) {
            return Math.max(-50, Math.min(50, weight)) + 10;
        } else {
            return Math.max(-50, Math.min(50, weight));
        }
    }

    private static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    public static boolean isOnFov(LivingEntity target, LivingEntity behind) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        double fieldOfView = DatapackHelper.getOrDefault(override, o -> o.perception.fieldOfView.doubleValue(), (double) HackersAndSlashers.serverConfig.mob_fov);

        Vec3 mobForward = Vec3.directionFromRotation(0, target.getYHeadRot());
        Vec3 mobToPlayer = new Vec3(
                behind.getX() - target.getX(),
                behind.getY() - target.getY(),
                behind.getZ() - target.getZ()
        ).normalize();
        double angle = Math.acos(mobForward.dot(mobToPlayer)) * (180 / Math.PI);

        return angle <= (fieldOfView / 2);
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

        return Math.max(blockLight, skyLight);
    }

    public static float getPerceivedMovementFactor(Player player, Mob mob) {
        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobBehaviorOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        double auditiveAccuracy = DatapackHelper.getOrDefault(override, o -> o.perception.auditiveAccuracy, 1.0);

        float baseMovementSoundScore;
        if (player.isCrouching() && player.isSprinting()) {
            baseMovementSoundScore = 15;
        } else if (player.isSprinting()) {
            baseMovementSoundScore = 50;
        } else if (player.isCrouching()) {
            baseMovementSoundScore = 10;
        } else {
            baseMovementSoundScore = 30;
        }

        if (hasMuffledMovement(player)) baseMovementSoundScore *= 0.5f;

        baseMovementSoundScore *= getArmorSound(player);

        return (float) (baseMovementSoundScore * auditiveAccuracy);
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
            return 1 + (armor * 1.5F / 100);
        } else {
            return 1;
        }
    }

}
