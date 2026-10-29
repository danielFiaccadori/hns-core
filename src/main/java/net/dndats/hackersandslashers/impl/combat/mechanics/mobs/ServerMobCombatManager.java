package net.dndats.hackersandslashers.impl.combat.mechanics.mobs;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketCancelMobAnimation;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.models.SoundLayer;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;

@EventBusSubscriber
public class ServerMobCombatManager {

    private static final List<DelayedAttack> DELAYED_ATTACKS = new ArrayList<>();
    private static final ThreadLocal<Boolean> IS_EXECUTING_DELAYED = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Boolean> SUPPRESS_VANILLA_SOUNDS = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Boolean> ALLOW_VANILLA_ATTACK_SOUND = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Float> CURRENT_MOB_KNOCKBACK_MULTIPLIER = ThreadLocal.withInitial(() -> null);
    
    /**
     * Suppresses vanilla mob attack and hurt sounds when custom combat audio is active.
     */
    @SubscribeEvent
    public static void onPlaySoundAtPosition(PlayLevelSoundEvent.AtPosition event) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }
        if (SUPPRESS_VANILLA_SOUNDS.get() && (event.getSource() == SoundSource.HOSTILE || event.getSource() == SoundSource.NEUTRAL || event.getSource() == SoundSource.PLAYERS)) {
            if (event.getSound() != null && event.getSound().value() != null) {
                ResourceLocation loc = event.getSound().value().getLocation();
                if (loc.getNamespace().equals("minecraft")) {
                    boolean isHurt = loc.getPath().contains("hurt");
                    boolean isAttack = loc.getPath().contains("attack");
                    if (isHurt) {
                        event.setCanceled(true);
                    } else if (isAttack && !ALLOW_VANILLA_ATTACK_SOUND.get()) {
                        event.setCanceled(true);
                    }
                }
            }
        }
    }

    /**
     * Suppresses vanilla entity attack and hurt sounds when custom combat audio is active.
     */
    @SubscribeEvent
    public static void onPlaySoundAtEntity(PlayLevelSoundEvent.AtEntity event) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }
        if (SUPPRESS_VANILLA_SOUNDS.get() && (event.getSource() == SoundSource.HOSTILE || event.getSource() == SoundSource.NEUTRAL || event.getSource() == SoundSource.PLAYERS)) {
            if (event.getSound() != null && event.getSound().value() != null) {
                ResourceLocation loc = event.getSound().value().getLocation();
                if (loc.getNamespace().equals("minecraft")) {
                    boolean isHurt = loc.getPath().contains("hurt");
                    boolean isAttack = loc.getPath().contains("attack");
                    if (isHurt) {
                        event.setCanceled(true);
                    } else if (isAttack && !ALLOW_VANILLA_ATTACK_SOUND.get()) {
                        event.setCanceled(true);
                    }
                }
            }
        }
    }
    
    private static final Map<Mob, Integer> MOB_COMBO_STEPS = new WeakHashMap<>();
    private static final Map<Mob, Long> MOB_LAST_ATTACK_TIME = new WeakHashMap<>();
    private static final Map<Mob, Long> MOB_COOLDOWN_EXPIRY = new WeakHashMap<>();

    /**
     * Evaluates if a mob is actively performing an attack sequence or locked in recovery cooldown.
     * Returns false if experimental mob combat is disabled in server config.
     */
    public static boolean isBusy(Mob attacker) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return false;
        }
        return attacker.level().getGameTime() < MOB_COOLDOWN_EXPIRY.getOrDefault(attacker, 0L);
    }

    /**
     * Schedules a moveset combo attack step for a mob entity.
     * Bypassed if experimental mob combat is disabled in server config.
     */
    public static void scheduleAttack(Mob attacker, Entity target, WeaponComboStep step, float defaultAttackRange) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }
        
        long currentTime = attacker.level().getGameTime();
        int currentStepIndex = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
        long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
        
        if (currentTime - lastAttackTime > 40) {
            currentStepIndex = 0;
        }
        
        MoveDefinition moveDef = MoveDefinitionLoader.INSTANCE.getMove(step.moveId);
        
        float windupSeconds = 0.5f; 
        float windowEndSeconds = 0.8f; 
        float durationSeconds = 1.0f;
        float attackRange = defaultAttackRange;
        float haste = step.haste != null ? step.haste : 1.0f;
        
        if (moveDef != null) {
            if (moveDef.attackWindowStart != null) {
                windupSeconds = moveDef.attackWindowStart;
            } else if (moveDef.animation != null) {
                if (FMLEnvironment.dist.isClient()) {
                    windupSeconds = ClientAnimationReader.getWindupFromAnimation(moveDef.animation, windupSeconds);
                } else {
                    HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation instructions for {}. Please define 'attack_window_start' in the datapack move JSON!", moveDef.animation);
                }
            }

            if (moveDef.attackWindowEnd != null) {
                windowEndSeconds = moveDef.attackWindowEnd;
            } else if (moveDef.animation != null) {
                if (FMLEnvironment.dist.isClient()) {
                    windowEndSeconds = ClientAnimationReader.getWindowEndFromAnimation(moveDef.animation, windupSeconds + 0.3f);
                }
            }

            if (moveDef.durationSeconds != null) {
                durationSeconds = moveDef.durationSeconds;
            } else if (moveDef.animation != null) {
                if (FMLEnvironment.dist.isClient()) {
                    durationSeconds = ClientAnimationReader.getAnimationLength(moveDef.animation);
                } else {
                    HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation length for {}. Please define 'durationSeconds' in the datapack move JSON!", moveDef.animation);
                }
            }
        }
        
        int windupTicks = (int) Math.max(1, (windupSeconds * 20.0f) / haste);
        int windowEndTicks = (int) Math.max(windupTicks + 1, (windowEndSeconds * 20.0f) / haste);
        int durationTicks = (int) Math.max(windowEndTicks + 1, (durationSeconds * 20.0f) / haste);
        
        TreeMap<Integer, AnimationTimelineCache.RootMotionData> rootMotion = null;
        if (moveDef != null && moveDef.animation != null && FMLEnvironment.dist.isClient()) {
            rootMotion = ClientAnimationReader.getRootMotionFromAnimation(moveDef.animation);
        }
        
        DELAYED_ATTACKS.add(new DelayedAttack(attacker, target, windupTicks, windowEndTicks, durationTicks, attackRange, step.damageMultiplier != null ? step.damageMultiplier : 1.0f, step, moveDef, rootMotion, (float)attacker.getY(), attacker.getYRot(), attacker.getYHeadRot(), attacker.getXRot()));
        
        ResourceLocation animId = moveDef != null ? ResourceLocation.parse(step.moveId) : null;
        if (animId != null) {
            PacketDistributor.sendToPlayersTrackingEntity(
                attacker,
                new S2C_PacketPlayMobAnimation(attacker.getId(), animId, haste)
            );
        }
        
        // Sounds are now played when the attack window starts (windupTicks)

        if (step.attackMovespeedReduction != null) {
            float reduction = step.attackMovespeedReduction.preAttack;
            if (reduction > 0) {
                AttributeInstance attr = attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                    attr.addTransientModifier(new AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }
        
        MOB_LAST_ATTACK_TIME.put(attacker, currentTime);
        MOB_COOLDOWN_EXPIRY.put(attacker, currentTime + durationTicks);
    }
    
    private static final ResourceLocation MOB_SLOWDOWN_UUID = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "mob_attack_slowdown");

    /**
     * Schedules a legacy windup ticks attack for a mob entity.
     * Bypassed if experimental mob combat is disabled in server config.
     */
    public static void scheduleAttack(Mob attacker, Entity target, int windupTicks, float attackRange) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }
        DELAYED_ATTACKS.add(new DelayedAttack(attacker, target, windupTicks, windupTicks + 1, windupTicks + 2, attackRange, 1.0f, null, null, null, (float)attacker.getY(), attacker.getYRot(), attacker.getYHeadRot(), attacker.getXRot()));
        long currentTime = attacker.level().getGameTime();
        MOB_LAST_ATTACK_TIME.put(attacker, currentTime);
        MOB_COOLDOWN_EXPIRY.put(attacker, currentTime + windupTicks + 2);
    }
    
    public static int getAndIncrementComboStep(Mob attacker, int maxComboSize) {
        long currentTime = attacker.level().getGameTime();
        long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
        int currentStep = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
        
        if (currentTime - lastAttackTime > 40) {
            currentStep = 0;
        }
        
        int nextStep = (currentStep + 1) % maxComboSize;
        MOB_COMBO_STEPS.put(attacker, nextStep);
        return currentStep;
    }

    public static float getNextAttackRange(Mob attacker) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(id);
        
        if (override != null && override.combat != null) {
            float fallback = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
            List<WeaponComboStep> activeMoveset = DatapackHelper.getMobMoveset(attacker);
            
            if (!activeMoveset.isEmpty()) {
                long currentTime = attacker.level().getGameTime();
                long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
                int currentStep = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
                if (currentTime - lastAttackTime > 40) {
                    currentStep = 0;
                }
                WeaponComboStep step = activeMoveset.get(currentStep);
                return step.mobAttackRange != null ? step.mobAttackRange : fallback;
            }
            return fallback;
        }
        return 2.5f;
    }

    public static boolean isExecutingDelayed() {
        return IS_EXECUTING_DELAYED.get();
    }

    /**
     * Updates active attack timelines, root motion, and mob cooldown expirations each tick.
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            if (!DELAYED_ATTACKS.isEmpty() || !MOB_COOLDOWN_EXPIRY.isEmpty()) {
                clearMobCombatState();
            }
            return;
        }

        if (!MOB_COOLDOWN_EXPIRY.isEmpty()) {
            Iterator<Map.Entry<Mob, Long>> iter = MOB_COOLDOWN_EXPIRY.entrySet().iterator();
            while (iter.hasNext()) {
                Map.Entry<Mob, Long> entry = iter.next();
                Mob mob = entry.getKey();
                if (mob == null || !mob.isAlive()) {
                    iter.remove();
                    continue;
                }
                if (mob.level().getGameTime() > entry.getValue()) {
                    AttributeInstance attr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                    }
                    iter.remove();
                }
            }
        }

        if (DELAYED_ATTACKS.isEmpty()) return;
        
        List<Runnable> pendingCombos = new ArrayList<>();

        Iterator<DelayedAttack> iterator = DELAYED_ATTACKS.iterator();
        while (iterator.hasNext()) {
            DelayedAttack attack = iterator.next();
            attack.currentTick++;

            if (attack.attacker == null || !attack.attacker.isAlive()) {
                iterator.remove();
                continue;
            }

            if (EntityHelper.isStunned(attack.attacker) || 
               (!attack.hasHit && attack.attacker.hasEffect(ModMobEffects.FLINCH))) {
                
                PacketDistributor.sendToPlayersTrackingEntity(
                        attack.attacker, 
                        new S2C_PacketCancelMobAnimation(attack.attacker.getId())
                );
                
                // If staggered (not just flinched), immediately play the stagger stance animation
                if (EntityHelper.isStunned(attack.attacker)) {
                    ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(attack.attacker.getType());
                    MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
                    if (override != null && override.stances.containsKey("onStaggered")) {
                        ResourceLocation animId = ResourceLocation.parse(override.stances.get("onStaggered"));
                        PacketDistributor.sendToPlayersTrackingEntity(
                            attack.attacker,
                            new S2C_PacketPlayMobAnimation(attack.attacker.getId(), animId, 1.0f)
                        );
                    }
                }
                
                // Clean up attack modifiers prematurely
                AttributeInstance attr = attack.attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                }
                
                MOB_COOLDOWN_EXPIRY.remove(attack.attacker);
                
                iterator.remove();
                continue;
            }

            // --- TRACKING DURING WINDUP ---
            boolean hasAnyRootRot = false;
            if (attack.rootMotion != null) {
                for (var data : attack.rootMotion.values()) {
                    if (data.rootYaw != null || data.headYaw != null || data.headPitch != null) {
                        hasAnyRootRot = true;
                        break;
                    }
                }
            }

            if (hasAnyRootRot && attack.currentTick < attack.windupTicks && attack.target != null && attack.target.isAlive()) {
                boolean canSee = true;
                if (ServerConfig.ENABLE_STEALTH_SYSTEM.get() && attack.target instanceof Player player) {
                    if (EntityHelper.getSightLevel(player, attack.attacker) < 40) {
                        canSee = false;
                    }
                }

                if (canSee) {
                    double dX = attack.target.getX() - attack.attacker.getX();
                    double dZ = attack.target.getZ() - attack.attacker.getZ();
                    double dY = attack.target.getEyeY() - attack.attacker.getEyeY();
                    
                    float desiredYaw = (float)(Math.atan2(dZ, dX) * (180F / Math.PI)) - 90.0F;
                    float diffYaw = Mth.wrapDegrees(desiredYaw - attack.rootMotionStartYaw);
                    // Acompanha até 25 graus por tick (rápido o suficiente para seguir o jogador)
                    attack.rootMotionStartYaw += Mth.clamp(diffYaw, -25.0f, 25.0f);
                    attack.rootMotionStartHeadYaw = attack.rootMotionStartYaw;
                    
                    double horizDist = Math.sqrt(dX * dX + dZ * dZ);
                    float desiredPitch = (float)(-(Math.atan2(dY, horizDist) * (180F / Math.PI)));
                    float diffPitch = Mth.wrapDegrees(desiredPitch - attack.rootMotionStartHeadPitch);
                    attack.rootMotionStartHeadPitch += Mth.clamp(diffPitch, -20.0f, 20.0f);

                    // Aplica a mira base antes de somar a animação
                    attack.attacker.setYRot(attack.rootMotionStartYaw);
                    attack.attacker.setYBodyRot(attack.rootMotionStartYaw);
                    attack.attacker.setYHeadRot(attack.rootMotionStartHeadYaw);
                    attack.attacker.setXRot(attack.rootMotionStartHeadPitch);
                }
            }

            // --- ROOT MOTION ---
            float interpolatedY = 0f;
            float interpolatedRootYaw = 0f;
            float interpolatedHeadYaw = 0f;
            float interpolatedHeadPitch = 0f;
            boolean hasY = false, hasRootYaw = false, hasHeadYaw = false, hasHeadPitch = false;

            if (attack.rootMotion != null && !attack.rootMotion.isEmpty()) {
                Integer prevTick = attack.rootMotion.floorKey(attack.currentTick);
                Integer nextTick = attack.rootMotion.ceilingKey(attack.currentTick);
                if (prevTick != null && nextTick != null) {
                    var prevD = attack.rootMotion.get(prevTick);
                    var nextD = attack.rootMotion.get(nextTick);
                    
                    if (prevTick.equals(nextTick)) {
                        if (prevD.yTranslation != null) { interpolatedY = prevD.yTranslation; hasY = true; }
                        if (prevD.rootYaw != null) { interpolatedRootYaw = prevD.rootYaw; hasRootYaw = true; }
                        if (prevD.headYaw != null) { interpolatedHeadYaw = prevD.headYaw; hasHeadYaw = true; }
                        if (prevD.headPitch != null) { interpolatedHeadPitch = prevD.headPitch; hasHeadPitch = true; }
                    } else {
                        float fraction = (float)(attack.currentTick - prevTick) / (nextTick - prevTick);
                        if (prevD.yTranslation != null && nextD.yTranslation != null) {
                            interpolatedY = prevD.yTranslation + (nextD.yTranslation - prevD.yTranslation) * fraction;
                            hasY = true;
                        }
                        if (prevD.rootYaw != null && nextD.rootYaw != null) {
                            interpolatedRootYaw = prevD.rootYaw + (nextD.rootYaw - prevD.rootYaw) * fraction;
                            hasRootYaw = true;
                        }
                        if (prevD.headYaw != null && nextD.headYaw != null) {
                            interpolatedHeadYaw = prevD.headYaw + (nextD.headYaw - prevD.headYaw) * fraction;
                            hasHeadYaw = true;
                        }
                        if (prevD.headPitch != null && nextD.headPitch != null) {
                            interpolatedHeadPitch = prevD.headPitch + (nextD.headPitch - prevD.headPitch) * fraction;
                            hasHeadPitch = true;
                        }
                    }
                } else if (prevTick != null) {
                    var d = attack.rootMotion.get(prevTick);
                    if (d.yTranslation != null) { interpolatedY = d.yTranslation; hasY = true; }
                    if (d.rootYaw != null) { interpolatedRootYaw = d.rootYaw; hasRootYaw = true; }
                    if (d.headYaw != null) { interpolatedHeadYaw = d.headYaw; hasHeadYaw = true; }
                    if (d.headPitch != null) { interpolatedHeadPitch = d.headPitch; hasHeadPitch = true; }
                } else if (nextTick != null) {
                    var d = attack.rootMotion.get(nextTick);
                    if (d.yTranslation != null) { interpolatedY = d.yTranslation; hasY = true; }
                    if (d.rootYaw != null) { interpolatedRootYaw = d.rootYaw; hasRootYaw = true; }
                    if (d.headYaw != null) { interpolatedHeadYaw = d.headYaw; hasHeadYaw = true; }
                    if (d.headPitch != null) { interpolatedHeadPitch = d.headPitch; hasHeadPitch = true; }
                }
            }

            if (hasY && interpolatedY != 0) {
                float targetY = attack.rootMotionStartY + interpolatedY;
                float requiredVelY = targetY - (float)attack.attacker.getY();
                attack.attacker.setDeltaMovement(attack.attacker.getDeltaMovement().x, requiredVelY, attack.attacker.getDeltaMovement().z);
            }
            
            if (hasRootYaw) {
                // Blockbench rotation applies as: Y is yaw (negative to turn right usually, but we need to subtract it)
                float targetYaw = attack.rootMotionStartYaw - interpolatedRootYaw;
                attack.attacker.setYRot(targetYaw);
                attack.attacker.setYBodyRot(targetYaw);
            }
            
            if (hasHeadYaw) {
                float targetHeadYaw = attack.rootMotionStartHeadYaw - interpolatedHeadYaw;
                attack.attacker.setYHeadRot(targetHeadYaw);
            }
            
            if (hasHeadPitch) {
                float targetHeadPitch = attack.rootMotionStartHeadPitch + interpolatedHeadPitch;
                attack.attacker.setXRot(targetHeadPitch);
            }
            // -------------------

            // Hit mark (windupTicks)
            if (attack.currentTick == attack.windupTicks && !attack.hasHit) {
                attack.hasHit = true;
                
                if (attack.step != null && attack.step.sounds != null && attack.step.sounds.containsKey("swing") && !attack.step.sounds.get("swing").isEmpty()) {
                    for (SoundLayer sound : attack.step.sounds.get("swing")) {
                        SoundEvent sfxEvent = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(sound.sound));
                        if (sfxEvent != null) attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfxEvent, SoundSource.HOSTILE, sound.volume, sound.pitch);
                    }
                } else if (attack.moveDef != null && attack.moveDef.sounds != null && attack.moveDef.sounds.containsKey("swing") && !attack.moveDef.sounds.get("swing").isEmpty()) {
                    for (SoundLayer sound : attack.moveDef.sounds.get("swing")) {
                        SoundEvent sfxEvent = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(sound.sound));
                        if (sfxEvent != null) attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfxEvent, SoundSource.HOSTILE, sound.volume, sound.pitch);
                    }
                }
                
                // Switch to duringAttack speed reduction
                if (attack.step != null && attack.step.attackMovespeedReduction != null) {
                    float reduction = attack.step.attackMovespeedReduction.duringAttack;
                    AttributeInstance attr = attack.attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                        if (reduction > 0) {
                            attr.addTransientModifier(new AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        }
                    }
                }

                if (attack.target != null && attack.target.isAlive() && attack.attacker.level() == attack.target.level()) {
                    double maxDist = attack.attackRange + attack.attacker.getBbWidth() + attack.target.getBbWidth();
                    if (attack.attacker.distanceToSqr(attack.target) <= (maxDist * maxDist)) {
                        IS_EXECUTING_DELAYED.set(true);
                        try {
                            double oldBaseDamage = attack.attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
                            double oldBaseKnockback = attack.attacker.getAttributeValue(Attributes.ATTACK_KNOCKBACK);
                            
                            // Aplica multiplicadores no atributo base de dano
                            AttributeInstance dmgAttr = attack.attacker.getAttribute(Attributes.ATTACK_DAMAGE);
                            if (dmgAttr != null) dmgAttr.setBaseValue(oldBaseDamage * attack.damageMultiplier);
                            
                            if (attack.step != null && attack.step.knockbackMultiplier != null) {
                                CURRENT_MOB_KNOCKBACK_MULTIPLIER.set(attack.step.knockbackMultiplier);
                            }
                            
                            List<SoundLayer> impactSounds = null;
                            if (attack.step != null && attack.step.sounds != null && attack.step.sounds.containsKey("impact") && !attack.step.sounds.get("impact").isEmpty()) {
                                impactSounds = attack.step.sounds.get("impact");
                            } else if (attack.moveDef != null && attack.moveDef.sounds != null && attack.moveDef.sounds.containsKey("impact") && !attack.moveDef.sounds.get("impact").isEmpty()) {
                                impactSounds = attack.moveDef.sounds.get("impact");
                            }

                            boolean hasImpactSound = impactSounds != null && !impactSounds.isEmpty();
                            
                            SUPPRESS_VANILLA_SOUNDS.set(true);
                            if (!hasImpactSound) ALLOW_VANILLA_ATTACK_SOUND.set(true);
                            boolean hit = attack.attacker.doHurtTarget(attack.target);
                            SUPPRESS_VANILLA_SOUNDS.set(false);
                            if (!hasImpactSound) ALLOW_VANILLA_ATTACK_SOUND.set(false);
                            CURRENT_MOB_KNOCKBACK_MULTIPLIER.remove();
                            
                            if (hit) {
                                if (hasImpactSound) {
                                    float basePitch = 1.0f + (attack.attacker.getRandom().nextFloat() - 0.5f) * 0.2f;
                                    for (SoundLayer layer : impactSounds) {
                                        if (layer.sound != null && !layer.sound.isEmpty()) {
                                            SoundEvent sfx = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(layer.sound));
                                            if (sfx != null) {
                                                attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfx, SoundSource.HOSTILE, layer.volume, layer.pitch * basePitch);
                                            }
                                        }
                                    }
                                } else {
                                    SoundEvent sfx = ModSounds.IMPACT.get();
                                    if (sfx != null) {
                                        attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfx, SoundSource.HOSTILE, 1.0f, 1.0f);
                                    }
                                }
                            }
                            
                            if (attack.step != null) {
                                // Aplica o dashImpulseStrength
                                if (attack.step.dashImpulseStrength != null && attack.step.dashImpulseStrength > 0) {
                                    Vec3 look = attack.attacker.getLookAngle();
                                    attack.attacker.setDeltaMovement(attack.attacker.getDeltaMovement().add(look.x * attack.step.dashImpulseStrength, 0, look.z * attack.step.dashImpulseStrength));
                                    attack.attacker.hasImpulse = true;
                                }
                            }
                            
                            // Restaura dano
                            if (dmgAttr != null) dmgAttr.setBaseValue(oldBaseDamage);
                        } finally {
                            IS_EXECUTING_DELAYED.set(false);
                        }
                    }
                }
            }
            
            // Post-attack mark (windowEndTicks)
            if (attack.currentTick == attack.windowEndTicks) {
                // Switch to postAttack speed reduction
                if (attack.step != null && attack.step.attackMovespeedReduction != null) {
                    float reduction = attack.step.attackMovespeedReduction.postAttack;
                    AttributeInstance attr = attack.attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                        if (reduction > 0) {
                            attr.addTransientModifier(new AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        }
                    }
                }
            }

            // End of animation (durationTicks)
            if (attack.currentTick >= attack.durationTicks) {
                // Remove modifier completely
                AttributeInstance attr = attack.attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                }
                iterator.remove();
                
                // Auto-combo logic
                int currentStep = MOB_COMBO_STEPS.getOrDefault(attack.attacker, 0);
                if (currentStep > 0) {
                    List<WeaponComboStep> activeMoveset = DatapackHelper.getMobMoveset(attack.attacker);
                    if (!activeMoveset.isEmpty() && currentStep < activeMoveset.size()) {
                        if (attack.target != null && attack.target.isAlive() && attack.attacker.level() == attack.target.level()) {
                            WeaponComboStep nextStep = activeMoveset.get(currentStep);
                            float defaultRange = 2.5f;
                            ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(attack.attacker.getType());
                            MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
                            if (override != null && override.combat != null && override.combat.attackRange != null) {
                                defaultRange = override.combat.attackRange;
                            }
                            float range = nextStep.mobAttackRange != null ? nextStep.mobAttackRange : defaultRange;
                            
                            double maxDist = range + attack.attacker.getBbWidth() + attack.target.getBbWidth();
                            if (attack.attacker.distanceToSqr(attack.target) <= (maxDist * maxDist)) {
                                pendingCombos.add(() -> {
                                    getAndIncrementComboStep(attack.attacker, activeMoveset.size());
                                    scheduleAttack(attack.attacker, attack.target, nextStep, range);
                                });
                            }
                        }
                    }
                }
            }
        }
        
        for (Runnable r : pendingCombos) {
            r.run();
        }
    }

    private static class DelayedAttack {
        public final Mob attacker;
        public final Entity target;
        public int currentTick = 0;
        public final int windupTicks;
        public final int windowEndTicks;
        public final int durationTicks;
        public final float attackRange;
        public final float damageMultiplier;
        public final WeaponComboStep step;
        public final MoveDefinition moveDef;
        public boolean hasHit = false;
        
        // Root Motion
        public final TreeMap<Integer, AnimationTimelineCache.RootMotionData> rootMotion;
        public final float rootMotionStartY;
        public float rootMotionStartYaw;
        public float rootMotionStartHeadYaw;
        public float rootMotionStartHeadPitch;

        public DelayedAttack(Mob attacker, Entity target, int windupTicks, int windowEndTicks, int durationTicks, float attackRange, float damageMultiplier, WeaponComboStep step, MoveDefinition moveDef, TreeMap<Integer, AnimationTimelineCache.RootMotionData> rootMotion, float rootMotionStartY, float rootMotionStartYaw, float rootMotionStartHeadYaw, float rootMotionStartHeadPitch) {
            this.attacker = attacker;
            this.target = target;
            this.windupTicks = windupTicks;
            this.windowEndTicks = windowEndTicks;
            this.durationTicks = durationTicks;
            this.attackRange = attackRange;
            this.damageMultiplier = damageMultiplier;
            this.step = step;
            this.moveDef = moveDef;
            this.rootMotion = rootMotion;
            this.rootMotionStartY = rootMotionStartY;
            this.rootMotionStartYaw = rootMotionStartYaw;
            this.rootMotionStartHeadYaw = rootMotionStartHeadYaw;
            this.rootMotionStartHeadPitch = rootMotionStartHeadPitch;
        }
    }

    private static class ClientAnimationReader {
        @OnlyIn(Dist.CLIENT)
        public static float getWindupFromAnimation(String animationId, float defaultWindup) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            var timeline = AnimationTimelineCache.getTimeline(animFileName);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_start".equals(entry.getValue())) {
                        return entry.getKey();
                    }
                }
            }
            return defaultWindup;
        }

        @OnlyIn(Dist.CLIENT)
        public static float getWindowEndFromAnimation(String animationId, float defaultEnd) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            var timeline = AnimationTimelineCache.getTimeline(animFileName);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_end".equals(entry.getValue())) {
                        return entry.getKey();
                    }
                }
            }
            return defaultEnd;
        }

        @OnlyIn(Dist.CLIENT)
        public static float getAnimationLength(String animationId) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            return AnimationTimelineCache.getAnimationLength(animFileName);
        }

        @OnlyIn(Dist.CLIENT)
        public static TreeMap<Integer, AnimationTimelineCache.RootMotionData> getRootMotionFromAnimation(String animationId) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            return AnimationTimelineCache.getRootMotion(animFileName);
        }
    }

    /**
     * Cleans up all pending mob attacks and modifiers when the combat system is disabled.
     */
    private static void clearMobCombatState() {
        for (DelayedAttack attack : DELAYED_ATTACKS) {
            if (attack.attacker != null && attack.attacker.isAlive()) {
                AttributeInstance attr = attack.attacker.getAttribute(Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                }
            }
        }
        DELAYED_ATTACKS.clear();

        for (Mob mob : MOB_COOLDOWN_EXPIRY.keySet()) {
            if (mob != null && mob.isAlive()) {
                AttributeInstance attr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                }
            }
        }
        MOB_COOLDOWN_EXPIRY.clear();
        MOB_COMBO_STEPS.clear();
        MOB_LAST_ATTACK_TIME.clear();
    }

    /**
     * Checks if a mob is currently constrained by active root motion rotations.
     * Returns false if experimental mob combat is disabled in server config.
     */
    public static boolean isMobUsingRootRotation(Mob mob) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return false;
        }
        for (DelayedAttack attack : DELAYED_ATTACKS) {
            if (attack.attacker == mob && attack.rootMotion != null) {
                for (AnimationTimelineCache.RootMotionData data : attack.rootMotion.values()) {
                    if (data.rootYaw != null || data.headYaw != null || data.headPitch != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
