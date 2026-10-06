package net.dndats.hackersandslashers.impl.combat.mechanics.mobs;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@EventBusSubscriber
public class ServerMobCombatManager {

    private static final List<DelayedAttack> DELAYED_ATTACKS = new ArrayList<>();
    private static final ThreadLocal<Boolean> IS_EXECUTING_DELAYED = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Boolean> SUPPRESS_VANILLA_SOUNDS = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Boolean> ALLOW_VANILLA_ATTACK_SOUND = ThreadLocal.withInitial(() -> false);
    public static final ThreadLocal<Float> CURRENT_MOB_KNOCKBACK_MULTIPLIER = ThreadLocal.withInitial(() -> null);
    
    @SubscribeEvent
    public static void onPlaySoundAtPosition(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition event) {
        if (SUPPRESS_VANILLA_SOUNDS.get() && (event.getSource() == net.minecraft.sounds.SoundSource.HOSTILE || event.getSource() == net.minecraft.sounds.SoundSource.NEUTRAL || event.getSource() == net.minecraft.sounds.SoundSource.PLAYERS)) {
            if (event.getSound() != null && event.getSound().value() != null) {
                net.minecraft.resources.ResourceLocation loc = event.getSound().value().getLocation();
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

    @SubscribeEvent
    public static void onPlaySoundAtEntity(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtEntity event) {
        if (SUPPRESS_VANILLA_SOUNDS.get() && (event.getSource() == net.minecraft.sounds.SoundSource.HOSTILE || event.getSource() == net.minecraft.sounds.SoundSource.NEUTRAL || event.getSource() == net.minecraft.sounds.SoundSource.PLAYERS)) {
            if (event.getSound() != null && event.getSound().value() != null) {
                net.minecraft.resources.ResourceLocation loc = event.getSound().value().getLocation();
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
    
    private static final java.util.Map<Mob, Integer> MOB_COMBO_STEPS = new java.util.WeakHashMap<>();
    private static final java.util.Map<Mob, Long> MOB_LAST_ATTACK_TIME = new java.util.WeakHashMap<>();
    private static final java.util.Map<Mob, Long> MOB_COOLDOWN_EXPIRY = new java.util.WeakHashMap<>();

    public static boolean isBusy(Mob attacker) {
        return attacker.level().getGameTime() < MOB_COOLDOWN_EXPIRY.getOrDefault(attacker, 0L);
    }

    public static void scheduleAttack(Mob attacker, Entity target, net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step, float defaultAttackRange) {
        
        long currentTime = attacker.level().getGameTime();
        int currentStepIndex = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
        long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
        
        if (currentTime - lastAttackTime > 40) {
            currentStepIndex = 0;
        }
        
        net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(step.moveId);
        
        float windupSeconds = 0.5f; 
        float windowEndSeconds = 0.8f; 
        float durationSeconds = 1.0f;
        float attackRange = defaultAttackRange;
        float haste = step.haste != null ? step.haste : 1.0f;
        
        if (moveDef != null) {
            if (moveDef.attackWindowStart != null) {
                windupSeconds = moveDef.attackWindowStart;
            } else if (moveDef.animation != null) {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    windupSeconds = ClientAnimationReader.getWindupFromAnimation(moveDef.animation, windupSeconds);
                } else {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation instructions for {}. Please define 'attack_window_start' in the datapack move JSON!", moveDef.animation);
                }
            }

            if (moveDef.attackWindowEnd != null) {
                windowEndSeconds = moveDef.attackWindowEnd;
            } else if (moveDef.animation != null) {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    windowEndSeconds = ClientAnimationReader.getWindowEndFromAnimation(moveDef.animation, windupSeconds + 0.3f);
                }
            }

            if (moveDef.durationSeconds != null) {
                durationSeconds = moveDef.durationSeconds;
            } else if (moveDef.animation != null) {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    durationSeconds = ClientAnimationReader.getAnimationLength(moveDef.animation);
                } else {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation length for {}. Please define 'durationSeconds' in the datapack move JSON!", moveDef.animation);
                }
            }
        }
        
        int windupTicks = (int) Math.max(1, (windupSeconds * 20.0f) / haste);
        int windowEndTicks = (int) Math.max(windupTicks + 1, (windowEndSeconds * 20.0f) / haste);
        int durationTicks = (int) Math.max(windowEndTicks + 1, (durationSeconds * 20.0f) / haste);
        
        java.util.TreeMap<Integer, net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.RootMotionData> rootMotion = null;
        if (moveDef != null && moveDef.animation != null && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            rootMotion = ClientAnimationReader.getRootMotionFromAnimation(moveDef.animation);
        }
        
        DELAYED_ATTACKS.add(new DelayedAttack(attacker, target, windupTicks, windowEndTicks, durationTicks, attackRange, step.damageMultiplier != null ? step.damageMultiplier : 1.0f, step, moveDef, rootMotion, (float)attacker.getY(), attacker.getYRot(), attacker.getYHeadRot(), attacker.getXRot()));
        
        net.minecraft.resources.ResourceLocation animId = moveDef != null ? net.minecraft.resources.ResourceLocation.parse(step.moveId) : null;
        if (animId != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(
                attacker,
                new net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation(attacker.getId(), animId, haste)
            );
        }
        
        // Sounds are now played when the attack window starts (windupTicks)

        if (step.attackMovespeedReduction != null) {
            float reduction = step.attackMovespeedReduction.preAttack;
            if (reduction > 0) {
                net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                    attr.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
        }
        
        MOB_LAST_ATTACK_TIME.put(attacker, currentTime);
        MOB_COOLDOWN_EXPIRY.put(attacker, currentTime + durationTicks);
    }
    
    private static final net.minecraft.resources.ResourceLocation MOB_SLOWDOWN_UUID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "mob_attack_slowdown");

    public static void scheduleAttack(Mob attacker, Entity target, int windupTicks, float attackRange) {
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
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride override = net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader.INSTANCE.getOverride(id);
        
        if (override != null && override.combat != null) {
            float fallback = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
            List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> activeMoveset = net.dndats.hackersandslashers.utils.helper.DatapackHelper.getMobMoveset(attacker);
            
            if (!activeMoveset.isEmpty()) {
                long currentTime = attacker.level().getGameTime();
                long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
                int currentStep = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
                if (currentTime - lastAttackTime > 40) {
                    currentStep = 0;
                }
                net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step = activeMoveset.get(currentStep);
                return step.mobAttackRange != null ? step.mobAttackRange : fallback;
            }
            return fallback;
        }
        return 2.5f;
    }

    public static boolean isExecutingDelayed() {
        return IS_EXECUTING_DELAYED.get();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!MOB_COOLDOWN_EXPIRY.isEmpty()) {
            Iterator<java.util.Map.Entry<Mob, Long>> iter = MOB_COOLDOWN_EXPIRY.entrySet().iterator();
            while (iter.hasNext()) {
                java.util.Map.Entry<Mob, Long> entry = iter.next();
                Mob mob = entry.getKey();
                if (mob == null || !mob.isAlive()) {
                    iter.remove();
                    continue;
                }
                if (mob.level().getGameTime() > entry.getValue()) {
                    net.minecraft.world.entity.ai.attributes.AttributeInstance attr = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                    }
                    iter.remove();
                }
            }
        }

        if (DELAYED_ATTACKS.isEmpty()) return;
        
        java.util.List<Runnable> pendingCombos = new ArrayList<>();

        Iterator<DelayedAttack> iterator = DELAYED_ATTACKS.iterator();
        while (iterator.hasNext()) {
            DelayedAttack attack = iterator.next();
            attack.currentTick++;

            if (attack.attacker == null || !attack.attacker.isAlive()) {
                iterator.remove();
                continue;
            }

            if (net.dndats.hackersandslashers.utils.helper.EntityHelper.isStunned(attack.attacker) || 
               (!attack.hasHit && attack.attacker.hasEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.FLINCH))) {
                
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(
                        attack.attacker, 
                        new net.dndats.hackersandslashers.common.network.packets.S2C_PacketCancelMobAnimation(attack.attacker.getId())
                );
                
                // If staggered (not just flinched), immediately play the stagger stance animation
                if (net.dndats.hackersandslashers.utils.helper.EntityHelper.isStunned(attack.attacker)) {
                    net.minecraft.resources.ResourceLocation mobId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(attack.attacker.getType());
                    net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride override = net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
                    if (override != null && override.stances.containsKey("onStaggered")) {
                        net.minecraft.resources.ResourceLocation animId = net.minecraft.resources.ResourceLocation.parse(override.stances.get("onStaggered"));
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(
                            attack.attacker,
                            new net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation(attack.attacker.getId(), animId, 1.0f)
                        );
                    }
                }
                
                // Clean up attack modifiers prematurely
                net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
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
                if (net.dndats.hackersandslashers.config.ServerConfig.ENABLE_STEALTH_SYSTEM.get() && attack.target instanceof net.minecraft.world.entity.player.Player player) {
                    if (net.dndats.hackersandslashers.utils.helper.EntityHelper.getSightLevel(player, attack.attacker) < 40) {
                        canSee = false;
                    }
                }

                if (canSee) {
                    double dX = attack.target.getX() - attack.attacker.getX();
                    double dZ = attack.target.getZ() - attack.attacker.getZ();
                    double dY = attack.target.getEyeY() - attack.attacker.getEyeY();
                    
                    float desiredYaw = (float)(Math.atan2(dZ, dX) * (180F / Math.PI)) - 90.0F;
                    float diffYaw = net.minecraft.util.Mth.wrapDegrees(desiredYaw - attack.rootMotionStartYaw);
                    // Acompanha até 25 graus por tick (rápido o suficiente para seguir o jogador)
                    attack.rootMotionStartYaw += net.minecraft.util.Mth.clamp(diffYaw, -25.0f, 25.0f);
                    attack.rootMotionStartHeadYaw = attack.rootMotionStartYaw;
                    
                    double horizDist = Math.sqrt(dX * dX + dZ * dZ);
                    float desiredPitch = (float)(-(Math.atan2(dY, horizDist) * (180F / Math.PI)));
                    float diffPitch = net.minecraft.util.Mth.wrapDegrees(desiredPitch - attack.rootMotionStartHeadPitch);
                    attack.rootMotionStartHeadPitch += net.minecraft.util.Mth.clamp(diffPitch, -20.0f, 20.0f);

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
                    for (net.dndats.hackersandslashers.datapacks.models.SoundLayer sound : attack.step.sounds.get("swing")) {
                        net.minecraft.sounds.SoundEvent sfxEvent = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(net.minecraft.resources.ResourceLocation.parse(sound.sound));
                        if (sfxEvent != null) attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfxEvent, net.minecraft.sounds.SoundSource.HOSTILE, sound.volume, sound.pitch);
                    }
                } else if (attack.moveDef != null && attack.moveDef.sounds != null && attack.moveDef.sounds.containsKey("swing") && !attack.moveDef.sounds.get("swing").isEmpty()) {
                    for (net.dndats.hackersandslashers.datapacks.models.SoundLayer sound : attack.moveDef.sounds.get("swing")) {
                        net.minecraft.sounds.SoundEvent sfxEvent = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(net.minecraft.resources.ResourceLocation.parse(sound.sound));
                        if (sfxEvent != null) attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfxEvent, net.minecraft.sounds.SoundSource.HOSTILE, sound.volume, sound.pitch);
                    }
                }
                
                // Switch to duringAttack speed reduction
                if (attack.step != null && attack.step.attackMovespeedReduction != null) {
                    float reduction = attack.step.attackMovespeedReduction.duringAttack;
                    net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                        if (reduction > 0) {
                            attr.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        }
                    }
                }

