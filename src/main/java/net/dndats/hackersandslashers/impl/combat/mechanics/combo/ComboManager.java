package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerAttackController;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.data.WeaponStatsData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketStartPowerAttack;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free.BreakFreeManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import net.dndats.hackersandslashers.datapacks.enums.WeaponMaterial;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.datapacks.models.SoundLayer;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import java.util.List;
import java.util.ArrayList;


import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


public class ComboManager {

    private static final Map<Integer, ClientCombatState> STATES = new ConcurrentHashMap<>();

    public static ClientCombatState getState(Player player) {
        if (player == null) return new ClientCombatState();
        return STATES.computeIfAbsent(player.getId(), k -> new ClientCombatState());
    }

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    private static final int POWER_ATTACK_HOLD_TICKS = 7;

    private static boolean isStrictlyWeapon(net.minecraft.world.item.ItemStack item) {
        if (item.isEmpty()) return false;
        
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride override = net.dndats.hackersandslashers.utils.helper.ItemHelper.resolvePresetStats(item);
        if (override != null && override.itemCategory != null) {
            return override.itemCategory == net.dndats.hackersandslashers.datapacks.enums.ItemCategory.WEAPON;
        }
        
        return net.dndats.hackersandslashers.utils.helper.ItemHelper.getItemCategory(item) == net.dndats.hackersandslashers.datapacks.enums.ItemCategory.WEAPON;
    }

