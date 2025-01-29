package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Map;
import java.util.Objects;

public class PlayerHelper {

    private static final double HEAVY_ATTACK_SPEED = 1.4;
    private static final double LIGHT_ATTACK_SPEED = 1.9;

    private static final Map<String, AttributeModifier> PARRY_MODIFIERS = Map.of(
            "heavy", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_heavy_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE),
            "generic", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_generic_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE),
            "light", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_light_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE)
    );

    // Checkers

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

    public static double getSneakiness(Player player) {
        return getAttributeValue(player, ModAttributes.SNEAKINESS);
    }

    public static float getSneakyAttackFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.SNEAKY_ATTACK_POWER);
    }

    public static float getRiposteFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.RIPOSTE_POWER);
    }

    public static float getHeadshotFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.HEADSHOT_POWER);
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

    public static boolean isOnBush(Player player) {
        Block block = player.level().getBlockState(player.blockPosition()).getBlock();
        return block instanceof BushBlock;
    }

    public static boolean isMoving(Player player) {
        return player.getSpeed() > 0;
    }

    public static boolean isParrying(Player player) {
        return player.getData(ModData.IS_PARRYING).getIsParrying();
    }

    public static boolean isBashing(Player player) {
        return player.getData(ModData.IS_BASHING).isBashing();
    }

    public static int getVisibilityLevel(Player player) {
        return player == null ? 0 : player.getData(ModData.VISIBILITY_LEVEL).getVisibilityLevel();
    }

    public static void updateVisibilityLevel(Player player, int newVisibilityLevel) {
        if (PlayerHelper.getVisibilityLevel(player) != newVisibilityLevel) {
            player.getData(ModData.VISIBILITY_LEVEL).setVisibilityLevel(newVisibilityLevel);
            player.getData(ModData.VISIBILITY_LEVEL).syncData(player);
        }
    }

    public static boolean isPointingAtInteractable(Player player) {
        HitResult hit = player.pick(5, 0, false);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHitResult = (BlockHitResult) hit;
            BlockPos blockPos = blockHitResult.getBlockPos();
            Level world = player.level();
            BlockState blockState = world.getBlockState(blockPos);
            BlockEntity blockEntity = world.getBlockEntity(blockPos);
            return blockEntity != null || blockState.getBlock() instanceof DoorBlock || blockState.getBlock() instanceof TrapDoorBlock;
        }
        return false;
    }

    // Setters

    public static void alignPlayerAxis(Player player) {
        player.setYBodyRot(player.getYHeadRot());
    }

    // Modifiers

    public static void addSpeedModifier(Player player, ItemStack item) {
        if (!player.level().isClientSide) {
            double attackSpeed = ItemHelper.getAttackSpeed(item, player);
            if (attackSpeed <= HEAVY_ATTACK_SPEED) {
                applyModifier(player, PARRY_MODIFIERS.get("heavy"));
            } else if (attackSpeed >= LIGHT_ATTACK_SPEED) {
                applyModifier(player, PARRY_MODIFIERS.get("light"));
            } else {
                applyModifier(player, PARRY_MODIFIERS.get("generic"));
            }
        }
    }

    public static void removeSpeedModifier(Player player) {
        if (!player.level().isClientSide) {
            PARRY_MODIFIERS.values().forEach(modifier -> removeModifier(player, modifier.id()));
        }
    }

    private static void applyModifier(Player player, AttributeModifier modifier) {
        var attribute = Objects.requireNonNull(player.getAttribute(Attributes.MOVEMENT_SPEED));
        if (!attribute.hasModifier(modifier.id())) {
            attribute.addTransientModifier(modifier);
        }
    }

    private static void removeModifier(Player player, ResourceLocation location) {
        var attribute = Objects.requireNonNull(player.getAttribute(Attributes.MOVEMENT_SPEED));
        if (attribute.hasModifier(location)) {
            attribute.removeModifier(location);
        }
    }

    private static double getAttributeValue(Player player, DeferredHolder<Attribute, Attribute> attribute) {
        return Objects.requireNonNull(player.getAttribute(attribute)).getValue();
    }

}