                if (attack.target != null && attack.target.isAlive() && attack.attacker.level() == attack.target.level()) {
                    double maxDist = attack.attackRange + attack.attacker.getBbWidth() + attack.target.getBbWidth();
                    if (attack.attacker.distanceToSqr(attack.target) <= (maxDist * maxDist)) {
                        IS_EXECUTING_DELAYED.set(true);
                        try {
                            double oldBaseDamage = attack.attacker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                            double oldBaseKnockback = attack.attacker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_KNOCKBACK);
                            
                            // Aplica multiplicadores no atributo base de dano
                            net.minecraft.world.entity.ai.attributes.AttributeInstance dmgAttr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                            if (dmgAttr != null) dmgAttr.setBaseValue(oldBaseDamage * attack.damageMultiplier);
                            
                            if (attack.step != null && attack.step.knockbackMultiplier != null) {
                                CURRENT_MOB_KNOCKBACK_MULTIPLIER.set(attack.step.knockbackMultiplier);
                            }
                            
                            java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> impactSounds = null;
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
                                    for (net.dndats.hackersandslashers.datapacks.models.SoundLayer layer : impactSounds) {
                                        if (layer.sound != null && !layer.sound.isEmpty()) {
                                            net.minecraft.sounds.SoundEvent sfx = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(net.minecraft.resources.ResourceLocation.parse(layer.sound));
                                            if (sfx != null) {
                                                attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfx, net.minecraft.sounds.SoundSource.HOSTILE, layer.volume, layer.pitch * basePitch);
                                            }
                                        }
                                    }
                                } else {
                                    net.minecraft.sounds.SoundEvent sfx = net.dndats.hackersandslashers.common.setup.ModSounds.IMPACT.get();
                                    if (sfx != null) {
                                        attack.attacker.level().playSound(null, attack.attacker.getX(), attack.attacker.getY(), attack.attacker.getZ(), sfx, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 1.0f);
                                    }
                                }
                            }
                            
                            if (attack.step != null) {
                                // Aplica o dashImpulseStrength
                                if (attack.step.dashImpulseStrength != null && attack.step.dashImpulseStrength > 0) {
                                    net.minecraft.world.phys.Vec3 look = attack.attacker.getLookAngle();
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
                    net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (attr != null) {
                        attr.removeModifier(MOB_SLOWDOWN_UUID);
                        if (reduction > 0) {
                            attr.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(MOB_SLOWDOWN_UUID, -reduction, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        }
                    }
                }
            }

            // End of animation (durationTicks)
            if (attack.currentTick >= attack.durationTicks) {
                // Remove modifier completely
                net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                if (attr != null) {
                    attr.removeModifier(MOB_SLOWDOWN_UUID);
                }
                iterator.remove();
                
                // Auto-combo logic
                int currentStep = MOB_COMBO_STEPS.getOrDefault(attack.attacker, 0);
                if (currentStep > 0) {
                    java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> activeMoveset = net.dndats.hackersandslashers.utils.helper.DatapackHelper.getMobMoveset(attack.attacker);
                    if (!activeMoveset.isEmpty() && currentStep < activeMoveset.size()) {
                        if (attack.target != null && attack.target.isAlive() && attack.attacker.level() == attack.target.level()) {
                            net.dndats.hackersandslashers.datapacks.models.WeaponComboStep nextStep = activeMoveset.get(currentStep);
                            float defaultRange = 2.5f;
                            net.minecraft.resources.ResourceLocation mobId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(attack.attacker.getType());
                            net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride override = net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);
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
        public final net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step;
        public final net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef;
        public boolean hasHit = false;
        
        // Root Motion
        public final java.util.TreeMap<Integer, net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.RootMotionData> rootMotion;
        public final float rootMotionStartY;
        public float rootMotionStartYaw;
        public float rootMotionStartHeadYaw;
        public float rootMotionStartHeadPitch;

        public DelayedAttack(Mob attacker, Entity target, int windupTicks, int windowEndTicks, int durationTicks, float attackRange, float damageMultiplier, net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step, net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef, java.util.TreeMap<Integer, net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.RootMotionData> rootMotion, float rootMotionStartY, float rootMotionStartYaw, float rootMotionStartHeadYaw, float rootMotionStartHeadPitch) {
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
        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static float getWindupFromAnimation(String animationId, float defaultWindup) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getTimeline(animFileName);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_start".equals(entry.getValue())) {
                        return entry.getKey();
                    }
                }
            }
            return defaultWindup;
        }

        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static float getWindowEndFromAnimation(String animationId, float defaultEnd) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getTimeline(animFileName);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_end".equals(entry.getValue())) {
                        return entry.getKey();
                    }
                }
            }
            return defaultEnd;
        }

        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static float getAnimationLength(String animationId) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            return net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getAnimationLength(animFileName);
        }

        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static java.util.TreeMap<Integer, net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.RootMotionData> getRootMotionFromAnimation(String animationId) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            return net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getRootMotion(animFileName);
        }
    }

    public static boolean isMobUsingRootRotation(Mob mob) {
        for (DelayedAttack attack : DELAYED_ATTACKS) {
            if (attack.attacker == mob && attack.rootMotion != null) {
                for (net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.RootMotionData data : attack.rootMotion.values()) {
                    if (data.rootYaw != null || data.headYaw != null || data.headPitch != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
