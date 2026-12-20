package net.dndats.hackersandslashers.impl.combat.mechanics.defense;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.assets.SoundEffects;
import net.dndats.hackersandslashers.common.data.IsParryingData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetPlayerParry;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketClientCancelAnimation;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Central manager responsible for core base defense mechanics: continuous directional blocking,
 * post-mitigation energy consumption, guard break handling, and {@code Defense} event dispatching.
 */
public class DefenseManager {

    private static final int DEFAULT_COOLDOWN_TICKS = 20;
    private static BooleanSupplier dedicatedDefenseKeyCheck = () -> false;

    public static void registerDedicatedDefenseKeyCheck(BooleanSupplier check) {
        dedicatedDefenseKeyCheck = check != null ? check : () -> false;
    }

    public static boolean hasDedicatedDefenseKeybind() {
        return dedicatedDefenseKeyCheck.getAsBoolean();
    }

    public static int getCooldown(Player player, ItemStack item) {
        return DEFAULT_COOLDOWN_TICKS;
    }

    /**
     * Evaluates incoming damage for a defending player on the server.
     * Any directional attack within the 180-degree frontal arc (regardless of damage source type)
     * is negated 100% by spending energy equal to the post-mitigation damage.
     * If available energy is lower than the cost, guard breaks, draining remaining energy,
     * applying Stagger, firing {@code onDefenseBreak}, and letting the full blow land.
     *
     * @param event The incoming damage event.
     */
    public static void handleIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().isClientSide()) {
            return;
        }
        if (!PlayerHelper.isParrying(player)) {
            return;
        }

        DamageSource source = event.getSource();
        if (!isFrontalAttack(player.position(), player.getLookAngle(), source.getSourcePosition(), source.is(DamageTypeTags.IS_FALL))) {
            return;
        }

        float rawDamage = event.getAmount();
        float mitigatedDamage = calculatePostMitigationDamage(player, source, rawDamage);

        IsParryingData data = player.getData(ModDataAttachments.IS_PARRYING);
        long startTick = data.getDefenseStartTick();
        int elapsedTicks = startTick >= 0L
                ? Math.max(0, (int) (player.level().getGameTime() - startTick))
                : 0;

        Entity attacker = resolveAttacker(source);
        boolean isProjectile = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile;
        boolean isMelee = isMeleeAttack(source);

        DefenseModificationHelper.DefenseModifierState modifierState = new DefenseModificationHelper.DefenseModifierState();
        DefenseModificationHelper.DefenseModifierState previousScope =
                DefenseModificationHelper.pushDefenseModifierScope(modifierState);
        try {
            Map<String, Object> hitParams = buildDefenseHitParams(
                    player, attacker, rawDamage, mitigatedDamage, elapsedTicks, isProjectile, isMelee
            );
            CombatEventDispatcher.dispatch(
                    player, attacker, player.getMainHandItem(), null,
                    CombatEventRegistry.DEFENSE, EventPhase.HIT, hitParams
            );
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(previousScope);
        }

        float effectiveEnergyCost = modifierState.resolveEnergyCost(mitigatedDamage);
        int effectiveDurabilityCost = modifierState.resolveDurabilityCost(mitigatedDamage);
        String defenseResource = modifierState.getResourceTarget();

        if (player.isCreative()
                || effectiveEnergyCost <= 0.0f
                || CombatResourceHelper.tryConsume(player, defenseResource, effectiveEnergyCost, false)) {
            event.setCanceled(true);
            if (!modifierState.shouldSuppressBlockSound()) {
                SoundEffects.playBlockSound(player);
            }
            if (effectiveDurabilityCost > 0) {
                ItemHelper.damageBlockWeapon(player, effectiveDurabilityCost);
            }
            if (modifierState.shouldCancelDefense()) {
                clearDefenseState(player, true);
            }
            return;
        }

        double remainingEnergy = CombatResourceHelper.getCurrent(player, defenseResource);
        if (remainingEnergy > 0.0) {
            CombatResourceHelper.tryConsume(player, defenseResource, remainingEnergy, false);
        }

        int staggerTicks = calculateGuardBreakStaggerDuration(player, mitigatedDamage);
        EntityHelper.staggerTarget(player, player, staggerTicks);
        SoundEffects.playParryFailSound(player);
        ItemHelper.damageBlockWeapon(player, Math.max(1, Math.round(rawDamage)));

        clearDefenseState(player, false);

        Map<String, Object> breakParams = new HashMap<>();
        breakParams.put("player", player);
        if (attacker != null) {
            breakParams.put("breaker", attacker);
        }
        CombatEventDispatcher.dispatch(
                player, attacker, player.getMainHandItem(), null,
                CombatEventRegistry.DEFENSE, EventPhase.BREAK, breakParams
        );
    }

    /**
     * Checks whether a damage origin lies within the defender's 180-degree frontal arc
     * and did not originate from fall damage, non-directional effects, or directly beneath the player.
     *
     * @param playerPos    Defender world position.
     * @param lookAngle    Defender look vector.
     * @param sourcePos    Damage origin position from {@link DamageSource#getSourcePosition()}.
     * @param isFallDamage True when the damage carries {@link DamageTypeTags#IS_FALL}.
     * @return {@code true} if the hit can be blocked from the front.
     */
    public static boolean isFrontalAttack(Vec3 playerPos, Vec3 lookAngle, @Nullable Vec3 sourcePos, boolean isFallDamage) {
        if (isFallDamage || playerPos == null || lookAngle == null || sourcePos == null) {
            return false;
        }

        double dx = sourcePos.x - playerPos.x;
        double dy = sourcePos.y - playerPos.y;
        double dz = sourcePos.z - playerPos.z;
        double horizDistSq = dx * dx + dz * dz;

        if (dy < -0.35 && horizDistSq < 0.35) {
            return false;
        }
        if (dy < -0.5 && (dy * dy) > horizDistSq * 2.0) {
            return false;
        }

        if (horizDistSq < 1.0E-6) {
            return lookAngle.x * dx + lookAngle.y * dy + lookAngle.z * dz >= 0.0;
        }

        double horizDot = lookAngle.x * dx + lookAngle.z * dz;
        return horizDot >= 0.0;
    }

    /**
     * Estimates the damage remaining after the defender's armor, protection enchantments,
     * and Resistance status effect so blocking energy costs scale with defensive stats.
     *
     * @param defender  The defending entity.
     * @param source    Incoming damage source.
     * @param rawDamage Damage amount prior to reductions.
     * @return Post-mitigation damage cost in energy units.
     */
    public static float calculatePostMitigationDamage(LivingEntity defender, DamageSource source, float rawDamage) {
        if (defender == null || rawDamage <= 0.0f) {
            return 0.0f;
        }

        float damage = rawDamage;
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            damage = CombatRules.getDamageAfterAbsorb(
                    defender,
                    damage,
                    source,
                    (float) defender.getArmorValue(),
                    (float) defender.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
            );
        }

        float protectionFactor = 0.0f;
        boolean bypassEnchantments = source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS) || source.is(DamageTypeTags.BYPASSES_EFFECTS);
        if (!bypassEnchantments && defender.level() instanceof ServerLevel serverLevel) {
            protectionFactor = EnchantmentHelper.getDamageProtection(serverLevel, defender, source);
        }

        boolean bypassResistance = source.is(DamageTypeTags.BYPASSES_RESISTANCE) || source.is(DamageTypeTags.BYPASSES_EFFECTS);
        MobEffectInstance resistance = defender.getEffect(MobEffects.DAMAGE_RESISTANCE);
        int resistanceAmplifier = resistance != null ? resistance.getAmplifier() : -1;

        return applyPostArmorMitigation(damage, protectionFactor, resistanceAmplifier, bypassEnchantments, bypassResistance);
    }

    /**
     * Pure calculation helper applying Protection enchantment reduction and Resistance effect reduction
     * after armor absorption.
     *
     * @param postArmorDamage     Damage remaining after armor absorption.
     * @param protectionFactor    Total enchantment damage protection factor.
     * @param resistanceAmplifier Amplifier of {@link MobEffects#DAMAGE_RESISTANCE}, or {@code -1} if absent.
     * @param bypassEnchantments  Whether the source bypasses enchantments.
     * @param bypassResistance    Whether the source bypasses resistance.
     * @return Final post-mitigation damage (>= 0).
     */
    public static float applyPostArmorMitigation(
            float postArmorDamage,
            float protectionFactor,
            int resistanceAmplifier,
            boolean bypassEnchantments,
            boolean bypassResistance
    ) {
        float damage = Math.max(0.0f, postArmorDamage);
        if (!bypassResistance && resistanceAmplifier >= 0) {
            int remainingShare = Math.max(0, 25 - (resistanceAmplifier + 1) * 5);
            damage = (damage * remainingShare) / 25.0f;
        }
        if (!bypassEnchantments && protectionFactor > 0.0f) {
            damage = CombatRules.getDamageAfterMagicAbsorb(damage, protectionFactor);
        }
        return Math.max(0.0f, damage);
    }

    /**
     * Updates the server-side defensive stance, firing {@code onDefenseStart} on entry
     * and {@code onDefenseEnd} on normal exit. Transitions are idempotent.
     *
     * @param player    The server player entering or exiting defense.
     * @param defending {@code true} to begin defending, {@code false} to stop defending.
     */
    public static void setDefendingServer(ServerPlayer player, boolean defending) {
        if (player == null) {
            return;
        }
        IsParryingData data = player.getData(ModDataAttachments.IS_PARRYING);
        boolean wasDefending = data.getIsParrying();

        if (defending) {
            if (wasDefending || !player.isAlive() || player.hasEffect(ModMobEffects.STAGGER)) {
                return;
            }
            data.setIsParrying(true);
            data.setDefenseStartTick(player.level().getGameTime());
            data.syncData(player);

            SoundEffects.playParrySwingSound(player);
            PlayerHelper.addSpeedModifier(player, player.getMainHandItem());

            CombatEventDispatcher.dispatch(
                    player, null, player.getMainHandItem(), null,
                    CombatEventRegistry.DEFENSE, EventPhase.PRE,
                    Map.of("player", player)
            );
        } else if (wasDefending) {
            clearDefenseState(player, true);
        }
    }

    /**
     * Initiates or releases defense from the client side and synchronizes state to the server.
     *
     * @param ignoredWindow    Legacy duration parameter retained for caller compatibility.
     * @param player           The client player.
     * @param isDefensiveState {@code true} to enter defense, {@code false} to release.
     */
    public static void triggerDefensive(int ignoredWindow, Player player, boolean isDefensiveState) {
        triggerDefensive(player, isDefensiveState);
    }

    /**
     * Initiates or releases defense from the client side and synchronizes state to the server.
     *
     * @param player           The client player.
     * @param isDefensiveState {@code true} to enter defense, {@code false} to release.
     */
    public static void triggerDefensive(Player player, boolean isDefensiveState) {
        if (player == null) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            setDefendingServer(serverPlayer, isDefensiveState);
            return;
        }

        IsParryingData playerData = player.getData(ModDataAttachments.IS_PARRYING);
        if (isDefensiveState) {
            if (!canDefend(player)) {
                return;
            }
            playerData.setIsParrying(true);
            playerData.setDefenseStartTick(player.level().getGameTime());
            PacketDistributor.sendToServer(new C2S_PacketSetPlayerParry(playerData));
        } else if (playerData.getIsParrying()) {
            playerData.setIsParrying(false);
            playerData.setDefenseStartTick(-1L);
            PacketDistributor.sendToServer(new C2S_PacketSetPlayerParry(playerData));
        }
    }

    /**
     * Determines whether the player can initiate defense.
     * Prevents defending while staggered, crouching, dodging, mounted, or inside an active attack hitbox.
     *
     * @param player The target player.
     * @return {@code true} if eligible to defend.
     */
    public static boolean canDefend(Player player) {
        if (player == null) {
            return false;
        }
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);
        if (stances == null || stances.getOnDefense(player) == null) {
            return false;
        }

        if (PlayerHelper.isGrappling(player)) {
            return false;
        }
        if (player.level().isClientSide() && CombatHelper.isInActiveHitbox(player)) {
            return false;
        }

        return !player.isCrouching()
                && !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !PlayerHelper.isParrying(player)
                && !PlayerHelper.isPointingAtInteractable(player)
                && ItemHelper.isHoldingDefenseItem(player)
                && !player.hasEffect(ModMobEffects.STAGGER)
                && canDefendWithOffhandItem(player);
    }

    /**
     * Cancels active defense state and synchronizes client/server appropriately.
     *
     * @param player The defending player.
     */
    public static void cancel(Player player) {
        if (player == null) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            setDefendingServer(serverPlayer, false);
            return;
        }

        IsParryingData playerData = player.getData(ModDataAttachments.IS_PARRYING);
        if (!playerData.getIsParrying()) {
            return;
        }
        playerData.setIsParrying(false);
        playerData.setDefenseStartTick(-1L);
        PacketDistributor.sendToServer(new C2S_PacketSetPlayerParry(playerData));
    }

    /**
     * Breaks an active shield block or HnS weapon guard on {@code target}, puts the shield on cooldown,
     * applies {@link ModMobEffects#STAGGER}, and fires {@code onDefenseBreak} when applicable.
     *
     * @param target              Guarding entity whose defense is being broken.
     * @param breaker             Optional attacking player credited with the guard break.
     * @param staggerTicks        Duration in ticks of {@link ModMobEffects#STAGGER} to apply (0 to skip).
     * @param shieldCooldownTicks Cooldown in ticks applied to the target's active shield item (0 to skip).
     * @return {@code true} if {@code target} was actively blocking/guarding and was broken.
     */
    public static boolean breakGuard(
            @Nullable LivingEntity target,
            @Nullable Player breaker,
            int staggerTicks,
            int shieldCooldownTicks
    ) {
        if (target == null || target.level() == null || target.level().isClientSide()) {
            return false;
        }
        if (!EntityHelper.isBlocking(target)) {
            return false;
        }

        boolean wasParrying = target instanceof ServerPlayer sp && PlayerHelper.isParrying(sp);
        if (wasParrying) {
            ServerPlayer sp = (ServerPlayer) target;
            clearDefenseState(sp, false);
            Map<String, Object> breakParams = new HashMap<>();
            breakParams.put("player", sp);
            if (breaker != null) {
                breakParams.put("breaker", breaker);
            }
            CombatEventDispatcher.dispatch(
                    sp, breaker, sp.getMainHandItem(), null,
                    CombatEventRegistry.DEFENSE, EventPhase.BREAK, breakParams
            );
        }

        if (target.isUsingItem()) {
            ItemStack usedItem = target.getUseItem();
            target.stopUsingItem();
            if (target instanceof Player targetPlayer && shieldCooldownTicks > 0 && !usedItem.isEmpty()) {
                targetPlayer.getCooldowns().addCooldown(usedItem.getItem(), shieldCooldownTicks);
                targetPlayer.level().broadcastEntityEvent(targetPlayer, (byte) 30);
            }
        }

        if (staggerTicks > 0) {
            EntityHelper.staggerTarget(breaker, target, staggerTicks);
        }
        SoundEffects.playParryFailSound(target);
        return true;
    }

    private static void clearDefenseState(ServerPlayer player, boolean fireEndEvent) {
        IsParryingData data = player.getData(ModDataAttachments.IS_PARRYING);
        data.setIsParrying(false);
        data.setDefenseStartTick(-1L);
        data.syncData(player);

        PlayerHelper.removeSpeedModifier(player);
        PacketDistributor.sendToPlayer(player, new S2C_PacketClientCancelAnimation(player.getId(), PlayerAnimator.DEFENSE_LAYER));

        if (fireEndEvent) {
            CombatEventDispatcher.dispatch(
                    player, null, player.getMainHandItem(), null,
                    CombatEventRegistry.DEFENSE, EventPhase.POST,
                    Map.of("player", player)
            );
        }
    }

    private static Map<String, Object> buildDefenseHitParams(
            ServerPlayer defender,
            @Nullable Entity attacker,
            float rawDamage,
            float mitigatedDamage,
            int elapsedTicks,
            boolean isProjectile,
            boolean isMelee
    ) {
        Map<String, Object> params = new HashMap<>();
        params.put("defender", defender);
        if (attacker != null) {
            params.put("attacker", attacker);
        }
        params.put("damage", (double) rawDamage);
        params.put("mitigatedDamage", (double) mitigatedDamage);
        params.put("defenseElapsedTicks", elapsedTicks);
        params.put("isProjectile", isProjectile);
        params.put("isMelee", isMelee);
        return params;
    }

    /**
     * Checks whether a damage source represents a direct melee strike from a living attacker
     * rather than a projectile, explosion, sonic boom, fire, or indirect hazard.
     */
    public static boolean isMeleeAttack(@Nullable DamageSource source) {
        if (source == null || !source.isDirect()) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypes.SONIC_BOOM)) {
            return false;
        }
        Entity direct = source.getDirectEntity();
        return direct instanceof LivingEntity && !(direct instanceof Projectile);
    }

    @Nullable
    private static Entity resolveAttacker(DamageSource source) {
        Entity causing = source.getEntity();
        return causing != null ? causing : source.getDirectEntity();
    }

    private static int calculateGuardBreakStaggerDuration(Player player, float mitigatedDamage) {
        return (int) Math.max(20.0f, (20.0f + mitigatedDamage) - PlayerHelper.getAttributeValue(player, ModAttributes.POSTURE));
    }

    public static boolean canDefendWithOffhandItem(Player player) {
        ItemStack offhand = player.getOffhandItem();

        if (offhand.isEmpty()) {
            return true;
        }
        if (offhand.getItem() instanceof ShieldItem || ItemHelper.isShield(offhand)) {
            return false;
        }
        if (hasDedicatedDefenseKeybind()) {
            return true;
        }
        if (offhand.getItem() instanceof BlockItem) {
            HitResult hit = player.pick(5.0d, 0.0f, false);
            return hit == null || hit.getType() != HitResult.Type.BLOCK;
        }

        return overrideUsable(player);
    }

    private static boolean overrideUsable(Player player) {
        if (ServerConfig.SHOULD_PARRY_OVERRIDE_USABLE_ITEMS.get()) {
            return true;
        }
        return !(player.getOffhandItem().getUseDuration(player) > 0);
    }
}
