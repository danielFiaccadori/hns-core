package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Predicate;


@HnsLibrary(value = "entity", core = true)
public final class HnsEntityHelper {

    // If you want to add new hns calls (per example, player.something), take this example

    public static final double DEFAULT_DIRECTIONAL_CONE_DEGREES = 130.0;
    private static final List<Predicate<LivingEntity>> CUSTOM_BLOCKING_CHECKS = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<LivingEntity, Entity>> CUSTOM_UNAWARE_CHECKS = new CopyOnWriteArrayList<>();

    private HnsEntityHelper() {
    }

    /**
     * Registers an additional host-mod blocking predicate (such as weapon guard/parry states)
     * evaluated by {@link #isBlocking(Entity)}.
     */
    public static void registerBlockingPredicate(Predicate<LivingEntity> predicate) {
        if (predicate != null) {
            CUSTOM_BLOCKING_CHECKS.add(predicate);
        }
    }

    /**
     * Registers a host-mod unawareness predicate (such as stealth sight-level or stealth-effect checks)
     * evaluated by {@link #isUnaware(Entity, Entity)}.
     */
    public static void registerUnawarePredicate(BiPredicate<LivingEntity, Entity> predicate) {
        if (predicate != null) {
            CUSTOM_UNAWARE_CHECKS.add(predicate);
        }
    }

    /**
     * Checks whether {@code actor} is positioned behind {@code target} within a horizontal XZ cone
     * centered opposite {@code target}'s facing yaw.
     */
    @HnsFunction("isBehind")
    public static boolean isBehind(
            @HnsParam(value = "target", contextFallback = "target") @Nullable Entity target,
            @HnsParam(value = "actor", contextFallback = "actor") @Nullable Entity actor,
            @HnsParam(value = "angle", defaultDouble = DEFAULT_DIRECTIONAL_CONE_DEGREES) double coneDegrees
    ) {
        if (target == null || actor == null || target == actor) {
            return false;
        }
        float yaw = target instanceof LivingEntity living ? living.getYHeadRot() : target.getYRot();
        return isBehind(target.position(), yaw, actor.position(), coneDegrees);
    }

    /**
     * Pure horizontal XZ rear-cone check given target position, target yaw in degrees, and actor position.
     */
    public static boolean isBehind(
            @Nullable Vec3 targetPos,
            float targetYawDegrees,
            @Nullable Vec3 actorPos,
            double coneDegrees
    ) {
        Double dot = computeHorizontalFacingDot(targetPos, targetYawDegrees, actorPos);
        if (dot == null) {
            return false;
        }
        double clampedHalfRad = Math.toRadians(Math.max(0.0, Math.min(360.0, coneDegrees)) * 0.5);
        return dot <= -Math.cos(clampedHalfRad);
    }

    /**
     * Checks whether {@code actor} is positioned in front of {@code target} within a horizontal XZ cone
     * centered along {@code target}'s facing yaw.
     */
    @HnsFunction("isInFront")
    public static boolean isInFront(
            @HnsParam(value = "target", contextFallback = "target") @Nullable Entity target,
            @HnsParam(value = "actor", contextFallback = "actor") @Nullable Entity actor,
            @HnsParam(value = "angle", defaultDouble = DEFAULT_DIRECTIONAL_CONE_DEGREES) double coneDegrees
    ) {
        if (target == null || actor == null || target == actor) {
            return false;
        }
        float yaw = target instanceof LivingEntity living ? living.getYHeadRot() : target.getYRot();
        return isInFront(target.position(), yaw, actor.position(), coneDegrees);
    }

    /**
     * Pure horizontal XZ frontal-cone check given target position, target yaw in degrees, and actor position.
     */
    public static boolean isInFront(
            @Nullable Vec3 targetPos,
            float targetYawDegrees,
            @Nullable Vec3 actorPos,
            double coneDegrees
    ) {
        Double dot = computeHorizontalFacingDot(targetPos, targetYawDegrees, actorPos);
        if (dot == null) {
            return false;
        }
        double clampedHalfRad = Math.toRadians(Math.max(0.0, Math.min(360.0, coneDegrees)) * 0.5);
        return dot >= Math.cos(clampedHalfRad);
    }

    @Nullable
    private static Double computeHorizontalFacingDot(
            @Nullable Vec3 targetPos,
            float targetYawDegrees,
            @Nullable Vec3 actorPos
    ) {
        if (targetPos == null || actorPos == null || !Double.isFinite(targetYawDegrees)) {
            return null;
        }
        double dx = actorPos.x - targetPos.x;
        double dz = actorPos.z - targetPos.z;
        double horizLenSq = dx * dx + dz * dz;
        if (horizLenSq < 1.0E-6) {
            return null;
        }
        double invLen = 1.0 / Math.sqrt(horizLenSq);
        double dirX = dx * invLen;
        double dirZ = dz * invLen;
        double yawRad = Math.toRadians(targetYawDegrees);
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        return forwardX * dirX + forwardZ * dirZ;
    }

    /**
     * Computes Euclidean 3D distance in blocks between two entities in the same level.
     */
    @HnsFunction("distanceTo")
    public static double distanceBetween(
            @HnsParam("first") @Nullable Entity first,
            @HnsParam("second") @Nullable Entity second
    ) {
        if (first == null || second == null) {
            return 0.0;
        }
        if (first.level() != null && second.level() != null && first.level() != second.level()) {
            return 0.0;
        }
        return first.distanceTo(second);
    }

