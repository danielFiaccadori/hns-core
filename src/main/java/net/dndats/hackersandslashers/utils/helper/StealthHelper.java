package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseType;
import net.dndats.hackersandslashers.impl.manager.stats.ArmorWeights;
import net.dndats.hackersandslashers.impl.manager.stats.WeightStats;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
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

import java.util.List;
import java.util.Optional;
import net.dndats.hackersandslashers.common.setup.ModTags;

public class StealthHelper {

    public static boolean isAbsoluteStealthPlayerNearby(Mob mob, double radius) {
        return mob.level().getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(radius)).stream()
                .anyMatch(p -> p.getActiveEffects().stream().anyMatch(e -> e.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH)));
    }

    public static double getSneakiness(Player player) {
        return PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static float calculateVisionRangePenalties(Mob mob) {
        float multiplier = 1.0f;

        if (mob.isSleeping()) {
            return 0.0f;
        }

        int lightLevel = StealthHelper.getLightLevelAtEntity(mob);
        multiplier *= 0.4f + (lightLevel / 15.0f) * 0.6f;

        if (mob.level().isRaining() && mob.level().canSeeSky(mob.blockPosition())) {
            multiplier *= 0.66f;
        }

        return Mth.clamp(multiplier, 0.0f, 1.0f);
    }

    public static float calculateListeningRangePenalties(Mob mob) {
        float multiplier = 1.0f;

        if (mob.level().isRaining() && mob.level().canSeeSky(mob.blockPosition())) {
            multiplier *= 0.66f;
        }

        return Mth.clamp(multiplier, 0.0f, 1.0f);
    }

    /**
     * <p color="green"><b>Effective visual accuracy = </b>clamp( baseVision * (1 - playerSneakiness/100.0), 0.0, maxBonus )</p>
     */
    public static double getDynamicSightWeight(Player player, Mob mob) {
        if (player == null) return 0;

        double baseVision       = DatapackHelper.getMobVisualAccuracy(mob);
        double playerSneakiness = PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
        double sneakFactor = 1.0 - (playerSneakiness / 100.0);

        double effectiveVisionAccuracy = Math.clamp(baseVision * sneakFactor, 0.0, /*maxBonus*/2.0);

        double weight = 0;

        if (isOnBush(player)) {
            double finalBushEffect = -80 * (1.0 - effectiveVisionAccuracy);
            weight += finalBushEffect;
        }

        if (player.level().getBlockState(player.blockPosition().west()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().east()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().north()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above()) ||
                player.level().getBlockState(player.blockPosition().south()).isCollisionShapeFullBlock(player.level(), player.blockPosition().above())) {
            double finalCoverEffect = -10 * (1.0 - effectiveVisionAccuracy);
            weight += finalCoverEffect;
        }

        // Entity-specific sight modifiers ----------------------------------------------------------

        if (EntityHelper.getIsInvestigating(mob)) {
            weight += 20;
        }

        if (EntityHelper.getIsSearching(mob)) {
            weight += 30;
        }

        if (EntityHelper.getIsPanicking(mob)) {
            weight += 40;
        }

        if (player.isCurrentlyGlowing()) {
            weight += 50;
        }

        if (mob instanceof NeutralMob || mob instanceof AgeableMob) {
            if (isOnViewRadius(mob, player) && isOnFov(mob, player)) {
                weight += 50;
            }
        }

        weight += (100 - EntityHelper.getPatience(mob));

        return Math.max(-50, Math.min(50, weight));
    }

    /**
     * <p color="green"><b>Effective auditive accuracy = </b>clamp( baseAudition * (1 - playerSneakiness/100.0), 0.0, maxBonus )</p>
     */
    public static void processPlayerStepSound(float originalVolume, Player player) {
        if (originalVolume <= 0.0f) {
            return;
        }

        float soundReach = originalVolume * 16.0f;

        AABB soundVolumeBasedArea = new AABB(player.blockPosition()).inflate(soundReach);
        List<Mob> nearbyMobs = player.level().getEntitiesOfClass(Mob.class, soundVolumeBasedArea);

        for (Mob mob : nearbyMobs) {
            if (!DatapackHelper.hasMobTrueVision(mob)) {
                double mobHearingRange = DatapackHelper.getMobListeningRange(mob);
                double effectiveHearingRange = Math.min(soundReach, mobHearingRange);
                double effectiveHearingRangeSqr = effectiveHearingRange * effectiveHearingRange;

                double distanceToPlayerSqr = mob.distanceToSqr(player);

                if (distanceToPlayerSqr <= effectiveHearingRangeSqr) {
                    // Makes mob alert if sight level greater than 40
                    if (EntityHelper.getSightLevel(player, mob) > 40) {
                        EntityHelper.addSuspicionEntry(mob, player, CauseType.Sound.SOUND_FOOTSTEP);
                    } else if (EntityHelper.getSightLevel(player, mob) > 20) {
                        EntityHelper.setAlertState(mob, AlertState.SEARCHING);
                    }

                    double alertPoints = originalVolume * 200.0;

                    // Important: this applies a target persistence on limited vision mobs for balance
                    boolean hasLimitedVisionRange = DatapackHelper.getMobVisionRange(mob) <= 10;

                    double baseAudition = DatapackHelper.getMobAuditiveAccuracy(mob);
                    double playerSneakiness = PlayerHelper.getAttributeValue(player, ModAttributes.SNEAKINESS);
                    double sneakFactor = 1.0 - (playerSneakiness / 100.0);

                    double effectiveAuditiveAccuracy = Math.clamp(baseAudition * sneakFactor, 0.0, /*maxBonus*/2.0);

                    alertPoints *= effectiveAuditiveAccuracy;

                    if (effectiveHearingRange > 0) {
                        double distance = Math.sqrt(distanceToPlayerSqr);
                        double proximityFactor = 1.0 - (distance / effectiveHearingRange);
                        alertPoints *= proximityFactor;
                    }

                    if (alertPoints > 0) {
                        double currentAlert = EntityHelper.getSightLevel(player, mob);
                        double newAlertLevel = Math.clamp(currentAlert + alertPoints, 0, 100);

                        EntityHelper.setSightLevel(player, mob, hasLimitedVisionRange ? 100 : newAlertLevel);
                    }
                }
            }
        }
    }

    @Deprecated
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

        if (StealthHelper.isOnFov(mob, player)) {
            // If the mob is looking at the player, we consider a larger personal space
            personalSpace = personalSpace.inflate(0.75);
        } else {
            // If the mob is not looking at the player, we consider a smaller personal space
            personalSpace = personalSpace.inflate(0.25);
        }

        return personalSpace.intersects(playerBoundingBox);
    }

    public static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    public static boolean isOnViewRadius(Mob mob, LivingEntity observed) {
        double mobVisionRange = DatapackHelper.getMobVisionRange(mob);

        return mob.distanceToSqr(observed) <= mobVisionRange * mobVisionRange;
    }

    public static boolean isOnFov(LivingEntity target, LivingEntity behind) {
        double fieldOfView = DatapackHelper.getMobFov(target);

        return isOnFov(target, behind, fieldOfView);
    }

    public static boolean isOnFov(LivingEntity target, LivingEntity behind, double fov) {
        Vec3 mobForward3D = Vec3.directionFromRotation(target.getXRot(), target.getYHeadRot());

        Vec3 eyePos = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        // Using player's bounding box center or eye height for a more accurate 3D check
        Vec3 playerPos = new Vec3(behind.getX(), behind.getBoundingBox().getCenter().y, behind.getZ());
        
        Vec3 mobToPlayer3D = playerPos.subtract(eyePos).normalize();

        double dotProduct = Math.max(-1.0, Math.min(1.0, mobForward3D.dot(mobToPlayer3D)));
        double angle = Math.acos(dotProduct) * (180.0 / Math.PI);

        return angle <= (fov / 2.0) && EntityHelper.hasLoS(behind, target);
    }


    public static int getDynamicLightWeight(Entity entity, Mob observer) {
        Level level = entity.level();
        int actualLightLevel = level.isClientSide ? getLightLevelAtEntityClient(entity) : getLightLevelAtEntity(entity);

        float lightSensibility = DatapackHelper.getMobLightSensibility(observer);

        float effectiveLightLevel = Mth.clamp(actualLightLevel + lightSensibility, 0, 15);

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

    public static boolean hasMuffledMovement(Player player) {
        Level level = player.level();
        BlockPos blockPos = player.blockPosition().below();
        BlockState blockState = level.getBlockState(blockPos);
        SoundType soundType = blockState.getSoundType(level, blockPos, player);
        return soundType == SoundType.WOOL;
    }

    public static WeightStats getArmorWeight(ArmorItem armorItem, Player player) {
        WeightStats weightStats = new WeightStats();

        if (armorItem.getToughness() > 0) {
            weightStats.armorWeight = ArmorWeights.HEAVY;
            return weightStats;
        }

        int chestplateDefenseProxy = armorItem.getMaterial().value().getDefense(ArmorItem.Type.CHESTPLATE);

        if (chestplateDefenseProxy <= 3) {
            weightStats.armorWeight = ArmorWeights.LIGHT;
            return weightStats;
        }

        weightStats.armorWeight = ArmorWeights.MEDIUM;
        return weightStats;
    }

    public static float getArmorSoundWeightMultiplier(Player player) {
        List<EquipmentSlot> slotsByProminence = List.of(
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.HEAD,
                EquipmentSlot.FEET
        );

        float totalProminentWeight = 0;

        for (EquipmentSlot slot : slotsByProminence) {
            ItemStack armorPiece = player.getItemBySlot(slot);

            if (!armorPiece.isEmpty() && armorPiece.getItem() instanceof ArmorItem armorItem) {
                WeightStats armorCategory = getArmorWeight(armorItem, player);
                ArmorWeights armorWeight = armorCategory.armorWeight;

                if (armorWeight.equals(ArmorWeights.LIGHT)) totalProminentWeight += 0;
                if (armorWeight.equals(ArmorWeights.MEDIUM)) totalProminentWeight += 10;
                if (armorWeight.equals(ArmorWeights.HEAVY)) totalProminentWeight += 20;
            }
        }

        return 1 + (totalProminentWeight * 2F / 100);
    }

    /**
     * Calculates the produced final volume of the armor overlay (at mixin).
     * <p>
     * Formula:
     * <p color="green">
     * <b>baseVolume</b> = min( (totalWeight / 4.0) * 0.075, 0.075 )
     * </p>
     * Where:
     * - totalWeight:
     *   - Light armor = 0.25
     *   - Medium armor = 0.5
     *   - Heavy armor = 1.0
     *   - Chest/Legs are 1.5x more prominent than Head/Feet
     */
    public static float getArmorSoundWeightProduced(Player player) {
        List<EquipmentSlot> slotsByProminence = List.of(
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.HEAD,
                EquipmentSlot.FEET
        );

        final float LIGHT_FACTOR = 0.25f;
        final float MEDIUM_FACTOR = 0.5f;
        final float HEAVY_FACTOR = 1.0f;

        float totalWeight = 0.0f;

        for (EquipmentSlot slot : slotsByProminence) {
            ItemStack armorPiece = player.getItemBySlot(slot);

            if (!armorPiece.isEmpty() && armorPiece.getItem() instanceof ArmorItem armorItem) {
                ArmorWeights armorWeight = getArmorWeight(armorItem, player).armorWeight;

                float slotWeight = switch (armorWeight) {
                    case LIGHT  -> LIGHT_FACTOR;
                    case MEDIUM -> MEDIUM_FACTOR;
                    case HEAVY  -> HEAVY_FACTOR;
                };

                float prominence = (slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS) ? 1.5f : 1.0f;
                totalWeight += slotWeight * prominence;
            }
        }

        return Math.min((totalWeight / 4.0f) * 0.075f, 0.075f);
    }

    public static Optional<Holder<SoundEvent>> getProminentArmorSound(LivingEntity entity) {
        List<EquipmentSlot> slotsByProminence = List.of(
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.HEAD,
                EquipmentSlot.FEET
        );

        for (EquipmentSlot slot : slotsByProminence) {
            ItemStack armorPiece = entity.getItemBySlot(slot);

            if (!armorPiece.isEmpty() && armorPiece.getItem() instanceof ArmorItem armorItem) {
                return Optional.of(armorItem.getEquipSound());
            }
        }

        return Optional.empty();
    }

}