    @OnlyIn(Dist.CLIENT)
    public static void handleInput(InputEvent.MouseButton.Pre event) {
        if (net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer() == null || net.dndats.hackersandslashers.client.utils.ClientUtils.hasScreen()) return;
        ClientCombatState state = getState(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer());
        net.dndats.hackersandslashers.client.utils.SpamTracker.trackAction("ATTACK");

        if (event.getButton() == 0) {
            if (net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().hasEffect(ModMobEffects.STAGGER)) {
                if (event.getAction() == GLFW.GLFW_PRESS) {
                    BreakFreeManager.tryBreakFree(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer());
                }
                event.setCanceled(true);
                return;
            }

            if (!ItemHelper.isHoldingCombatItem(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer())) return;

            if (event.getAction() == GLFW.GLFW_PRESS) {
                boolean isStrictlyWeapon = isStrictlyWeapon(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().getMainHandItem());
                net.minecraft.world.phys.HitResult hit = net.minecraft.client.Minecraft.getInstance().hitResult;
                boolean aimingAtBlock = hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
                
                if (aimingAtBlock && !isStrictlyWeapon) {
                    return; // Do not cancel event, let Vanilla handle block mining
                }

                if (PlayerHelper.isParrying(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer())) {
                    net.dndats.hackersandslashers.impl.combat.mechanics.defense.parry.ParryManager.cancel(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer());
                    net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().stopUsingItem();
                    
                    state.isNextAttackPowerAttack = false;
                    net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                    state.resetCharge();
                    event.setCanceled(true);
                    return;
                }

                if (PlayerHelper.isMounted(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer())) {
                    state.isNextAttackPowerAttack = false;
                    net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                    state.resetCharge();
                    event.setCanceled(true);
                    return;
                }

                state.pressStartTick = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().tickCount;
                state.isNextAttackPowerAttack = false;
                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                if (state.pressStartTick != -1) {
                    int holdDurationTicks = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().tickCount - state.pressStartTick;
                    
                    if (state.isPowerAttackCharging) {
                        // Execute immediately
                        state.isNextAttackPowerAttack = true;
                        net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                        state.resetCharge();
                    } else if (holdDurationTicks < POWER_ATTACK_HOLD_TICKS) {
                        // Soltou rápido: ataque normal
                        state.isNextAttackPowerAttack = false;
                        net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                        state.resetCharge();
                    } else {
                        state.resetCharge();
                    }
                }
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void powerAttackBehavior() {
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();
        if (player == null) return;
        ClientCombatState state = getState(player);
        state.pendingTarget = net.minecraft.client.Minecraft.getInstance().hitResult;

        boolean hasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
        if (state.currentMoveId != null && !hasEnded) {
            if (state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_start"))) {
                state.queuedPowerAttack = true;
            }
            return;
        }

        // Cancela a animação de "charging" que fica presa na layer
        net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);

        var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
        
        float finalMultiplier = 2.0f;

        int comboIndex = PlayerHelper.getComboIndex(player);
        System.out.println("[DEBUG] powerAttackBehavior triggered! comboIndex: " + comboIndex);

        // Use the oneHanded or dualHanded step based on the style
        boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
        WeaponComboStep powerStep = null;
        
        if (state.grappledEntity != null && mainOverride != null && mainOverride.moveset != null) {
            var grappleAction = mainOverride.moveset.actions.get("hackersandslashers:hns_weapon_grapple_attack_event");
            if (grappleAction == null || (grappleAction.oneHanded.isEmpty() && grappleAction.dualHanded.isEmpty())) {
                return;
            }
        }
        
        if (mainOverride != null && mainOverride.moveset != null) {
            var attackAction = mainOverride.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
            if (attackAction != null) {
                List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                if (!attackList.isEmpty()) {
                    final int weaponLevel = Math.max(1, net.dndats.hackersandslashers.impl.manager.BondingManager.getWeaponLevel(player.getMainHandItem()));
                    
                    List<WeaponComboStep> validSteps = attackList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();

                    if (!validSteps.isEmpty()) {
                        WeaponComboStep baseStep = validSteps.get((comboIndex + state.powerComboOffset) % validSteps.size());
                        System.out.println("[DEBUG] baseStep found. Has onPowerAttack? " + (baseStep.onPowerAttack != null));
                        if (baseStep != null && baseStep.onPowerAttack != null && weaponLevel >= (baseStep.onPowerAttack.requiredLevel != null ? baseStep.onPowerAttack.requiredLevel : 0)) {
                            powerStep = baseStep.onPowerAttack;
                            System.out.println("[DEBUG] powerStep set! moveId: " + powerStep.moveId);
                        } else {
                            System.out.println("[DEBUG] baseStep or onPowerAttack was null, or weaponLevel too low. Falling back to normal attack.");
                            // Fallback: Se for nulo, apenas pulamos para o ataque normal
                            state.isNextAttackPowerAttack = false;
                            net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                            state.resetCharge();
                            return;
                        }
                    } else {
                        // Se não houver steps válidos, falha o power attack
                        state.isNextAttackPowerAttack = false;
                        net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                        state.resetCharge();
                        return;
                    }
                }
            }
        }
        
        if (state.grappledEntity != null) {
            state.grapplePowerAttackCount++;
        }
        state.powerComboOffset++;

        if (powerStep != null) {
            float cost = powerStep.energyCost != null ? powerStep.energyCost : 0.0f;
            if (net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.getCurrentEnergy() < cost) {
                state.resetCharge();
                return;
            }

            BladeTracker.cacheAttackVisuals(powerStep.usedHand != null && powerStep.usedHand.equals(net.dndats.hackersandslashers.datapacks.enums.UsedHand.BOTH), powerStep.trailParticle);
            finalMultiplier = powerStep.damageMultiplier != null ? powerStep.damageMultiplier : 2.0f;

            // Cache impulse values — they will be applied on attack window start
            state.pendingDashImpulse = powerStep.dashImpulseStrength;
            state.pendingJumpImpulse = powerStep.jumpImpulseStrength;
            state.pendingImpulseRequiresForward = true;

            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

            PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack(cost));

            String powerAnim = powerStep.moveId;
            System.out.println("[DEBUG] Playing power animation: " + powerAnim);

            boolean useLeft = false;
            ItemStack attackItem = player.getMainHandItem();

            if (powerStep.usedHand != null) {
                switch (powerStep.usedHand) {
                    case LEFT -> {
                        useLeft = true;
                        attackItem = player.getOffhandItem();
                    }
                    case RIGHT -> {
                        useLeft = false;
                        attackItem = player.getMainHandItem();
                    }
                    case BOTH -> {
                        useLeft = false;
                        attackItem = player.getMainHandItem();
                        // TODO: também pegar atributos de ambas as mãos
                    }
                }
            }

            if (net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.dndats.hackersandslashers.events.HnSWeaponPowerAttackEvent(player, attackItem)).isCanceled()) {
                if (state.grappledEntity != null) state.grapplePowerAttackCount--;
                PlayerHelper.setComboIndex(player, comboIndex);
                state.resetCharge();
                return;
            }
            net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.consumeEnergy(cost);

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastStep(player, powerStep);
            PlayerHelper.setLastAttackItem(player, attackItem);

            MoveDefinition move = MoveDefinitionLoader.getMove(powerAnim);
            float finalAnimSpeed = calculateClampedSpeed(player, powerStep, move);

            String animToPlay = (move != null && move.animation != null) ? move.animation : powerAnim;
            AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);
            
            boolean shouldApplyRootMotion = move != null && move.isRootMotion;
            var rmPower = AnimationTimelineCache.getRootMotion(powerAnim);
            
            if (shouldApplyRootMotion && !rmPower.isEmpty()) {
                state.currentRootMotionAnim = powerAnim;
                state.rootMotionStartY = (float) player.getY();
            } else {
                state.currentRootMotionAnim = null;
            }

            java.util.List<SoundLayer> releaseSounds = null;
            if (powerStep.sounds != null && powerStep.sounds.containsKey("release") && !powerStep.sounds.get("release").isEmpty()) {
                releaseSounds = powerStep.sounds.get("release");
            } else if (move != null && move.sounds != null && move.sounds.containsKey("release") && !move.sounds.get("release").isEmpty()) {
                releaseSounds = move.sounds.get("release");
            } else if (powerStep.sounds != null && powerStep.sounds.containsKey("swing") && !powerStep.sounds.get("swing").isEmpty()) {
                releaseSounds = powerStep.sounds.get("swing");
            } else if (move != null && move.sounds != null && move.sounds.containsKey("swing") && !move.sounds.get("swing").isEmpty()) {
                releaseSounds = move.sounds.get("swing");
            }

            if (releaseSounds == null || releaseSounds.isEmpty()) {
                String sound = null;
                WeaponMaterial mat = ItemHelper.getWeaponMaterial(attackItem);
                WeaponWeight weight = ItemHelper.getWeaponWeight(player, attackItem);
                if (mat == WeaponMaterial.WOOD) {
                    if (weight == WeaponWeight.LIGHT) sound = "hackersandslashers:wooden_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) sound = "hackersandslashers:wooden_medium_swing";
                    else sound = "hackersandslashers:wooden_heavy_swing";
                } else {
                    if (weight == WeaponWeight.LIGHT) sound = "hackersandslashers:metal_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) sound = "hackersandslashers:metal_medium_swing";
                    else sound = "hackersandslashers:metal_heavy_swing";
                }
                releaseSounds = new ArrayList<>();
                releaseSounds.add(new SoundLayer("hackersandslashers:base_whoosh", 1.0f, 1.0f));
                releaseSounds.add(new SoundLayer(sound, 1.0f, 1.0f));
            }

            state.pendingAttackSounds.clear();
            state.pendingAttackSounds.addAll(releaseSounds);

            state.currentMoveId = powerAnim;
            state.currentPowerAttackMultiplier = finalMultiplier;
            state.currentAttackAnimSpeed = finalAnimSpeed;
            state.currentAttackMovespeedReduction = powerStep.attackMovespeedReduction != null ? powerStep.attackMovespeedReduction : net.dndats.hackersandslashers.datapacks.models.WeaponComboStep.MovespeedReductionData.defaultReduction();
            
            state.firedInstructions.clear();
            handleAttackLogic(player, powerStep, move, finalAnimSpeed, state);
        }
    }



    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();

        if (player == null || PlayerHelper.isDodging(player)) return;
        ClientCombatState state = getState(player);
        state.pendingTarget = net.minecraft.client.Minecraft.getInstance().hitResult;

        var mainOverride = ItemHelper.resolvePresetStats(player.getMainHandItem());
        var offOverride = ItemHelper.resolvePresetStats(player.getOffhandItem());

        boolean isGrappling = state.grappledEntity != null;
        boolean isMounted = PlayerHelper.isMounted(player);

        if (isGrappling && mainOverride != null && mainOverride.moveset != null) {
            var grappleAction = mainOverride.moveset.actions.get("hackersandslashers:hns_weapon_grapple_attack_event");
            if (grappleAction == null || (grappleAction.oneHanded.isEmpty() && grappleAction.dualHanded.isEmpty())) {
                return;
            }
        }

        boolean isUltimate = net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager.isUltimateActive(player);
        boolean isGuarding = player.isBlocking() || PlayerHelper.isParrying(player);
        boolean isJumping = !player.onGround() && !player.getAbilities().flying && !player.isFallFlying() && !player.isInWater() && !player.onClimbable() && !player.isPassenger();
        
        String eventKey = "hackersandslashers:hns_weapon_attack_event";
        if (isGuarding) eventKey = "hackersandslashers:hns_weapon_bash_event";
        else if (isMounted) eventKey = "hackersandslashers:hns_weapon_mounted_attack_event";
        else if (isUltimate) eventKey = "hackersandslashers:hns_weapon_ultimate_attack_event";
        else if (isGrappling) eventKey = "hackersandslashers:hns_weapon_grapple_attack_event";
        else if (isJumping) eventKey = "hackersandslashers:hns_weapon_jump_attack_event";

        boolean mainHasEvent = mainOverride != null && mainOverride.moveset != null && mainOverride.moveset.actions.containsKey(eventKey);
        var mainAction = mainHasEvent ? mainOverride.moveset.actions.get(eventKey) : null;
        if (mainAction == null && mainOverride != null && mainOverride.moveset != null) {
            mainAction = mainOverride.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        }
        
        boolean offHasEvent = offOverride != null && offOverride.moveset != null && offOverride.moveset.actions.containsKey(eventKey);
        var offAction = offHasEvent ? offOverride.moveset.actions.get(eventKey) : null;
        if (offAction == null && offOverride != null && offOverride.moveset != null) {
            offAction = offOverride.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        }

        boolean hasMain = mainAction != null && !mainAction.oneHanded.isEmpty();
        boolean hasOff = offAction != null && !offAction.oneHanded.isEmpty();
        boolean isOffhandMultiHanded = offOverride != null && offOverride.handedness == net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness.MULTI_HANDED;
        boolean isMainhandMultiHanded = mainOverride != null && mainOverride.handedness == net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness.MULTI_HANDED;

        // If the offhand natively supports the current special event (like bash_event) but the main hand does not, prioritize offhand.
        boolean forceOffhand = !eventKey.equals("hackersandslashers:hns_weapon_attack_event") && offHasEvent && !mainHasEvent;

        if (!hasMain && (!isMounted && !isOffhandMultiHanded && !isMainhandMultiHanded || !hasOff) && !forceOffhand) return;

        boolean sameStyle = hasOff && mainOverride != null && mainOverride.weaponStyle != null && mainOverride.weaponStyle == offOverride.weaponStyle;
        boolean hasSpecialDualCombo = sameStyle && mainAction != null && !mainAction.dualHanded.isEmpty();

        List<WeaponComboStep> comboList;
        boolean offHandOnly = false;

        if (forceOffhand || (!hasMain && (isMounted || isOffhandMultiHanded || isMainhandMultiHanded) && hasOff)) {
            comboList = offAction.oneHanded;
            offHandOnly = true;
        } else if (hasSpecialDualCombo) {
            comboList = mainAction.dualHanded;
        } else {
            comboList = mainAction.oneHanded;
        }

        int comboIndex = PlayerHelper.getComboIndex(player);
        final int weaponLevel = Math.max(1, net.dndats.hackersandslashers.impl.manager.BondingManager.getWeaponLevel(offHandOnly ? player.getOffhandItem() : player.getMainHandItem()));

        List<WeaponComboStep> validSteps = comboList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();
        if (validSteps.isEmpty()) return;

        WeaponComboStep step = validSteps.get(comboIndex % validSteps.size());
        int maxComboLength = validSteps.size();

        float cost = step.energyCost != null ? step.energyCost : 0.0f;
        if (net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.getCurrentEnergy() < cost) {
            return;
        }

        boolean useLeft = false;
        ItemStack attackItem = player.getMainHandItem();

        if (offHandOnly) {
            useLeft = true;
            attackItem = player.getOffhandItem();
        } else if (step.usedHand != null) {
            switch (step.usedHand) {
                case LEFT -> {
                    useLeft = true;
                    attackItem = hasOff ? player.getOffhandItem() : player.getMainHandItem();
                }
                case RIGHT -> {
                    useLeft = false;
                    attackItem = player.getMainHandItem();
                }
                case BOTH -> {
                    useLeft = false;
                    attackItem = player.getMainHandItem();
                    // TODO: pegar atributos de ambas as mãos
                }
            }
        }

        boolean hasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
        if (state.currentMoveId != null && !hasEnded) {
            if (state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_start"))) {
                state.queuedAttack = true;
            }
            return;
        }

        net.dndats.hackersandslashers.events.HnSWeaponEvent attackEvent;
        if (isGrappling) {
            attackEvent = new net.dndats.hackersandslashers.events.HnSWeaponGrappleAttackEvent(player, attackItem);
        } else if (isUltimate) {
            attackEvent = new net.dndats.hackersandslashers.events.HnSWeaponUltimateAttackEvent(player, attackItem);
        } else {
            attackEvent = new net.dndats.hackersandslashers.events.HnSWeaponAttackEvent(player, attackItem);
        }

        if (net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(attackEvent).isCanceled()) {
            return;
        }

        if (cost > 0) {
            net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager.consumeEnergy(cost);
        }

        PlayerHelper.setLastHandLeft(player, useLeft);
        PlayerHelper.setLastStep(player, step);
        BladeTracker.cacheAttackVisuals(step.usedHand != null && step.usedHand.equals(net.dndats.hackersandslashers.datapacks.enums.UsedHand.BOTH), step.trailParticle);
        PlayerHelper.setLastAttackItem(player, attackItem);

        // Cache impulse values — they will be applied on attack window start
        state.pendingDashImpulse = step.dashImpulseStrength;
        state.pendingJumpImpulse = step.jumpImpulseStrength;
        state.pendingImpulseRequiresForward = true;

        String chosenMoveId = step.moveId;
        if (step.moveCritId != null) {
            double range = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            net.dndats.hackersandslashers.common.data.WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(attackItem, player);
            double attackRange = range * (stats != null ? stats.rangeMultiplier() : 1.0);
            
            AABB sweepBox = player.getBoundingBox().inflate(attackRange);
            java.util.List<LivingEntity> nearbyEntities = player.level().getEntitiesOfClass(LivingEntity.class, sweepBox, e -> e != player && e.isAlive() && !e.isSpectator());
            
            for (LivingEntity livingTarget : nearbyEntities) {
                if (player.hasLineOfSight(livingTarget) && net.dndats.hackersandslashers.utils.helper.StealthHelper.isOnFov(player, livingTarget, 180)) {
                    if (net.dndats.hackersandslashers.common.setup.ModCriticalHits.RIPOSTE.get().canBeApplied(player, livingTarget) || 
                        net.dndats.hackersandslashers.common.setup.ModCriticalHits.SNEAK_ATTACK.get().canBeApplied(player, livingTarget)) {
                        chosenMoveId = step.moveCritId;
                        
                        // Consume Stagger effect locally to prevent infinite client-side crit loops
                        if (livingTarget.level().isClientSide && livingTarget.hasEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER)) {
                            livingTarget.removeEffect(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER);
                        }
                        break;
                    }
                }
            }
        }

        MoveDefinition move = MoveDefinitionLoader.getMove(chosenMoveId);
        float finalAnimSpeed = calculateClampedSpeed(player, step, move);

        int next = comboIndex + 1;
        if (next >= maxComboLength) {
            next = 0;
        }

        if (isUltimate) {
            boolean isLast = (next == 0);
            PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketConsumeUltimateAttack(maxComboLength, isLast));
        }

        PlayerHelper.setComboIndex(player, next);
        if (isGrappling) {
            state.grappleBasicAttackCount++;
        }
        state.currentLastAttackComboTicker = 0;

        String animToPlay = (move != null && move.animation != null) ? move.animation : chosenMoveId;
        List<SoundLayer> soundsToPlay = null;
        if (move != null && move.sounds != null && move.sounds.containsKey("swing") && !move.sounds.get("swing").isEmpty()) {
            soundsToPlay = move.sounds.get("swing");
        } else if (step.sounds != null && step.sounds.containsKey("swing") && !step.sounds.get("swing").isEmpty()) {
            soundsToPlay = step.sounds.get("swing");
        }

        if (soundsToPlay == null || soundsToPlay.isEmpty()) {
            soundsToPlay = new ArrayList<>();
            WeaponMaterial mat = ItemHelper.getWeaponMaterial(attackItem);
            WeaponWeight weight = ItemHelper.getWeaponWeight(player, attackItem);
            
            String swingSound = "hackersandslashers:base_whoosh";
            if (player.isInWater() || player.isInLava()) {
                swingSound = "hackersandslashers:underwater_swing";
                soundsToPlay.add(new SoundLayer(swingSound, 1.0f, 1.0f));
            } else {
                if (mat == WeaponMaterial.WOOD) {
                    if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:wooden_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:wooden_medium_swing";
                    else swingSound = "hackersandslashers:wooden_heavy_swing";
                } else {
                    if (weight == WeaponWeight.LIGHT) swingSound = "hackersandslashers:metal_light_swing";
                    else if (weight == WeaponWeight.MEDIUM) swingSound = "hackersandslashers:metal_medium_swing";
                    else swingSound = "hackersandslashers:metal_heavy_swing";
                }
                
                soundsToPlay.add(new SoundLayer("hackersandslashers:base_whoosh", 1.0f, 1.0f));
                soundsToPlay.add(new SoundLayer(swingSound, 1.0f, 1.0f));
            }
        }

        if (animToPlay != null && !animToPlay.isEmpty()) {
            AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);
            
            boolean shouldApplyRootMotion = move != null && move.isRootMotion;
            var rm = AnimationTimelineCache.getRootMotion(animToPlay);
            
            if (shouldApplyRootMotion && !rm.isEmpty()) {
                state.currentRootMotionAnim = animToPlay;
                state.rootMotionStartY = (float) player.getY();
            } else {
                state.currentRootMotionAnim = null;
            }
        }

        state.pendingAttackSounds.clear();
        state.pendingAttackSounds.addAll(soundsToPlay);
        float basePitch = Math.clamp(step.haste != null ? step.haste : 1.0f, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F;

        state.currentMoveId = chosenMoveId;
        state.currentAttackAnimSpeed = finalAnimSpeed;
        state.currentPowerAttackMultiplier = 0.0f;
        state.currentAttackMovespeedReduction = step.attackMovespeedReduction != null ? step.attackMovespeedReduction : net.dndats.hackersandslashers.datapacks.models.WeaponComboStep.MovespeedReductionData.defaultReduction();
        
        state.firedInstructions.clear();
        state.powerComboOffset = 0;
        handleAttackLogic(player, step, move, finalAnimSpeed, state);
    }

    public static void handleComboReset(ClientTickEvent.Post event) {
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();

        if (player != null) {
            ClientCombatState state = getState(player);
            
            boolean mainHandSwapped = !ItemStack.isSameItem(player.getMainHandItem(), state.lastMainHandItem);
            boolean offHandSwapped = !ItemStack.isSameItem(player.getOffhandItem(), state.lastOffHandItem);

            if (mainHandSwapped || offHandSwapped) {
                if (state.currentMoveId != null || state.attackSlowdownTicks > 0 || state.isPowerAttackCharging || state.pressStartTick != -1) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null;
                    state.attackSlowdownTicks = 0;
                    PlayerHelper.setComboIndex(player, 0);
                    state.powerComboOffset = 0;
                    state.resetCharge();
                }
            }
            
            state.lastMainHandItem = player.getMainHandItem();
            state.lastOffHandItem = player.getOffhandItem();

            state.currentLastAttackComboTicker++;

            // Timeline Tracker: Corre solto independente do slowdown!
            if (state.currentMoveId != null) {
                boolean wasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                state.currentAnimationTimeSeconds += (0.05f * state.currentAttackAnimSpeed);
                
                // --- ROOT MOTION ---
                if (state.currentRootMotionAnim != null) {
                    var rm = AnimationTimelineCache.getRootMotion(state.currentRootMotionAnim);
                    if (!rm.isEmpty()) {
                        int currentAnimTick = Math.round(state.currentAnimationTimeSeconds * 20.0f);
                        
                        Integer prevTick = rm.floorKey(currentAnimTick);
                        Integer nextTick = rm.ceilingKey(currentAnimTick);
                        
                        float interpolatedY = 0f;
                        if (prevTick != null && nextTick != null) {
                            if (prevTick.equals(nextTick)) {
                                var data = rm.get(prevTick);
                                if (data != null && data.yTranslation != null) interpolatedY = data.yTranslation;
                            } else {
                                var prevData = rm.get(prevTick);
                                var nextData = rm.get(nextTick);
                                if (prevData != null && prevData.yTranslation != null && nextData != null && nextData.yTranslation != null) {
                                    float fraction = (float)(currentAnimTick - prevTick) / (nextTick - prevTick);
                                    interpolatedY = prevData.yTranslation + (nextData.yTranslation - prevData.yTranslation) * fraction;
                                }
                            }
                        } else if (prevTick != null) {
                            var data = rm.get(prevTick);
                            if (data != null && data.yTranslation != null) interpolatedY = data.yTranslation;
                        } else if (nextTick != null) {
                            var data = rm.get(nextTick);
                            if (data != null && data.yTranslation != null) interpolatedY = data.yTranslation;
                        }
                        
                        if (interpolatedY != 0) {
                            float targetY = state.rootMotionStartY + interpolatedY;
                            float requiredVelY = targetY - (float)player.getY();
                            player.setDeltaMovement(player.getDeltaMovement().x, requiredVelY, player.getDeltaMovement().z);
                        }
                    }
                }
                // -------------------
                
                net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
                if (move != null) {
                    boolean hasOverride = move.attackWindowStart != null && move.attackWindowEnd != null;
                    if (hasOverride) {
                        if (state.currentAnimationTimeSeconds >= move.attackWindowStart && !state.firedInstructions.contains("attack_window_start")) {
                            state.firedInstructions.add("attack_window_start");
                            onAttackWindowStart(player);
                        }
                        if (state.currentAnimationTimeSeconds >= move.attackWindowEnd && !state.firedInstructions.contains("attack_window_end")) {
                            state.firedInstructions.add("attack_window_end");
                            onAttackWindowEnd(player);
                        }
                    } else if (move.animation != null) {
                        String animId = move.animation.replace("hackersandslashers:", "");
                        var timeline = AnimationTimelineCache.getTimeline(animId);
                        
                        boolean hasStart = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_start"));
                        if (!hasStart && !state.firedInstructions.contains("attack_window_start") && state.currentAnimationTimeSeconds >= 0.05f) {
                            state.firedInstructions.add("attack_window_start");
                            onAttackWindowStart(player);
                        }
                        boolean hasEnd = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_end"));
                        if (!hasEnd && !state.firedInstructions.contains("attack_window_end") && state.currentAnimationTimeSeconds >= 0.15f) {
                            state.firedInstructions.add("attack_window_end");
                            onAttackWindowEnd(player);
                        }
                        
                        if (timeline != null) {
                            for (var entry : timeline.entrySet()) {
                                if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                    state.firedInstructions.add(entry.getValue());
                                    if (entry.getValue().startsWith("attack_window_start")) {
                                        onAttackWindowStart(player);
                                    } else if (entry.getValue().startsWith("attack_window_end")) {
                                        onAttackWindowEnd(player);
                                    } else if (entry.getValue().startsWith("item_dettach")) {
                                        net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.isDetached = true;
                                    } else if (entry.getValue().startsWith("item_attach")) {
                                        net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.isDetached = false;
                                    } else if (entry.getValue().contains(":")) {
                                        PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayAnimationSound(entry.getValue()));
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Fallback: se for apenas um ID de animação (como num Power Attack), lê a timeline diretamente!
                    String animId = state.currentMoveId.replace("hackersandslashers:", "");
                    var timeline = AnimationTimelineCache.getTimeline(animId);
                    
                    boolean hasStart = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_start"));
                    if (!hasStart && !state.firedInstructions.contains("attack_window_start") && state.currentAnimationTimeSeconds >= 0.05f) {
                        state.firedInstructions.add("attack_window_start");
                        onAttackWindowStart(player);
                    }
                    boolean hasEnd = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_end"));
                    if (!hasEnd && !state.firedInstructions.contains("attack_window_end") && state.currentAnimationTimeSeconds >= 0.15f) {
                        state.firedInstructions.add("attack_window_end");
                        onAttackWindowEnd(player);
                    }
                    
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                state.firedInstructions.add(entry.getValue());
                                if (entry.getValue().startsWith("attack_window_start")) {
                                    onAttackWindowStart(player);
                                } else if (entry.getValue().startsWith("attack_window_end")) {
                                    onAttackWindowEnd(player);
                                } else if (entry.getValue().startsWith("item_dettach")) {
                                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.isDetached = true;
                                } else if (entry.getValue().startsWith("item_attach")) {
                                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker.isDetached = false;
                                } else if (entry.getValue().contains(":")) {
                                    PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayAnimationSound(entry.getValue()));
                                }
                            }
                        }
                    }
                }
                
                boolean isEndedNow = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                if (!wasEnded && isEndedNow) {
                    if (state.queuedPowerAttack) {
                        state.queuedPowerAttack = false;
                        state.queuedAttack = false;
                        state.isNextAttackPowerAttack = true;
                        net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                    } else if (state.queuedAttack) {
                        state.queuedAttack = false;
                        state.isNextAttackPowerAttack = false;
                        net.dndats.hackersandslashers.client.utils.ClientUtils.invokeStartAttack();
                    }
                }

                // Fallback de segurança: Se a animação acabou e por algum motivo o attack_window_end não disparou
                String baseAnimId = state.currentMoveId.replace("hackersandslashers:", "");
                if (move != null && move.animation != null) {
                    baseAnimId = move.animation.replace("hackersandslashers:", "");
                }
                float animLength = AnimationTimelineCache.getAnimationLength(baseAnimId);
                if (state.currentAnimationTimeSeconds > animLength + 0.1f && BladeTracker.isEffectivelyAttacking()) {
                    BladeTracker.forceStopAttack();
                }
            }

            // --- Movement Speed Lerp Logic ---
            float targetReduction = 0.0f;
            if (state.attackSlowdownTicks > 0 && state.currentAttackMovespeedReduction != null) {
                boolean hasEnd = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                boolean hasStart = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_start"));
                if (hasEnd) {
                    targetReduction = state.currentAttackMovespeedReduction.postAttack;
                } else if (hasStart) {
                    targetReduction = state.currentAttackMovespeedReduction.duringAttack;
                } else {
                    targetReduction = state.currentAttackMovespeedReduction.preAttack;
                }
            }
            state.currentLerpedMovespeedReduction = Mth.lerp(0.3f, state.currentLerpedMovespeedReduction, targetReduction);
            // ---------------------------------

            if (state.attackSlowdownTicks > 0) {
                state.attackSlowdownTicks--;

                if (state.attackSlowdownTicks == 0) {
                    CameraEffects.onAttackEnd();

                    var layer = net.dndats.hackersandslashers.client.utils.ClientUtils.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

                    if (layer instanceof HnSPlayerAttackController animCtrl) {
                        animCtrl.speedModifier.setDynamicSpeed(0.8f);
                    }
                    
                    if (state.isPowerAttackCharging) {
                        var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
                        String animId = resolveChargeAnimation(player, override);
                        if (animId != null) {
                            boolean useLeft = false;
                            if (override != null && override.moveset != null) {
                                var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                                if (attackAction != null) {
                                    int comboIndex = PlayerHelper.getComboIndex(player);
                                    boolean isSameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                                    java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> attackList = isSameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                                    if (!attackList.isEmpty()) {
                                        net.dndats.hackersandslashers.datapacks.models.WeaponComboStep currentStep = attackList.get((comboIndex + state.powerComboOffset) % attackList.size());
                                        if (currentStep != null && currentStep.onPowerAttack != null) {
                                            useLeft = currentStep.onPowerAttack.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.LEFT;
                                        }
                                    }
                                }
                            }
                            Animator.playPowerAttackChargeAnimation(player, animId, useLeft);
                        }
                    }
                    // Removemos o forceStopAttack() daqui para a hitbox durar o tempo que a Timeline mandar!
                }
            } else if (state.attackSlowdownTicks == 0) {
                // Mecânica de Animation Canceling
                // Só é permitida DEPOIS que o Attack Cooldown termina e a Hitbox já foi fechada!
                boolean isMoving = PlayerHelper.isWalkingOrRunning(player);

                boolean canCancel = true;
                if (state.currentMoveId != null) {
                    net.dndats.hackersandslashers.datapacks.models.MoveDefinition move = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
                    boolean hasHitboxOverride = move != null && move.attackWindowStart != null && move.attackWindowEnd != null;
                    if (hasHitboxOverride) {
                        canCancel = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                    }
                }

                if ((player.isSprinting() || isMoving) && state.currentMoveId != null && canCancel) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null; // Apenas limpa a memória da animação cancelada, sem resetar o combo!
                }
            }

            if (state.currentLastAttackComboTicker >= MAX_LAST_ATTACK_COMBO_DURATION) {
                if (state.grappledEntity == null) {
                    PlayerHelper.setComboIndex(player, 0);
                    state.powerComboOffset = 0;
                }
            }

            if (state.pressStartTick != -1) {
                int heldTimeTicks = player.tickCount - state.pressStartTick;
                
                if (heldTimeTicks >= 200) {
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER);
                    net.dndats.hackersandslashers.utils.helper.Animator.cancelAnimation(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                    
                    state.resetCharge();
                } else if (heldTimeTicks >= POWER_ATTACK_HOLD_TICKS && !state.isPowerAttackCharging && !net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager.isUltimateActive(player)) {
                    boolean canCharge = true;
                    boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                    var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
                    
                    if (override != null && override.moveset != null) {
                        var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                        var grappleAction = override.moveset.actions.get("hackersandslashers:hns_weapon_grapple_attack_event");
                        
                        if (state.grappledEntity != null && (grappleAction == null || (grappleAction.oneHanded.isEmpty() && grappleAction.dualHanded.isEmpty()))) {
                            canCharge = false;
                        } else if (attackAction != null) {
                            java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> pList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                            
                            if (!pList.isEmpty()) {
                                final int weaponLevel = Math.max(1, net.dndats.hackersandslashers.impl.manager.BondingManager.getWeaponLevel(player.getMainHandItem()));
                                
                                java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> validSteps = pList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();
                                
                                if (!validSteps.isEmpty()) {
                                    int comboIndex = PlayerHelper.getComboIndex(player);
                                    net.dndats.hackersandslashers.datapacks.models.WeaponComboStep currentStep = validSteps.get(comboIndex % validSteps.size());
                                    
                                    if (currentStep.onPowerAttack == null || weaponLevel < (currentStep.onPowerAttack.requiredLevel != null ? currentStep.onPowerAttack.requiredLevel : 0)) {
                                        canCharge = false;
                                    } else if (state.grappledEntity != null && state.grapplePowerAttackCount >= validSteps.size()) {
                                        canCharge = false;
                                    }
                                } else {
                                    canCharge = false;
                                }
                            }
                        }
                    }

                    if (!canCharge) {
                        state.resetCharge();
                        return;
                    }

                    if (canCharge) {
                        // Entra no estado de charge (animação)
                        state.isPowerAttackCharging = true;
                        String animId = resolveChargeAnimation(player, override);
                        if (animId != null && state.attackSlowdownTicks == 0) {
                            boolean useLeft = false;
                            if (override != null && override.moveset != null) {
                                var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                                if (attackAction != null) {
                                    int comboIndex = PlayerHelper.getComboIndex(player);
                                    boolean isSameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                                    java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> attackList = isSameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                                    if (!attackList.isEmpty()) {
                                        net.dndats.hackersandslashers.datapacks.models.WeaponComboStep currentStep = attackList.get((comboIndex + state.powerComboOffset) % attackList.size());
                                        if (currentStep != null && currentStep.onPowerAttack != null) {
                                            useLeft = currentStep.onPowerAttack.usedHand == net.dndats.hackersandslashers.datapacks.enums.UsedHand.LEFT;
                                        }
                                    }
                                }
                            }
                            Animator.playPowerAttackChargeAnimation(player, animId, useLeft);
                        }
                    }
                }
            }

        }
    }
    private static float calculateClampedSpeed(Player player, WeaponComboStep step, MoveDefinition move) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
        
        boolean hasAttackSpeedModifier = weapon.getAttributeModifiers().modifiers().stream()
                .anyMatch(entry -> entry.attribute() == net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);

        if (!hasAttackSpeedModifier && player instanceof net.minecraft.client.player.LocalPlayer localPlayer) {
            float baseAttackSpeed = (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            
            ClientCombatState state = getState(player);
            int ticksSinceLastAttack = 100;
            if (state.lastAttackTick > 0) {
                ticksSinceLastAttack = localPlayer.tickCount - state.lastAttackTick;
            }
            state.lastAttackTick = localPlayer.tickCount;
            
            if (ticksSinceLastAttack > 20) {
                attackSpeed = baseAttackSpeed;
            } else {
                float clickSpeed = 20.0f / Math.max(1, ticksSinceLastAttack);
                attackSpeed = Math.min(clickSpeed, baseAttackSpeed);
            }
        }
        
        attackSpeed = (float) Math.sqrt(attackSpeed);

        float hasteFactor = step.haste != null ? step.haste : 1.0f;
        float finalAttackSpeed = attackSpeed * hasteFactor;
        
        int totalDurationTicks = Math.max(5, (int) (20.0f / finalAttackSpeed));
        float targetDurationSeconds = totalDurationTicks / 20.0f;
        
        if (move != null && move.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.ON_HIT) {
            return Mth.clamp(finalAttackSpeed, 0.1f, 10.0f);
        }
        
        float syncPoint = -1.0f;
        
        if (move != null) {
            if (move.attackWindowEnd != null) {
                syncPoint = move.attackWindowEnd;
            } else if (move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                var timeline = AnimationTimelineCache.getTimeline(animId);
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_end".equals(entry.getValue())) {
                        syncPoint = entry.getKey();
                        break;
                    }
                }
            }
        }
        
        if (syncPoint > 0) {
            // Se encontramos o "attack_window_end", queremos que o acerto aconteça
            // ANTES do fim do cooldown, deixando um "recovery buffer" para o jogador.
            // Aqui, o dano acontece em 80% do cooldown, e os 20% finais são a recuperação.
            float desiredHitTime = targetDurationSeconds * 0.80f;
            float rawAnimSpeed = syncPoint / desiredHitTime;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        } else {
            // Fallback: Se não tem attack_window_end, sincroniza o tamanho total da animação com 100% do cooldown
            float animLength = 1.0f;
            if (move != null && move.animation != null) {
                String animId = move.animation.replace("hackersandslashers:", "");
                animLength = AnimationTimelineCache.getAnimationLength(animId);
            }
            float rawAnimSpeed = animLength / targetDurationSeconds;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        }
    }

    public static void handleAttackLogic(Player player, WeaponComboStep step, MoveDefinition move, float animSpeed, ClientCombatState state) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
        attackSpeed = (float) Math.sqrt(attackSpeed);

        float hasteFactor = step.haste != null ? step.haste : 1.0f;
        float finalAttackSpeed = attackSpeed * hasteFactor;
        
        int totalDuration = Math.max(5, (int) (20.0f / finalAttackSpeed));

        state.attackSlowdownTicks = totalDuration;
        state.maxAttackSlowdownDuration = totalDuration;
        
        // Se um novo ataque começou e a hitbox do antigo ainda estava viva, devemos forçar o encerramento!
        if (BladeTracker.isEffectivelyAttacking()) {
            BladeTracker.forceStopAttack();
        }
        
        state.currentAnimationTimeSeconds = 0.0f;
        state.firedInstructions.clear();
        
        if (move != null && move.hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.ON_HIT) {
            // Damage is deferred until onAttackWindowStart
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowStart(Player player) {
        if (!(player instanceof LocalPlayer localPlayer)) return;
        ClientCombatState state = getState(localPlayer);
        
        if (state.currentMoveId == null) return;
        
        if (!state.pendingAttackSounds.isEmpty()) {
            float basePitch = 1.0f + (localPlayer.getRandom().nextFloat() - 0.5f) * 0.2f;
            for (SoundLayer soundLayer : state.pendingAttackSounds) {
                if (soundLayer.sound != null) {
                    PlayerHelper.playSoundById(localPlayer, soundLayer.sound, soundLayer.volume, basePitch * soundLayer.pitch);
                }
            }
            state.pendingAttackSounds.clear();
        }
        
        ItemStack weapon = PlayerHelper.getLastAttackItem(localPlayer);
        WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(weapon, localPlayer);
        double playerReach = localPlayer.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        float rangeMultiplier = (float) (stats.rangeMultiplier() * (playerReach / 3.0));
        
        CameraEffects.onAttackStart(state.currentMoveId, PlayerHelper.wasLastAttackLeftHanded(localPlayer));

        net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.getMove(state.currentMoveId);
        net.dndats.hackersandslashers.datapacks.enums.HitType hitType = moveDef != null ? moveDef.hitType : net.dndats.hackersandslashers.datapacks.enums.HitType.SLASH;
        
        net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step = PlayerHelper.lastComboStep(localPlayer);
        boolean isPower = state.currentPowerAttackMultiplier > 0.0f;
        java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> impactSounds = null;
        if (step != null && step.sounds.containsKey("impact")) {
            impactSounds = step.sounds.get("impact");
        } else if (moveDef != null && moveDef.sounds.containsKey("impact")) {
            impactSounds = moveDef.sounds.get("impact");
        }
        
        // Execute Release Events
        if (step != null) {
            ActionExecutor.executeEvent(localPlayer, null, step, "onAttackRelease");
        }
        
        // Apply cached impulses at attack window start
        if (state.pendingDashImpulse != null && state.pendingDashImpulse > 0.0f && (!state.pendingImpulseRequiresForward || localPlayer.input.up)) {
            Vec3 look = localPlayer.getLookAngle();
            Vec3 dashVec;
            if (localPlayer.isInWater()) {
                dashVec = look.scale(state.pendingDashImpulse);
            } else {
                dashVec = localPlayer.onGround()
                    ? new Vec3(look.x, 0.0, look.z).normalize().scale(state.pendingDashImpulse)
                    : look.scale(state.pendingDashImpulse);
            }
            net.dndats.hackersandslashers.client.utils.ClientMovementHelper.applyDashEffects(localPlayer, localPlayer.getDeltaMovement().add(dashVec), true, 15, true);
        }
        if (state.pendingJumpImpulse != null && state.pendingJumpImpulse > 0.0f && !localPlayer.onGround()) {
            localPlayer.setDeltaMovement(localPlayer.getDeltaMovement().add(0, state.pendingJumpImpulse, 0));
            localPlayer.hasImpulse = true;
        }
        state.pendingDashImpulse = null;
        state.pendingJumpImpulse = null;

        BladeTracker.startAttackWindow(localPlayer, hitType, rangeMultiplier, isPower, state.currentPowerAttackMultiplier > 0 ? state.currentPowerAttackMultiplier : 1.0f, impactSounds);

        if (hitType == net.dndats.hackersandslashers.datapacks.enums.HitType.ON_HIT) {
            net.minecraft.world.phys.HitResult hit = net.minecraft.client.Minecraft.getInstance().hitResult;
            if (hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY) {
                net.minecraft.world.entity.Entity target = ((net.minecraft.world.phys.EntityHitResult) hit).getEntity();
                Vec3 hitPos = hit.getLocation();
                
                float maxRange = (float) localPlayer.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
                if (step != null && step.mobAttackRange != null) {
                    maxRange = step.mobAttackRange;
                }
                
                double distanceToHit = localPlayer.getEyePosition().distanceTo(hitPos);
                
                if (distanceToHit <= maxRange) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketPerformAttack(
                        target.getId(), isPower, state.currentPowerAttackMultiplier > 0 ? state.currentPowerAttackMultiplier : 1.0f,
                        true, hitPos.x, hitPos.y, hitPos.z, hitType, 0, 0, 0, impactSounds
                    ));
                }
            }
        }
    }


    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowEnd(Player player) {
        BladeTracker.stopAttackWindow();
        if (player instanceof net.minecraft.client.player.AbstractClientPlayer clientPlayer) {
            net.dndats.api.animations.DynamicAnimationHandler.restartIdleAnimation(clientPlayer);
        }
    }

    public static float getMovementMultiplier(Player player) {
        ClientCombatState state = getState(player);
        if (state.attackSlowdownTicks > 0) {
            return 1.0f - state.currentLerpedMovespeedReduction;
        }

        if (state.pressStartTick != -1 && !state.isNextAttackPowerAttack) {
            var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
            WeaponComboStep powerStep = null;
            if (override != null && override.moveset != null) {
                var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                if (attackAction != null) {
                    int comboIndex = PlayerHelper.getComboIndex(player);
                    boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                    java.util.List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                    if (!attackList.isEmpty()) {
                        WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                        if (currentStep != null && currentStep.onPowerAttack != null) {
                            powerStep = currentStep.onPowerAttack;
                        }
                    }
                }
            }
            if (powerStep != null && powerStep.attackMovespeedReduction != null) {

                int holdDurationTicks = player.tickCount - state.pressStartTick;

                if (powerStep.attackMovespeedReduction != null) {
                    float targetSpeed = 1.0f - powerStep.attackMovespeedReduction.duringAttack;
                    float progress = Mth.clamp((float) holdDurationTicks / 20.0f, 0f, 1f); // max slowdown reached in 1 second

                    return Mth.lerp(progress, 1.0f, targetSpeed);
                }
            }
        }

        return 1.0f;
    }

    // Helpers

    public static boolean isChargingPowerAttack(Player player) {
        return getState(player).pressStartTick != -1;
    }
    @OnlyIn(Dist.CLIENT)
    private static String resolveChargeAnimation(Player player, net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride override) {
        if (override != null && override.moveset != null) {
            var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
            if (attackAction != null) {
                int comboIndex = PlayerHelper.getComboIndex(player) + getState(player).powerComboOffset;
                boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                if (!attackList.isEmpty()) {
                    net.dndats.hackersandslashers.datapacks.models.WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                    if (currentStep != null && currentStep.onPowerAttack != null && currentStep.onPowerAttack.chargeAnimation != null) {
                        return currentStep.onPowerAttack.chargeAnimation;
                    }
                }
            }
        }
        if (override != null && override.stances != null) {
            return override.stances.getOnPowerCharge(player, false);
        }
        return null;
    }
}