    /**
     * Returns the active amplifier of a {@link MobEffect} on {@code entity}, or {@code -1} if absent.
     */
    @HnsFunction("getEffectAmplifier")
    public static int getEffectAmplifier(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity,
            @HnsParam("effect") @Nullable ResourceLocation effectId
    ) {
        if (!(entity instanceof LivingEntity living) || effectId == null) {
            return -1;
        }
        Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
        if (holder == null) {
            return -1;
        }
        MobEffectInstance instance = living.getEffect(holder);
        return instance != null ? instance.getAmplifier() : -1;
    }

    /**
     * Checks whether {@code entity} currently has the specified {@link MobEffect}.
     */
    @HnsFunction("hasEffect")
    public static boolean hasEffect(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity,
            @HnsParam("effect") @Nullable ResourceLocation effectId
    ) {
        return getEffectAmplifier(entity, effectId) >= 0;
    }

    /**
     * Checks whether {@code entity} is actively blocking with a vanilla shield or via any
     * host-registered blocking predicate.
     */
    @HnsFunction("isBlocking")
    public static boolean isBlocking(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity
    ) {
        if (!(entity instanceof LivingEntity living)) {
            return false;
        }
        if (living.isBlocking()) {
            return true;
        }
        for (Predicate<LivingEntity> customCheck : CUSTOM_BLOCKING_CHECKS) {
            if (customCheck.test(living)) {
                return true;
            }
        }
        return living.isUsingItem() && living.getUseItem().getItem() instanceof ShieldItem;
    }

    /**
     * Queries the level of an enchantment on an entity's equipped item without throwing when unregistered.
     */
    @HnsFunction("getEnchantmentLevel")
    public static int getEnchantmentLevel(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity,
            @HnsParam("enchantment") @Nullable ResourceLocation enchantmentId,
            @HnsParam(value = "hand", defaultString = "MAIN") @Nullable String slotName
    ) {
        if (!(entity instanceof LivingEntity living) || enchantmentId == null || living.level() == null) {
            return 0;
        }
        Registry<Enchantment> registry = living.level().registryAccess().registry(Registries.ENCHANTMENT).orElse(null);
        if (registry == null) {
            return 0;
        }
        Holder<Enchantment> holder = registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, enchantmentId)).orElse(null);
        if (holder == null) {
            return 0;
        }
        String normalizedSlot = slotName != null ? slotName.trim().toUpperCase(Locale.ROOT) : "MAIN";
        return switch (normalizedSlot) {
            case "OFF", "OFFHAND" -> living.getOffhandItem().getEnchantmentLevel(holder);
            case "ANY", "BOTH" -> Math.max(
                    living.getMainHandItem().getEnchantmentLevel(holder),
                    living.getOffhandItem().getEnchantmentLevel(holder)
            );
            case "HEAD", "HELMET" -> living.getItemBySlot(EquipmentSlot.HEAD).getEnchantmentLevel(holder);
            case "CHEST", "CHESTPLATE" -> living.getItemBySlot(EquipmentSlot.CHEST).getEnchantmentLevel(holder);
            case "LEGS", "LEGGINGS" -> living.getItemBySlot(EquipmentSlot.LEGS).getEnchantmentLevel(holder);
            case "FEET", "BOOTS" -> living.getItemBySlot(EquipmentSlot.FEET).getEnchantmentLevel(holder);
            default -> living.getMainHandItem().getEnchantmentLevel(holder);
        };
    }

    /**
     * Checks whether {@code entity} is currently standing on solid ground.
     */
    @HnsFunction("isOnGround")
    public static boolean isOnGround(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity
    ) {
        return entity != null && entity.onGround();
    }


    /**
     * Checks whether {@code entity} is currently on water.
     */
    @HnsFunction("isOnWater")
    public static boolean isOnWater(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity
    ) {
        return entity != null && entity.isInWater();
    }

    /**
     * Removes the specified {@link MobEffect} from {@code entity} when active.
     */
    @HnsFunction("removeEffect")
    public static boolean removeEffect(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity,
            @HnsParam("effect") @Nullable ResourceLocation effectId
    ) {
        if (!(entity instanceof LivingEntity living) || effectId == null) {
            return false;
        }
        Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.getHolder(effectId).orElse(null);
        if (holder == null || !living.hasEffect(holder)) {
            return false;
        }
        return living.removeEffect(holder);
    }

    /**
     * Reads the current numeric value of the specified {@link Attribute} on {@code entity}, or {@code 0.0} if missing.
     */
    @HnsFunction("getAttribute")
    public static double getAttribute(
            @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity,
            @HnsParam("attribute") @Nullable ResourceLocation attributeId
    ) {
        if (!(entity instanceof LivingEntity living) || attributeId == null) {
            return 0.0;
        }
        Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.getHolder(attributeId).orElse(null);
        if (holder == null) {
            return 0.0;
        }
        AttributeInstance instance = living.getAttribute(holder);
        return instance != null ? instance.getValue() : 0.0;
    }

    /**
     * Evaluates whether {@code target} is unaware of {@code actor} according to registered
     * host unawareness predicates.
     */
    @HnsFunction("isUnaware")
    public static boolean isUnaware(
            @HnsParam(value = "target", contextFallback = "target") @Nullable Entity target,
            @HnsParam(value = "actor", contextFallback = "actor") @Nullable Entity actor
    ) {
        if (!(target instanceof LivingEntity livingTarget) || actor == null) {
            return false;
        }
        for (BiPredicate<LivingEntity, Entity> customCheck : CUSTOM_UNAWARE_CHECKS) {
            if (customCheck.test(livingTarget, actor)) {
                return true;
            }
        }
        return false;
    }
}
