package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.data.MobNeuralController;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSpawnDetectionIndicatorParticle;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncMobSightLevel;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseStimuli;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.SuspicionEntry;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Tuple;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class EntityHelper {

    private static final String LOST_HEALTH_PERCENT = "lost_health_percent";

    // Attribute

    public static void addStunModifiers(LivingEntity entity) {
        applyModifier(entity, new AttributeModifier(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "stun_movement_modifier"),
                -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));    }

    public static void removeStunModifiers(LivingEntity entity) {
        removeModifier(entity, ResourceLocation.fromNamespaceAndPath("hackersandslashers", "stun_movement_modifier"));
    }

    private static void applyModifier(LivingEntity entity, AttributeModifier modifier) {
        // Get the attribute instance from the player
        var attributeInstance = Objects.requireNonNull(entity.getAttribute(Attributes.MOVEMENT_SPEED));

        // Ensure the modifier isn't already applied before adding it
        if (!attributeInstance.hasModifier(modifier.id())) {
            attributeInstance.addTransientModifier(modifier);
        }
    }

    private static void removeModifier(LivingEntity entity, ResourceLocation location) {
        var attributeInstance = Objects.requireNonNull(entity.getAttribute(Attributes.MOVEMENT_SPEED));
        if (attributeInstance.hasModifier(location)) {

            Player player = entity.level().getNearestPlayer(entity, 23);

            attributeInstance.removeModifier(location);
        }
    }

    // DynamicTargeting

    public static boolean isBeingTargeted(Player target, LivingEntity source) {
        return source instanceof Mob mob && mob.getTarget() != null && mob.getTarget().is(target);
    }

    // Memory Management

    public static Map<UUID, SuspicionEntry> getSuspicionEntries(Mob mob) {
        return getDetectabilityData(mob).getSuspicionEntries();
    }

    public static Tuple<UUID, SuspicionEntry> getPrioritizedSuspicionEntry(Mob mob) {
        Map<UUID, SuspicionEntry> entries = getSuspicionEntries(mob);

        if (entries.isEmpty()) return null;

        return entries.entrySet().stream()
                .sorted(
                        Comparator.comparingInt(
                                        (Map.Entry<UUID, SuspicionEntry> entry) ->
                                                entry.getValue().causeType().getPriority()
                                ).reversed()
                                // Secondary factor to avoid concurrency (closer > priority)
                                .thenComparingDouble(entry ->
                                        mob.distanceToSqr(entry.getValue().suspiciousPosition().getCenter())
                                )
                )
                .map(entry -> new Tuple<>(entry.getKey(), entry.getValue()))
                .findFirst()
                .orElse(null);
    }


    public static void clearSuspicionEntries(Mob mob) {
        getDetectabilityData(mob).clearSuspicionEntries();
    }

    public static boolean hasSuspicionEntries(Mob mob) {
        return getDetectabilityData(mob).hasSuspicionEntries();
    }

    public static void addSuspicionEntry(Mob mob, Entity target, CauseStimuli stimuli) {
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        if (!(mob instanceof Enemy)) return;

        if (!getSuspicionEntries(mob).containsKey(target.getUUID()) && !DatapackHelper.hasMobTrueVision(mob)) {
            PacketDistributor.sendToPlayersTrackingEntity(mob, new S2C_PacketSpawnDetectionIndicatorParticle(mob.getId()));
        }

        if (DatapackHelper.canMobSearchTarget(mob) || DatapackHelper.canMobLookAround(mob)) {
            getDetectabilityData(mob).addSuspicionEntry(target, stimuli);
        }

        decreasePatience(mob, 10);
    }

    public static void removeSuspicionEntry(Mob mob, UUID target) {
        getDetectabilityData(mob).forgetSuspicionEntry(target);
    }

    // Health Tracking

    public static int getLostHealth(Mob target) {
        return target.getPersistentData().getInt(LOST_HEALTH_PERCENT);
    }

    public static void updateLostHealth(Mob target) {
        CompoundTag nbt = target.getPersistentData();
        float maxHealth = target.getMaxHealth();
        float currentHealth = target.getHealth();
        int lostHealthPercent = (int) ((1 - (currentHealth / maxHealth)) * 100);
        nbt.putInt(LOST_HEALTH_PERCENT, lostHealthPercent);
    }

    // Patience Management

    public static void decreasePatience(Mob mob, double amountToDecrease) {
        getDetectabilityData(mob).setPatience(getPatience(mob) - amountToDecrease);
    }

    public static void increasePatience(Mob mob, double amountToIncrease) {
        getDetectabilityData(mob).setPatience(getPatience(mob) + amountToIncrease);
    }

    public static double getPatience(Mob mob) {
        return getDetectabilityData(mob).getPatience();
    }

    // Target Management

    public static void setInvestigating(Mob mob) {
        getDetectabilityData(mob).setInvestigating();
    }

    public static void setAlertState(Mob mob, AlertState state) {
        getDetectabilityData(mob).setAlertState(state);
    }

    public static boolean getIsInvestigating(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.INVESTIGATING);
    }

    public static boolean getIsSearching(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.SEARCHING);
    }

    public static boolean getIsPanicking(Mob mob) {
        return mob instanceof AgeableMob ageableMob && ageableMob.isPanicking();
    }

    public static boolean getIsIdling(Mob mob) {
        return getDetectabilityData(mob).getAlertState().equals(AlertState.IDLING);
    }

    // Alert Management

    public static Set<UUID> getTrackedPlayers(Mob mob) {
        return getDetectabilityData(mob).getSightedPlayers().keySet();
    }

    public static void setSightLevel(Player player, Mob mob, double alertLevel) {
        var data = getDetectabilityData(mob);
        data.setAlertForPlayer(player, alertLevel);
        
        if (!mob.level().isClientSide) {
            byte currentLevelByte = (byte) data.getAlertForPlayer(player);
            if (data.shouldSyncSightLevel(player, currentLevelByte)) {
                PacketDistributor.sendToPlayersTrackingEntity(mob, 
                    new S2C_PacketSyncMobSightLevel(mob.getId(), player.getUUID(), currentLevelByte));
            }
        }
    }

    public static double getSightLevel(Player player, Mob mob) {
        return getDetectabilityData(mob).getAlertForPlayer(player);
    }

    // Distance Calculation

    public static int getDistanceBetweenEntities(Entity entity1, Entity entity2) {
        if (entity1 == null || entity2 == null) return 0;

        double dx = entity2.getX() - entity1.getX();
        double dy = entity2.getY() - entity1.getY();
        double dz = entity2.getZ() - entity1.getZ();

        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    // Line of Sight

    public static boolean hasLoS(LivingEntity observed, LivingEntity observer) {
        return observer.hasLineOfSight(observed);
    }

    public static boolean hasLoS(BlockPos position, LivingEntity observer) {
        Vec3 vec3 = new Vec3(observer.getX(), observer.getEyeY(), observer.getZ());
        Vec3 vec31 = new Vec3(position.getX(), position.getY(), position.getZ());
        return !(vec31.distanceTo(vec3) > 128.0) && observer.level().clip(new ClipContext(vec3, vec31, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, observer)).getType() == HitResult.Type.MISS;
    }

    // Combat Status

    public static boolean isInCombatWithPlayer(Player player, Mob mob) {
        return mob.getTarget() == player;
    }

    // Modifiers

    public static void staggerTarget(Player source, LivingEntity entity, int duration) {
        if (entity == null) {
            throw new IllegalArgumentException("Entity cannot be null.");
        }
        entity.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, duration, 0, false, false), source);
    }

    // General

    public static boolean isNocturnalMob(Mob mob) {
        return (mob.getType().is(EntityTypeTags.UNDEAD) && !(mob instanceof Husk));
    }

    public static boolean isUndead(Mob mob) {
        return (mob.getType().is(EntityTypeTags.UNDEAD));
    }

    public static boolean isMonster(Mob mob) {
        return (!isHumanoid(mob) && mob instanceof Monster);
    }

    public static boolean isHumanoid(Mob mob) {
        if (mob instanceof Animal) return false;
        return mob instanceof AbstractIllager || mob instanceof AbstractVillager;
    }

    // Helper for ModDataAttachments Access

    private static MobNeuralController getDetectabilityData(Mob mob) {
        return mob.getData(ModDataAttachments.MOB_DATA);
    }

    public static boolean isStunned(LivingEntity livingEntity) {
        return livingEntity.hasEffect(ModMobEffects.STAGGER);
    }

    /**
     * Checks if an entity is a decorative, utility, or non-combat entity (such as armor stands,
     * paintings, item frames, vehicles, or crystals) that should be interacted with or broken via vanilla mechanics.
     */
    public static boolean isDecorativeOrNonCombatEntity(Entity entity) {
        if (entity == null) return false;
        return entity instanceof ArmorStand
                || entity instanceof HangingEntity
                || entity instanceof EndCrystal
                || entity instanceof Boat
                || entity instanceof AbstractMinecart;
    }

    /**
     * Checks whether {@code actor} is positioned behind {@code target} within a horizontal XZ cone
     * centered opposite {@code target}'s facing yaw.
     *
     * @param target      Reference entity whose facing orientation defines front/back.
     * @param actor       Entity whose relative position is tested.
     * @param coneDegrees Full rear cone angle in degrees (clamped to {@code [0, 360]}).
     * @return {@code true} if {@code actor} lies within the rear cone behind {@code target}.
     */
    public static boolean isBehind(@Nullable Entity target, @Nullable Entity actor, double coneDegrees) {
        return HnsEntityHelper.isBehind(target, actor, coneDegrees);
    }

    /**
     * Pure horizontal XZ rear-cone check given target position, target yaw in degrees, and actor position.
     *
     * @param targetPos        World position of the reference entity.
     * @param targetYawDegrees Facing yaw of the reference entity in Minecraft degrees.
     * @param actorPos         World position of the tested actor.
     * @param coneDegrees      Full rear cone angle in degrees (clamped to {@code [0, 360]}).
     * @return {@code true} if {@code actorPos} lies behind {@code targetPos} within {@code coneDegrees}.
     */
    public static boolean isBehind(
            @Nullable Vec3 targetPos,
            float targetYawDegrees,
            @Nullable Vec3 actorPos,
            double coneDegrees
    ) {
        return HnsEntityHelper.isBehind(targetPos, targetYawDegrees, actorPos, coneDegrees);
    }

    /**
     * Checks whether {@code actor} is positioned in front of {@code target} within a horizontal XZ cone
     * centered along {@code target}'s facing yaw.
     *
     * @param target      Reference entity whose facing orientation defines front/back.
     * @param actor       Entity whose relative position is tested.
     * @param coneDegrees Full frontal cone angle in degrees (clamped to {@code [0, 360]}).
     * @return {@code true} if {@code actor} lies within the frontal cone in front of {@code target}.
     */
    public static boolean isInFront(@Nullable Entity target, @Nullable Entity actor, double coneDegrees) {
        return HnsEntityHelper.isInFront(target, actor, coneDegrees);
    }

    /**
     * Pure horizontal XZ frontal-cone check given target position, target yaw in degrees, and actor position.
     *
     * @param targetPos        World position of the reference entity.
     * @param targetYawDegrees Facing yaw of the reference entity in Minecraft degrees.
     * @param actorPos         World position of the tested actor.
     * @param coneDegrees      Full frontal cone angle in degrees (clamped to {@code [0, 360]}).
     * @return {@code true} if {@code actorPos} lies in front of {@code targetPos} within {@code coneDegrees}.
     */
    public static boolean isInFront(
            @Nullable Vec3 targetPos,
            float targetYawDegrees,
            @Nullable Vec3 actorPos,
            double coneDegrees
    ) {
        return HnsEntityHelper.isInFront(targetPos, targetYawDegrees, actorPos, coneDegrees);
    }

    /**
     * Computes Euclidean 3D distance in blocks between two entities in the same level.
     *
     * @param first  First entity.
     * @param second Second entity.
     * @return Distance in blocks, or {@code 0.0} if either entity is null or in different levels.
     */
    public static double distanceBetween(@Nullable Entity first, @Nullable Entity second) {
        return HnsEntityHelper.distanceBetween(first, second);
    }

    /**
     * Returns the active amplifier of a {@link MobEffect} on {@code entity}, or {@code -1} if absent.
     *
     * @param entity   Target entity.
     * @param effectId Effect registry identifier.
     * @return Effect amplifier ({@code 0} for level I), or {@code -1} if not active.
     */
    public static int getEffectAmplifier(@Nullable Entity entity, @Nullable ResourceLocation effectId) {
        return HnsEntityHelper.getEffectAmplifier(entity, effectId);
    }

    /**
     * Checks whether {@code entity} currently has the specified {@link MobEffect}.
     *
     * @param entity   Target entity.
     * @param effectId Effect registry identifier.
     * @return {@code true} if the effect is active on {@code entity}.
     */
    public static boolean hasEffect(@Nullable Entity entity, @Nullable ResourceLocation effectId) {
        return HnsEntityHelper.hasEffect(entity, effectId);
    }

    /**
     * Checks whether {@code entity} is actively blocking with a shield (vanilla/modded) or
     * defending/parrying with a weapon via the HnS defense system.
     *
     * @param entity Entity to inspect.
     * @return {@code true} if currently guarding or blocking.
     */
    public static boolean isBlocking(@Nullable Entity entity) {
        if (entity instanceof LivingEntity living
                && ((living instanceof Player player && PlayerHelper.isGuarding(player))
                || (living.isUsingItem() && ItemHelper.isShield(living.getUseItem())))) {
            return true;
        }
        return HnsEntityHelper.isBlocking(entity);
    }

    /**
     * Queries the level of an enchantment on an entity's equipped item without throwing when unregistered.
     *
     * @param entity        Entity holding or wearing the item.
     * @param enchantmentId Enchantment registry identifier.
     * @param slotName      Optional slot selector ({@code "MAIN"}, {@code "OFF"}, {@code "ANY"}, {@code "HEAD"}, {@code "CHEST"}, {@code "LEGS"}, {@code "FEET"}).
     * @return Enchantment level, or {@code 0} if absent or unknown.
     */
    public static int getEnchantmentLevel(
            @Nullable Entity entity,
            @Nullable ResourceLocation enchantmentId,
            @Nullable String slotName
    ) {
        return HnsEntityHelper.getEnchantmentLevel(entity, enchantmentId, slotName);
    }

    /**
     * Checks whether {@code entity} is currently standing on solid ground.
     *
     * @param entity Entity to inspect.
     * @return {@code true} if non-null and {@link Entity#onGround()}.
     */
    public static boolean isOnGround(@Nullable Entity entity) {
        return HnsEntityHelper.isOnGround(entity);
    }
}
