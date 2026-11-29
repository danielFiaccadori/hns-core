package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.google.gson.JsonObject;
import java.util.TreeMap;
import java.util.function.Function;
import net.dndats.hackersandslashers.animations.DynamicAnimationHandler;
import net.dndats.hackersandslashers.animations.HnSPlayerAttackController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.utils.helper.AnimationHelper;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.utils.SpamTracker;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.client.effects.RollVfxManager;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.common.data.WeaponStatsData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketConsumeAttackCharge;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketConsumeUltimateAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPerformAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayAnimationSound;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketStartPowerAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerDodge;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hnscript.utils.helper.HnsEntityHelper;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.UsedHand;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.enums.WeaponMaterial;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetActionData;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import org.joml.Vector3f;
import net.dndats.hackersandslashers.events.HnSWeaponAttackEvent;
import net.dndats.hackersandslashers.events.HnSWeaponEvent;
import net.dndats.hackersandslashers.events.HnSWeaponPowerAttackEvent;
import net.dndats.hackersandslashers.events.HnSWeaponUltimateAttackEvent;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.break_free.BreakFreeManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour.CombatParkourManager;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.RootMotionHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.lwjgl.glfw.GLFW;

// ░█▀▀░█▀█░█▄█░█▀▄░█▀█░░░█▄█░█▀█░█▀█░█▀█░█▀▀░█▀▀░█▀▄
// ░█░░░█░█░█░█░█▀▄░█░█░░░█░█░█▀█░█░█░█▀█░█░█░█▀▀░█▀▄
// ░▀▀▀░▀▀▀░▀░▀░▀▀░░▀▀▀░░░▀░▀░▀░▀░▀░▀░▀░▀░▀▀▀░▀▀▀░▀░▀

public class ComboManager {

    private static final Map<Integer, ClientCombatState> STATES = new ConcurrentHashMap<>();

    /**
     * Retrieves or creates the client combat state for the specified player.
     */
    public static ClientCombatState getState(Player player) {
        if (player == null) return new ClientCombatState();
        return STATES.computeIfAbsent(player.getId(), k -> new ClientCombatState());
    }

    private static final int MAX_LAST_ATTACK_COMBO_DURATION = 80;
    private static final int POWER_ATTACK_HOLD_TICKS = 7;
    public static final float FLURRY_SPEED_THRESHOLD = 12.0f;

    /**
     * Checks whether an item stack is categorized strictly as a combat weapon rather than a tool.
     */
    private static boolean isStrictlyWeapon(ItemStack item) {
        if (item.isEmpty()) return false;
        
        CombatItem override = ItemHelper.resolveScriptStats(item);
        if (override != null && override.itemCategory != null) {
            return override.itemCategory == ItemCategory.WEAPON;
        }
        
        return ItemHelper.getItemCategory(item) == ItemCategory.WEAPON;
    }

    /**
     * Intercepts mouse attack button presses and releases to dispatch basic attacks, power charges, or break-free attempts.
     */
    @OnlyIn(Dist.CLIENT)
    public static void handleInput(InputEvent.MouseButton.Pre event) {
        if (ClientUtils.getClientPlayer() == null || ClientUtils.hasScreen()) return;
        ClientCombatState state = getState(ClientUtils.getClientPlayer());

        if (event.getButton() == 0) {
            if (ClientUtils.getClientPlayer().hasEffect(ModMobEffects.STAGGER)) {
                if (event.getAction() == GLFW.GLFW_PRESS) {
                    BreakFreeManager.tryBreakFree(ClientUtils.getClientPlayer());
                }
                event.setCanceled(true);
                return;
            }

            if (!ItemHelper.isHoldingCombatItem(ClientUtils.getClientPlayer())) return;

            if (event.getAction() == GLFW.GLFW_PRESS) {
                SpamTracker.trackAction("ATTACK");
                boolean isStrictlyWeapon = isStrictlyWeapon(ClientUtils.getClientPlayer().getMainHandItem());
                HitResult hit = Minecraft.getInstance().hitResult;
                boolean aimingAtBlock = hit != null && hit.getType() == HitResult.Type.BLOCK;
                
                if (aimingAtBlock && !isStrictlyWeapon && !PlayerHelper.isGrappling(ClientUtils.getClientPlayer()) && !PlayerHelper.isGuarding(ClientUtils.getClientPlayer())) {
                    return;
                }

                if (PlayerHelper.isParrying(ClientUtils.getClientPlayer())) {
                    DefenseManager.cancel(ClientUtils.getClientPlayer());
                    ClientUtils.getClientPlayer().stopUsingItem();
                    
                    state.isNextAttackPowerAttack = false;
                    ClientUtils.invokeStartAttack();
                    state.resetCharge();
                    event.setCanceled(true);
                    return;
                }

                if (PlayerHelper.isMounted(ClientUtils.getClientPlayer())) {
                    state.isNextAttackPowerAttack = false;
                    ClientUtils.invokeStartAttack();
                    state.resetCharge();
                    event.setCanceled(true);
                    return;
                }

                state.pressStartTick = ClientUtils.getClientPlayer().tickCount;
                state.isNextAttackPowerAttack = false;
                event.setCanceled(true);
            } else if (event.getAction() == GLFW.GLFW_RELEASE) {
                if (state.pressStartTick != -1 || state.isPowerAttackCharging) {
                    int holdDurationTicks = state.pressStartTick != -1 ? (ClientUtils.getClientPlayer().tickCount - state.pressStartTick) : POWER_ATTACK_HOLD_TICKS;
                    
                    if (state.isPowerAttackCharging) {
                        Player clientPlayer = ClientUtils.getClientPlayer();
                        Animator.cancelAnimation(clientPlayer, PlayerAnimator.ACTION_LAYER);
                        Animator.cancelAnimation(clientPlayer, PlayerAnimator.PARKOUR_LAYER);

                        // Clear active charging envelopment so it does not linger after hold release
                        EnvelopmentManager.clearAllEnvelopments(clientPlayer);

                        WeaponComboStep legacyChargingStep = state.currentChargingStep;
                        CombatEventDispatcher.dispatchHoldRelease(
                                clientPlayer,
                                clientPlayer.getMainHandItem(),
                                legacyChargingStep,
                                Map.of(
                                        "holdTicks", holdDurationTicks,
                                        "isUltimateActive", AbilityManager.isUltimateActive(clientPlayer),
                                        "isFirstPerson", Minecraft.getInstance().options.getCameraType().isFirstPerson()
                                )
                        );

                        if (legacyChargingStep != null) {
                            state.isNextAttackPowerAttack = true;
                            ClientUtils.invokeStartAttack();
                        } else {
                            state.isNextAttackPowerAttack = false;
                        }
                        state.resetCharge();
                    } else if (holdDurationTicks < POWER_ATTACK_HOLD_TICKS) {
                        // Basic attack ↴
                        state.isNextAttackPowerAttack = false;
                        ClientUtils.invokeStartAttack();
                        state.resetCharge();
                    } else {
                        cancelCharge(ClientUtils.getClientPlayer());
                    }
                }
            }
        }
    }

    /**
     * Cancels an active power attack charge and clears its associated animations and visual envelopments.
     */
    @OnlyIn(Dist.CLIENT)
    public static void cancelCharge(Player player) {
        if (player == null) return;
        ClientCombatState state = getState(player);
        if (state.isPowerAttackCharging || state.pressStartTick != -1) {
            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
            EnvelopmentManager.clearAllEnvelopments(player);
            state.resetCharge();
        }
    }

    /**
     * Handles block click interactions for players holding combat items or grappling.
     *
     * @param player The local player interacting with a block.
     * @return True if the block interaction should be canceled, false otherwise.
     */
    @OnlyIn(Dist.CLIENT)
    public static boolean handleLeftClickBlock(Player player) {
        if (player == null) return false;

        if (PlayerHelper.isGrappling(player) && ItemHelper.isHoldingCombatItem(player)) {
            return true;
        }

        ClientCombatState state = getState(player);
        if (state.currentMoveId != null || state.attackSlowdownTicks > 0) {
            Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
            BladeTracker.forceStopAttack();
            state.currentMoveId = null;
            state.attackSlowdownTicks = 0;
        }
        return false;
    }

    /**
     * Executes a charged power attack step for the local player.
     */
    @OnlyIn(Dist.CLIENT)
    public static void powerAttackBehavior() {
        Player player = ClientUtils.getClientPlayer();
        if (player == null) return;
        ClientCombatState state = getState(player);

        // Always cancel charging pose immediately upon entering power attack execution
        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
        Animator.cancelAnimation(player, PlayerAnimator.PARKOUR_LAYER);

        // Reset parkour vault timer if active so in-air power attacks can execute immediately
        if (state.vaultAnimStartTick != -1) {
            state.vaultAnimStartTick = -1;
        }

        if (!player.onGround() && CombatHelper.isPerformingParkour(player)) {
            CombatParkourManager.interruptAerialParkour(player);
        } else if (CombatHelper.isPerformingParkour(player)) {
            queueAttack(player, true);
            return;
        }
        state.pendingTarget = Minecraft.getInstance().hitResult;

        boolean hasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
        if (state.currentMoveId != null && !hasEnded) {
            queueAttack(player, true);
            return;
        }

        var mainOverride = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
        
        float finalMultiplier = 2.0f;

        int comboIndex = PlayerHelper.getComboIndex(player);
        int maxComboLength = 1;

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
                    final int weaponLevel = Math.max(1, BondingManager.getWeaponLevel(player.getMainHandItem()));
                    
                    List<WeaponComboStep> validSteps = attackList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();

                    if (!validSteps.isEmpty()) {
                        maxComboLength = validSteps.size();
                        WeaponComboStep baseStep = validSteps.get(comboIndex % validSteps.size());
                        if (baseStep != null && baseStep.onPowerAttack != null && weaponLevel >= (baseStep.onPowerAttack.requiredLevel != null ? baseStep.onPowerAttack.requiredLevel : 0)) {
                            powerStep = baseStep.onPowerAttack;
                        } else {
                            state.isNextAttackPowerAttack = false;
                            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                            ClientUtils.invokeStartAttack();
                            state.resetCharge();
                            return;
                        }
                    } else {
                        state.isNextAttackPowerAttack = false;
                        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                        ClientUtils.invokeStartAttack();
                        state.resetCharge();
                        return;
                    }
                }
            }
        }

        if (powerStep != null) {
            ResourceCostSpec powerCostSpec = powerStep.resolveEffectiveCostSpec();
            float cost = (float) powerCostSpec.extractEnergyCost();
            if (!CombatResourceHelper.canAffordCostSpec(player, powerCostSpec)) {
                Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                state.resetCharge();
                return;
            }

            MoveDefinition move = powerStep.moveId != null ? MoveDefinitionLoader.getMove(powerStep.moveId) : null;
            WeaponTrailOverride trailOverride = powerStep.weaponVfx != null ? powerStep.weaponVfx : (move != null ? move.weaponVfx : null);
            BladeTracker.cacheAttackVisuals(powerStep.usedHand != null && powerStep.usedHand.equals(UsedHand.BOTH), trailOverride);
            finalMultiplier = powerStep.damageMultiplier != null ? powerStep.damageMultiplier : 2.0f;

            // Cache impulse values — they will be applied on attack window start
            state.pendingDashImpulse = powerStep.dashImpulseStrength;
            state.pendingJumpImpulse = powerStep.jumpImpulseStrength;
            state.pendingImpulseRequiresForward = true;

            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

            PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack(cost));

            String powerAnim = powerStep.moveId;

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
                        // TODO: also fetch attributes from both hands
                    }
                }
            }

            if (NeoForge.EVENT_BUS.post(new HnSWeaponPowerAttackEvent(player, attackItem)).isCanceled()) {
                if (state.grappledEntity != null) state.grapplePowerAttackCount--;
                PlayerHelper.setComboIndex(player, comboIndex);
                Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                state.resetCharge();
                return;
            }
            CombatResourceHelper.consumeCostSpec(player, powerCostSpec, false, false);

            int next = comboIndex + 1;
            if (next >= maxComboLength) {
                next = 0;
            }
            PlayerHelper.setComboIndex(player, next);
            if (state.grappledEntity != null) {
                state.grapplePowerAttackCount++;
            }
            state.powerComboOffset = 0;
            state.currentLastAttackComboTicker = 0;

            PlayerHelper.setLastHandLeft(player, useLeft);
            PlayerHelper.setLastStep(player, powerStep);
            PlayerHelper.setLastAttackItem(player, attackItem);

            float finalAnimSpeed = calculateClampedSpeed(player, powerStep, move, false, false);

            String animToPlay = (move != null && move.animation != null) ? move.animation : powerAnim;
            AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);
            initializeRootMotion(player, state, animToPlay, powerStep, move);

            List<SoundLayer> releaseSounds = null;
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
                releaseSounds = CombatSoundHelper.getFallbackSwingSounds(player, attackItem, move, powerAnim);
            }

            state.pendingAttackSounds.clear();
            state.pendingAttackSounds.addAll(releaseSounds);

            state.currentMoveId = powerAnim;
            state.currentPowerAttackMultiplier = finalMultiplier;
            state.currentAttackAnimSpeed = finalAnimSpeed;
            state.currentAttackMovespeedReduction = powerStep.attackMovespeedReduction != null ? powerStep.attackMovespeedReduction : WeaponComboStep.MovespeedReductionData.defaultReduction();
            
            state.firedInstructions.clear();
            handleAttackLogic(player, powerStep, move, finalAnimSpeed, state, false);
        }
    }



    /**
     * Executes the next combo attack step (basic, ultimate, jump, bash, mounted, or grapple) for the local player.
     */
    @OnlyIn(Dist.CLIENT)
    public static void comboBehavior() {
        Player player = ClientUtils.getClientPlayer();
        if (player == null) return;
        ClientCombatState state = getState(player);

        // Cancel any lingering charge pose on the action layer
        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        if (!player.onGround() && CombatHelper.isPerformingParkour(player)) {
            CombatParkourManager.interruptAerialParkour(player);
        } else if (CombatHelper.isPerformingParkour(player)) {
            queueAttack(player, false);
            return;
        }
        state.pendingTarget = Minecraft.getInstance().hitResult;

        var mainOverride = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
        var offOverride = ItemHelper.resolveScriptStats(player.getOffhandItem(), player);

        boolean isGrappling = state.grappledEntity != null;
        boolean isMounted = PlayerHelper.isMounted(player);
        boolean isUltimate = AbilityManager.isUltimateActive(player);
        boolean isGuarding = PlayerHelper.isGuarding(player);
        boolean isJumping = state.hasJumpedFromGround && !player.onGround() && !PlayerHelper.isFlying(player) && !player.isInWater() && !player.onClimbable() && !player.isPassenger();

        Map<String, Object> attackInputParams = buildAttackInputParams(
                player, mainOverride, offOverride, isGrappling, isMounted, isGuarding, isJumping
        );
        if (CombatEventDispatcher.dispatchAttackInput(player, player.getMainHandItem(), player.getOffhandItem(), attackInputParams)) {
            return;
        }

        if (isGrappling) {
            return;
        }

        String eventKey = "hackersandslashers:hns_weapon_attack_event";
        boolean isBash = false;
        if (isGuarding) {
            eventKey = "hackersandslashers:hns_weapon_bash_event";
            isBash = true;
            if (getBashCooldownPercent(player) < 100.0) {
                return;
            }
        } else if (isMounted) {
            eventKey = "hackersandslashers:hns_weapon_mounted_attack_event";
        }

        MovesetActionData mainRawAction = (mainOverride != null && mainOverride.moveset != null) ? mainOverride.moveset.actions.get(eventKey) : null;
        boolean mainHasEvent = mainRawAction != null && mainRawAction.hasAnySteps();
        MovesetActionData mainAction = mainHasEvent ? mainRawAction : null;
        if (mainAction == null && mainOverride != null && mainOverride.moveset != null) {
            mainAction = mainOverride.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        }
        
        MovesetActionData offRawAction = (offOverride != null && offOverride.moveset != null) ? offOverride.moveset.actions.get(eventKey) : null;
        boolean offHasEvent = offRawAction != null && offRawAction.hasAnySteps();
        MovesetActionData offAction = offHasEvent ? offRawAction : null;
        if (offAction == null && offOverride != null && offOverride.moveset != null) {
            offAction = offOverride.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        }

        boolean hasMain = mainAction != null && mainAction.hasAnySteps();
        boolean hasOff = offAction != null && offAction.hasAnySteps();
        boolean isOffhandMultiHanded = offOverride != null && offOverride.handedness == WeaponHandedness.MULTI_HANDED;
        boolean isMainhandMultiHanded = mainOverride != null && mainOverride.handedness == WeaponHandedness.MULTI_HANDED;

        // If the offhand natively supports the current special event (like bash_event) but the main hand does not, prioritize offhand.
        boolean forceOffhand = !eventKey.equals("hackersandslashers:hns_weapon_attack_event") && offHasEvent && !mainHasEvent;

        if (!hasMain && (!isMounted && !isOffhandMultiHanded && !isMainhandMultiHanded || !hasOff) && !forceOffhand) return;

        state.isJumpAttack = false;

        boolean sameStyle = hasOff && mainOverride != null && mainOverride.weaponStyle != null && mainOverride.weaponStyle == offOverride.weaponStyle;
        boolean hasSpecialDualCombo = sameStyle && mainAction != null && !mainAction.dualHanded.isEmpty();

        List<WeaponComboStep> comboList;
        boolean offHandOnly = false;

        if (forceOffhand || (!hasMain && (isMounted || isOffhandMultiHanded || isMainhandMultiHanded) && hasOff)) {
            comboList = !offAction.oneHanded.isEmpty() ? offAction.oneHanded : offAction.dualHanded;
            offHandOnly = true;
        } else if (hasSpecialDualCombo) {
            comboList = mainAction.dualHanded;
        } else {
            comboList = (mainAction != null && !mainAction.oneHanded.isEmpty()) ? mainAction.oneHanded : (mainAction != null ? mainAction.dualHanded : List.of());
        }

        int comboIndex = PlayerHelper.getComboIndex(player);
        final int weaponLevel = Math.max(1, BondingManager.getWeaponLevel(offHandOnly ? player.getOffhandItem() : player.getMainHandItem()));

        List<WeaponComboStep> validSteps = comboList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();
        if (validSteps.isEmpty()) return;

        WeaponComboStep step = validSteps.get(comboIndex % validSteps.size()).copyShallow();
        int maxComboLength = validSteps.size();

        ResourceCostSpec stepCostSpec = step.resolveEffectiveCostSpec();
        if (!CombatResourceHelper.canAffordCostSpec(player, stepCostSpec)) {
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
                    // TODO: Retrieve attributes from both hands
                }
            }
        }

        boolean isTimedRedirectedUltimate = isUltimate && FightStyleManager.hasRedirectedStyle(player);
        boolean isBasicAttack = !isMounted && !isGrappling && (!isUltimate || isTimedRedirectedUltimate) && !state.isJumpAttack && !isBash;

        float rawSpeed;
        if (isBasicAttack) {
            rawSpeed = ItemHelper.getAttackSpeed(attackItem, player);
        } else {
            rawSpeed = ItemHelper.getBaseWeaponAttackSpeed(attackItem, player);
        }
        float hasteFactor = (isBasicAttack && step.haste != null) ? step.haste : 1.0f;
        float effectiveSpeed = rawSpeed * hasteFactor;

        long now = System.currentTimeMillis();
        long minCooldownMs = (long) (1000.0f / Math.max(1.0f, effectiveSpeed));

        if (now - state.lastAttackClickMs < minCooldownMs) {
            return;
        }

        boolean hasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
        if (state.currentMoveId != null && !hasEnded) {
            if (isBasicAttack && effectiveSpeed >= FLURRY_SPEED_THRESHOLD) {
                state.lastAttackClickMs = now;
                int ghostIdx = state.flurryClickCount++;

                int nextIndex = (comboIndex + 1) % maxComboLength;
                PlayerHelper.setComboIndex(player, nextIndex);
                WeaponComboStep cloneStep = validSteps.get(nextIndex);

                boolean cloneUseLeft = useLeft;
                ItemStack cloneAttackItem = attackItem;
                if (cloneStep.usedHand != null) {
                    switch (cloneStep.usedHand) {
                        case LEFT -> {
                            cloneUseLeft = true;
                            cloneAttackItem = hasOff ? player.getOffhandItem() : player.getMainHandItem();
                        }
                        case RIGHT -> {
                            cloneUseLeft = false;
                            cloneAttackItem = player.getMainHandItem();
                        }
                        case BOTH -> {
                            cloneUseLeft = (ghostIdx % 2 != 0);
                            cloneAttackItem = cloneUseLeft ? (hasOff ? player.getOffhandItem() : player.getMainHandItem()) : player.getMainHandItem();
                        }
                    }
                } else if (maxComboLength > 1) {
                    cloneUseLeft = (ghostIdx % 2 != 0) && hasOff;
                    if (cloneUseLeft) {
                        cloneAttackItem = player.getOffhandItem();
                    }
                }

                ResourceCostSpec cloneCostSpec = cloneStep.resolveEffectiveCostSpec();
                if (!cloneCostSpec.isEmpty()) {
                    CombatResourceHelper.consumeCostSpec(player, cloneCostSpec, false, false);
                }

                AfterimageManager.spawnFlurryClickGhost(player, ghostIdx, cloneStep, cloneAttackItem, cloneUseLeft, effectiveSpeed);

                // Dispatch attack impact for this flurry clone if an entity is within crosshair reach
                Entity target = Minecraft.getInstance().crosshairPickEntity;
                HitResult hit = Minecraft.getInstance().hitResult;
                Vec3 hitPos = null;
                if (target != null) {
                    hitPos = (hit != null && hit.getType() == HitResult.Type.ENTITY) ? hit.getLocation() : target.position().add(0, target.getBbHeight() * 0.5, 0);
                } else if (hit != null && hit.getType() == HitResult.Type.ENTITY) {
                    target = ((EntityHitResult) hit).getEntity();
                    hitPos = hit.getLocation();
                }

                if (target instanceof LivingEntity living && living.isAlive() && hitPos != null) {
                    float maxRange = (float) player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
                    if (cloneStep != null && cloneStep.mobAttackRange != null) {
                        maxRange = cloneStep.mobAttackRange;
                    }
                    double distanceToHit = player.getEyePosition().distanceTo(hitPos);
                    if (distanceToHit <= maxRange + 1.2) {
                        MoveDefinition cloneMove = (cloneStep != null && cloneStep.moveId != null) ? MoveDefinitionLoader.INSTANCE.getMove(cloneStep.moveId) : null;
                        HitType cloneHitType = (cloneStep != null && cloneStep.hitType != null) ? cloneStep.hitType : (cloneMove != null && cloneMove.hitType != null ? cloneMove.hitType : HitType.SLASH);
                        PacketDistributor.sendToServer(new C2S_PacketPerformAttack(
                            target.getId(), false, 1.0f,
                            true, hitPos.x, hitPos.y, hitPos.z, cloneHitType, 0, 0, 0, null, false, cloneUseLeft
                        ));
                    }
                }

                return;
            } else {
                queueAttack(player, false);
                return;
            }
        }

        boolean hasMoveCritCandidate = step.moveCritId != null;
        String resolvedMoveId = step.moveId;
        if (hasMoveCritCandidate) {
            double range = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            WeaponStatsData stats = ItemHelper.getOrCalculateWeaponStats(attackItem, player);
            double attackRange = range * (stats != null ? stats.rangeMultiplier() : 1.0);

            AABB sweepBox = player.getBoundingBox().inflate(attackRange);
            List<LivingEntity> nearbyEntities = player.level().getEntitiesOfClass(LivingEntity.class, sweepBox, e -> e != player && e.isAlive() && !e.isSpectator());

            for (LivingEntity livingTarget : nearbyEntities) {
                if (player.hasLineOfSight(livingTarget) && StealthHelper.isOnFov(player, livingTarget, 180)) {
                    if (livingTarget.hasEffect(ModMobEffects.STAGGER)
                            || HnsEntityHelper.isUnaware(livingTarget, player)
                            || Boolean.TRUE.equals(step.isCrit)) {
                        resolvedMoveId = step.moveCritId;

                        // Consume Stagger effect locally to prevent infinite client-side crit loops
                        if (livingTarget.level().isClientSide && livingTarget.hasEffect(ModMobEffects.STAGGER)) {
                            livingTarget.removeEffect(ModMobEffects.STAGGER);
                        }
                        break;
                    }
                }
            }
        }

        MoveDefinition move = MoveDefinitionLoader.getMove(resolvedMoveId);
        String animToPlay = (move != null && move.animation != null) ? move.animation : resolvedMoveId;
        if (!hasRegisteredAnimation(animToPlay)) {
            HackersAndSlashers.LOGGER.warn("Skipping attack step '{}': animation '{}' does not exist", resolvedMoveId, animToPlay);
            return;
        }

        state.lastAttackClickMs = now;
        state.flurryClickCount = 0;

        HnSWeaponEvent attackEvent = isUltimate
                ? new HnSWeaponUltimateAttackEvent(player, attackItem)
                : new HnSWeaponAttackEvent(player, attackItem);

        if (NeoForge.EVENT_BUS.post(attackEvent).isCanceled()) {
            return;
        }

        if (!stepCostSpec.isEmpty()) {
            CombatResourceHelper.consumeCostSpec(player, stepCostSpec, false, false);
            float legacyEnergy = step.energyCost != null ? step.energyCost : 0.0f;
            if (legacyEnergy > 0.0f && player.level().isClientSide()) {
                PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack(legacyEnergy));
            }
        }

        WeaponComboStep prevStepScope = DamageModificationHelper.pushComboStepScope(step);
        try {
            ActionExecutor.executeEvent(player, null, step, "onAttackStart");
        } finally {
            DamageModificationHelper.popComboStepScope(prevStepScope);
        }

        if (Boolean.TRUE.equals(step.isCrit) && step.moveCritId != null) {
            resolvedMoveId = step.moveCritId;
            MoveDefinition critMove = MoveDefinitionLoader.getMove(resolvedMoveId);
            String critAnim = (critMove != null && critMove.animation != null) ? critMove.animation : resolvedMoveId;
            if (hasRegisteredAnimation(critAnim)) {
                move = critMove;
                animToPlay = critAnim;
            }
        }

        PlayerHelper.setLastHandLeft(player, useLeft);
        PlayerHelper.setLastStep(player, step);
        PlayerHelper.setLastAttackItem(player, attackItem);

        // Cache impulse values — they will be applied on attack window start
        state.pendingDashImpulse = step.dashImpulseStrength;
        state.pendingJumpImpulse = step.jumpImpulseStrength;
        state.pendingImpulseRequiresForward = true;

        WeaponTrailOverride trailOverride = step.weaponVfx != null ? step.weaponVfx : (move != null ? move.weaponVfx : null);
        BladeTracker.cacheAttackVisuals(step.usedHand != null && step.usedHand.equals(UsedHand.BOTH), trailOverride);
        float finalAnimSpeed = calculateClampedSpeed(player, step, move, isBash, isBasicAttack);

        int next = comboIndex + 1;
        if (next >= maxComboLength) {
            next = 0;
        }

        if (isUltimate) {
            boolean isLast = (next == 0);
            PacketDistributor.sendToServer(new C2S_PacketConsumeUltimateAttack(maxComboLength, isLast));
        }

        PlayerHelper.setComboIndex(player, next);
        state.currentLastAttackComboTicker = 0;

        List<SoundLayer> soundsToPlay = null;
        if (move != null && move.sounds != null && move.sounds.containsKey("swing") && !move.sounds.get("swing").isEmpty()) {
            soundsToPlay = move.sounds.get("swing");
        } else if (step.sounds != null && step.sounds.containsKey("swing") && !step.sounds.get("swing").isEmpty()) {
            soundsToPlay = step.sounds.get("swing");
        }

        if (soundsToPlay == null || soundsToPlay.isEmpty()) {
            soundsToPlay = CombatSoundHelper.getFallbackSwingSounds(player, attackItem, move, resolvedMoveId);
        }

        AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);
        initializeRootMotion(player, state, animToPlay, step, move);

        state.pendingAttackSounds.clear();
        state.pendingAttackSounds.addAll(soundsToPlay);
        float basePitch = Math.clamp(step.haste != null ? step.haste : 1.0f, 0.9F, 3F) + (player.getRandom().nextFloat() - 0.5F) * 0.2F;

        state.currentMoveId = resolvedMoveId;
        state.currentAttackAnimSpeed = finalAnimSpeed;
        state.currentPowerAttackMultiplier = 0.0f;
        state.currentAttackMovespeedReduction = step.attackMovespeedReduction != null ? step.attackMovespeedReduction : WeaponComboStep.MovespeedReductionData.defaultReduction();
        
        state.firedInstructions.clear();
        state.powerComboOffset = 0;
        handleAttackLogic(player, step, move, finalAnimSpeed, state, isBasicAttack);
    }

    /**
     * Ticks client-side combat state, root motion trajectory, timeline events, and attack recovery resets.
     */
    public static void handleComboReset(ClientTickEvent.Post event) {
        Player player = ClientUtils.getClientPlayer();

        if (player != null) {
            ClientCombatState state = getState(player);

            if (ClientUtils.hasScreen()) {
                if (state.isPowerAttackCharging || state.pressStartTick != -1) {
                    cancelCharge(player);
                }
            }

            if (player.onGround() && player.getDeltaMovement().y <= 0.0) {
                state.hasJumpedFromGround = false;
            } else if (!player.onGround() && !PlayerHelper.isFlying(player) && !player.isPassenger()) {
                if (Minecraft.getInstance().options.keyJump.isDown() || player.getDeltaMovement().y > 0.05) {
                    state.hasJumpedFromGround = true;
                }
            }
            
            boolean mainHandSwapped = !ItemStack.isSameItem(player.getMainHandItem(), state.lastMainHandItem);
            boolean offHandSwapped = !ItemStack.isSameItem(player.getOffhandItem(), state.lastOffHandItem);

            if (mainHandSwapped || offHandSwapped) {
                if (state.currentMoveId != null || state.attackSlowdownTicks > 0 || state.isPowerAttackCharging || state.pressStartTick != -1) {
                    state.isJumpAttack = false;
                    clearRootMotion(player, state);
                    Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
                    Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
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

            if (state.bufferDebounceTicks > 0) {
                state.bufferDebounceTicks--;
            }

            if (state.proceduralDashLegTicks > 0) {
                state.proceduralDashLegTicks--;
            }

            if (state.queuedAttackTicks > 0) {
                state.queuedAttackTicks--;
                boolean canTriggerFromRoll = state.isRolling && state.rollStartTick != -1 && (player.tickCount - state.rollStartTick >= 7);
                if (canTriggerFromRoll || (!CombatHelper.isPerformingParkour(player) && (state.currentMoveId == null || CombatHelper.isInAttackRecovery(player)))) {
                    executeBufferedAttack(player, state);
                }
            }

            boolean hitStopActive = HitStopManager.isActive();

            if (state.currentMoveId != null) {
                PlayerHelper.alignPlayerAxis(player);
            }

            if (state.currentMoveId != null && !hitStopActive) {
                boolean wasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                float prevTimeSec = state.prevRootMotionTimeSeconds;
                state.currentAnimationTimeSeconds += (0.05f * state.currentAttackAnimSpeed);
                float currTimeSec = state.currentAnimationTimeSeconds;
                
                if (state.currentRootMotionAnim != null) {
                    var rmTimeline = AnimationTimelineCache.getRootMotionTimeline(state.currentRootMotionAnim);
                    if (!rmTimeline.isEmpty()) {
                        float motionStartTime = RootMotionHelper.getMotionStartTime(rmTimeline);
                        if (!state.hasRootMotionLockedYaw) {
                            state.rootMotionStartYaw = player.getYRot();
                            state.rootMotionStartPitch = player.getXRot();
                            if (currTimeSec >= motionStartTime) {
                                state.hasRootMotionLockedYaw = true;
                            }
                        }

                        RootMotionHelper.VerticalJumpMetadata jumpMeta = RootMotionHelper.analyzeVerticalJump(rmTimeline);
                        boolean hasVerticalJump = jumpMeta.hasVerticalJump();
                        float apexTime = jumpMeta.apexTime();
                        float lastKeyTime = rmTimeline.lastKey();
                        boolean reachedEnd = prevTimeSec >= lastKeyTime;
                        boolean landedEarly = hasVerticalJump && currTimeSec > apexTime && (player.onGround() || player.verticalCollisionBelow);

                        if (reachedEnd || landedEarly) {
                            clearRootMotion(player, state);
                        } else {
                            float sampleTimeSec = Math.min(currTimeSec, lastKeyTime);
                            float prevYawOffset = RootMotionHelper.sampleRootYaw(rmTimeline, prevTimeSec);
                            float currYawOffset = RootMotionHelper.sampleRootYaw(rmTimeline, sampleTimeSec);
                            float yawDelta = currYawOffset - prevYawOffset;
                            if (Math.abs(yawDelta) > 0.001f) {
                                player.setYRot(player.getYRot() + yawDelta);
                                player.setYBodyRot(player.getYRot());
                                player.setYHeadRot(player.getYRot());
                            }

                            if (state.hasRootMotionLockedYaw) {
                                HitType hitType = state.rootMotionHitType != null ? state.rootMotionHitType : HitType.SLASH;
                                boolean followPitch = hitType.followsCameraPitch();
                                Vec3 worldDelta = RootMotionHelper.computeWorldDelta(
                                        rmTimeline,
                                        prevTimeSec,
                                        sampleTimeSec,
                                        state.rootMotionStartYaw,
                                        state.rootMotionStartPitch,
                                        followPitch
                                );
                                Vec3 currLocal = RootMotionHelper.sampleLocalTranslation(rmTimeline, sampleTimeSec);

                                double requiredVelY = player.getDeltaMovement().y;
                                boolean activeVertical = false;

                                if (hitType.usesGroundedJumpPhysics() && hasVerticalJump) {
                                    if (state.rootMotionStartedGrounded) {
                                        activeVertical = true;
                                        double targetOffset = currLocal.y - jumpMeta.originY();
                                        requiredVelY = targetOffset - state.rootMotionAppliedVerticalOffset;
                                        state.rootMotionAppliedVerticalOffset = targetOffset;
                                    } else if (sampleTimeSec <= apexTime) {
                                        double animApex = jumpMeta.animApexHeight();
                                        if (state.rootMotionInitialVelY > 0.02 && state.rootMotionInitialGroundDist < animApex) {
                                            activeVertical = true;
                                            double remainingClimb = animApex - state.rootMotionInitialGroundDist;
                                            double climbProgress = RootMotionHelper.computeClimbProgress(rmTimeline, sampleTimeSec, jumpMeta);
                                            double targetOffset = climbProgress * remainingClimb;
                                            requiredVelY = targetOffset - state.rootMotionAppliedVerticalOffset;
                                            state.rootMotionAppliedVerticalOffset = targetOffset;
                                        }
                                    } else {
                                        if (!state.rootMotionDescentAnchored) {
                                            state.rootMotionDescentAnchored = true;
                                            double distAtApex = CombatHelper.getDistanceToGround(player, RootMotionHelper.MAX_GROUND_SCAN);
                                            boolean hasGroundBelow = distAtApex < RootMotionHelper.MAX_GROUND_SCAN - 0.1;
                                            state.rootMotionDescentDrop = hasGroundBelow
                                                    ? Math.min(distAtApex, RootMotionHelper.MAX_GROUND_SNAP_DROP)
                                                    : Math.max(jumpMeta.animApexHeight(), 1.0);
                                            state.rootMotionDescentBaseOffset = state.rootMotionAppliedVerticalOffset;
                                        }
                                        activeVertical = true;
                                        double descentProgress = RootMotionHelper.computeDescentProgress(rmTimeline, sampleTimeSec, jumpMeta);
                                        double targetOffset = state.rootMotionDescentBaseOffset - descentProgress * state.rootMotionDescentDrop;
                                        requiredVelY = targetOffset - state.rootMotionAppliedVerticalOffset;
                                        state.rootMotionAppliedVerticalOffset = targetOffset;
                                    }
                                } else {
                                    activeVertical = hasVerticalJump
                                            || Math.abs(currLocal.y - jumpMeta.originY()) > 0.05
                                            || (followPitch && Math.abs(worldDelta.y) > 1.0E-4);
                                    if (activeVertical) {
                                        requiredVelY = worldDelta.y;
                                    }
                                }

                                player.setDeltaMovement(worldDelta.x, requiredVelY, worldDelta.z);
                                player.hasImpulse = true;
                                if (activeVertical) {
                                    player.fallDistance = 0f;
                                    player.setNoGravity(true);
                                } else {
                                    player.setNoGravity(false);
                                }
                            }
                            state.prevRootMotionTimeSeconds = sampleTimeSec;
                        }
                    } else {
                        clearRootMotion(player, state);
                    }
                }
                
                MoveDefinition move = MoveDefinitionLoader.getMove(state.currentMoveId);
                if (move != null) {
                    boolean hasOverride = move.attackWindowStart != null && move.attackWindowEnd != null;
                    if (hasOverride) {
                        if (state.currentAnimationTimeSeconds >= move.attackWindowStart && !state.firedInstructions.contains("attack_window_start")) {
                            state.firedInstructions.add("attack_window_start");
                            state.attackWindowStartTick = player.tickCount;
                            onAttackWindowStart(player);
                        }
                        if (state.currentAnimationTimeSeconds >= move.attackWindowEnd && !state.firedInstructions.contains("attack_window_end")) {
                            if (state.attackWindowStartTick != -1 && player.tickCount > state.attackWindowStartTick) {
                                state.firedInstructions.add("attack_window_end");
                                onAttackWindowEnd(player);
                            }
                        }
                    } else if (move.animation != null) {
                        String animId = move.animation.replace("hackersandslashers:", "");
                        var timeline = AnimationTimelineCache.getTimeline(animId);
                        var rmTimeline = AnimationTimelineCache.getRootMotionTimeline(animId);
                        float fallbackStart = !rmTimeline.isEmpty()
                                ? Math.max(0.05f, RootMotionHelper.getMotionStartTime(rmTimeline))
                                : 0.05f;
                        float fallbackEnd = !rmTimeline.isEmpty()
                                ? Math.max(fallbackStart + 0.1f, RootMotionHelper.getMotionEndTime(rmTimeline, AnimationTimelineCache.getAnimationLength(animId)))
                                : 0.15f;
                        
                        boolean hasStart = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_start"));
                        if (!hasStart && !state.firedInstructions.contains("attack_window_start") && state.currentAnimationTimeSeconds >= fallbackStart) {
                            state.firedInstructions.add("attack_window_start");
                            state.attackWindowStartTick = player.tickCount;
                            onAttackWindowStart(player);
                        }
                        boolean hasEnd = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_end"));
                        if (!hasEnd && !state.firedInstructions.contains("attack_window_end") && state.currentAnimationTimeSeconds >= fallbackEnd) {
                            if (state.attackWindowStartTick != -1 && player.tickCount > state.attackWindowStartTick) {
                                state.firedInstructions.add("attack_window_end");
                                onAttackWindowEnd(player);
                            }
                        }
                        
                        if (timeline != null) {
                            for (var entry : timeline.entrySet()) {
                                if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                    if (entry.getValue().startsWith("attack_window_end")) {
                                        if (state.attackWindowStartTick != -1 && player.tickCount > state.attackWindowStartTick) {
                                            state.firedInstructions.add(entry.getValue());
                                            onAttackWindowEnd(player);
                                        }
                                    } else {
                                        state.firedInstructions.add(entry.getValue());
                                        if (entry.getValue().startsWith("attack_window_start")) {
                                            state.attackWindowStartTick = player.tickCount;
                                            onAttackWindowStart(player);
                                        } else if (entry.getValue().startsWith("item_dettach")) {
                                            BladeTracker.isDetached = true;
                                        } else if (entry.getValue().startsWith("item_attach")) {
                                            BladeTracker.isDetached = false;
                                        } else if (entry.getValue().contains(":")) {
                                            PacketDistributor.sendToServer(new C2S_PacketPlayAnimationSound(entry.getValue()));
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    String animId = state.currentMoveId.replace("hackersandslashers:", "");
                    var timeline = AnimationTimelineCache.getTimeline(animId);
                    var rmTimeline = AnimationTimelineCache.getRootMotionTimeline(animId);
                    float fallbackStart = !rmTimeline.isEmpty()
                            ? Math.max(0.05f, RootMotionHelper.getMotionStartTime(rmTimeline))
                            : 0.05f;
                    float fallbackEnd = !rmTimeline.isEmpty()
                            ? Math.max(fallbackStart + 0.1f, RootMotionHelper.getMotionEndTime(rmTimeline, AnimationTimelineCache.getAnimationLength(animId)))
                            : 0.15f;
                    
                    boolean hasStart = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_start"));
                    if (!hasStart && !state.firedInstructions.contains("attack_window_start") && state.currentAnimationTimeSeconds >= fallbackStart) {
                        state.firedInstructions.add("attack_window_start");
                        state.attackWindowStartTick = player.tickCount;
                        onAttackWindowStart(player);
                    }
                    boolean hasEnd = timeline != null && timeline.values().stream().anyMatch(s -> s.startsWith("attack_window_end"));
                    if (!hasEnd && !state.firedInstructions.contains("attack_window_end") && state.currentAnimationTimeSeconds >= fallbackEnd) {
                        if (state.attackWindowStartTick != -1 && player.tickCount > state.attackWindowStartTick) {
                            state.firedInstructions.add("attack_window_end");
                            onAttackWindowEnd(player);
                        }
                    }
                    
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if (state.currentAnimationTimeSeconds >= entry.getKey() && !state.firedInstructions.contains(entry.getValue())) {
                                if (entry.getValue().startsWith("attack_window_end")) {
                                    if (state.attackWindowStartTick != -1 && player.tickCount > state.attackWindowStartTick) {
                                        state.firedInstructions.add(entry.getValue());
                                        onAttackWindowEnd(player);
                                    }
                                } else {
                                    state.firedInstructions.add(entry.getValue());
                                    if (entry.getValue().startsWith("attack_window_start")) {
                                        state.attackWindowStartTick = player.tickCount;
                                        onAttackWindowStart(player);
                                    } else if (entry.getValue().startsWith("item_dettach")) {
                                        BladeTracker.isDetached = true;
                                    } else if (entry.getValue().startsWith("item_attach")) {
                                        BladeTracker.isDetached = false;
                                    } else if (entry.getValue().contains(":")) {
                                        PacketDistributor.sendToServer(new C2S_PacketPlayAnimationSound(entry.getValue()));
                                    }
                                }
                            }
                        }
                    }
                }
                
                boolean isEndedNow = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                if (!wasEnded && isEndedNow) {
                    TemporaryAttributeManager.consumeAttackCharge(player);
                    PacketDistributor.sendToServer(new C2S_PacketConsumeAttackCharge());

                    if (state.autoAttacksRemaining > 0) {
                        state.autoAttacksRemaining--;
                        state.clearAttackQueue();
                        state.bufferDebounceTicks = 0;
                        ClientUtils.invokeStartAttack();
                    } else if (state.queuedAttackTicks > 0) {
                        executeBufferedAttack(player, state);
                    }
                }

                String baseAnimId = state.currentMoveId != null ? state.currentMoveId.replace("hackersandslashers:", "") : "";
                if (move != null && move.animation != null) {
                    baseAnimId = move.animation.replace("hackersandslashers:", "");
                }
                float animLength = AnimationTimelineCache.getAnimationLength(baseAnimId);
                if (state.currentAnimationTimeSeconds > animLength + 0.1f && BladeTracker.isEffectivelyAttacking()) {
                    BladeTracker.forceStopAttack();
                }
            }

            // --- MOVESPEED LERP STUFF ---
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

            // --- IMPULSE BRAKING & TARGET COLLISION ---
            if (state.activeImpulseBrakeOnHit) {
                var nearby = player.level().getEntitiesOfClass(
                    LivingEntity.class,
                    player.getBoundingBox().inflate(0.2),
                    e -> e != player && e.isAlive() && !e.isAlliedTo(player) && !e.isSpectator()
                );
                if (!nearby.isEmpty()) {
                    state.activeImpulseBrakeOnHit = false;
                    ClientMovementHelper.triggerImpulseBraking(player, state);
                }
            }

            if (state.impulseBrakingTicks > 0) {
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(vel.x * 0.4, vel.y, vel.z * 0.4);
                player.hasImpulse = true;
                state.impulseBrakingTicks--;
            }

            if (state.attackSlowdownTicks > 0 && !hitStopActive) {
                state.attackSlowdownTicks--;

                if (state.attackSlowdownTicks == 0) {
                    CameraEffects.onAttackEnd();

                    var layer = ClientUtils.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

                    if (layer instanceof HnSPlayerAttackController animCtrl && state.currentRootMotionAnim == null) {
                        animCtrl.speedModifier.setDynamicSpeed(0.8f);
                    }
                    
                    if (state.isPowerAttackCharging) {
                        var override = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
                        String animId = resolveChargeAnimation(player, override, false);
                        if (animId != null) {
                            boolean useLeft = false;
                            if (override != null && override.moveset != null) {
                                var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                                if (attackAction != null) {
                                    int comboIndex = PlayerHelper.getComboIndex(player);
                                    boolean isSameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                                    List<WeaponComboStep> attackList = isSameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                                    if (!attackList.isEmpty()) {
                                        WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                                        if (currentStep != null && currentStep.onPowerAttack != null) {
                                            useLeft = currentStep.onPowerAttack.usedHand == UsedHand.LEFT;
                                        }
                                    }
                                }
                            }
                            Animator.playPowerAttackChargeAnimation(player, animId, useLeft);
                        }
                    }
                }
            }

            if (state.currentMoveId != null && !state.isPowerAttackCharging) {
                boolean isMoving = PlayerHelper.isWalkingOrRunning(player);

                MoveDefinition moveDef = MoveDefinitionLoader.getMove(state.currentMoveId);
                boolean canCancel = true;
                if (moveDef != null && moveDef.attackWindowStart != null && moveDef.attackWindowEnd != null) {
                    canCancel = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
                }

                String baseAnimId = state.currentMoveId.replace("hackersandslashers:", "");
                if (moveDef != null && moveDef.animation != null) {
                    baseAnimId = moveDef.animation.replace("hackersandslashers:", "");
                }
                float animLength = AnimationTimelineCache.getAnimationLength(baseAnimId);
                boolean isAnimFinished = state.currentAnimationTimeSeconds >= animLength;

                boolean movementCancel = state.currentRootMotionAnim == null
                        && (player.isSprinting() || isMoving)
                        && state.attackSlowdownTicks == 0
                        && canCancel;

                if (movementCancel || isAnimFinished) {
                    clearRootMotion(player, state);
                    Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
                    BladeTracker.forceStopAttack();
                    state.currentMoveId = null;
                    state.currentAnimationTimeSeconds = 0.0f;
                    state.attackSlowdownTicks = 0;

                    if (isAnimFinished && !isMoving && !player.isSprinting() && player instanceof AbstractClientPlayer clientPlayer) {
                        DynamicAnimationHandler.restartIdleAnimation(clientPlayer);
                    }
                }
            }

            if (state.currentLastAttackComboTicker >= MAX_LAST_ATTACK_COMBO_DURATION) {
                if (state.grappledEntity == null) {
                    PlayerHelper.setComboIndex(player, 0);
                    state.powerComboOffset = 0;
                    state.currentLastAttackComboTicker = 0;
                }
            }

            if (!ClientUtils.hasScreen() && state.pressStartTick == -1 && Minecraft.getInstance().options.keyAttack.isDown()) {
                if (ItemHelper.isHoldingCombatItem(player) && !PlayerHelper.isParrying(player) && !PlayerHelper.isMounted(player)) {
                    boolean isStrictlyWeapon = isStrictlyWeapon(player.getMainHandItem());
                    HitResult hit = Minecraft.getInstance().hitResult;
                    boolean aimingAtBlock = hit != null && hit.getType() == HitResult.Type.BLOCK;
                    if (!aimingAtBlock || isStrictlyWeapon || PlayerHelper.isGuarding(player)) {
                        state.pressStartTick = player.tickCount;
                        state.isNextAttackPowerAttack = false;
                    }
                }
            }

            if (state.pressStartTick != -1) {
                int heldTimeTicks = player.tickCount - state.pressStartTick;
                int holdTicks = Math.max(0, heldTimeTicks - POWER_ATTACK_HOLD_TICKS);
                boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
                boolean isUltimate = AbilityManager.isUltimateActive(player);

                // Tick continuous onAttackHolding / onCharging actions across active hold listeners
                if (state.isPowerAttackCharging) {
                    CombatEventDispatcher.dispatchHoldTick(
                            player, player.getMainHandItem(), state.currentChargingStep,
                            state.chargingActionTimers, holdTicks, false,
                            Map.of(
                                    "isUltimateActive", isUltimate,
                                    "isFirstPerson", isFirstPerson
                            )
                    );
                }

                if (heldTimeTicks >= 200) {
                    Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
                    Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                    EnvelopmentManager.clearAllEnvelopments(player);
                    state.resetCharge();
                } else if (heldTimeTicks >= POWER_ATTACK_HOLD_TICKS && !state.isPowerAttackCharging) {
                    boolean canCharge = true;
                    boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                    var override = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
                    WeaponComboStep legacyPowerStep = null;

                    if (override != null && override.moveset != null) {
                        var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                        var grappleAction = override.moveset.actions.get("hackersandslashers:hns_weapon_grapple_attack_event");

                        if (state.grappledEntity != null && (grappleAction == null || (grappleAction.oneHanded.isEmpty() && grappleAction.dualHanded.isEmpty()))) {
                            canCharge = false;
                        } else if (attackAction != null) {
                            List<WeaponComboStep> pList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;

                            if (!pList.isEmpty()) {
                                final int weaponLevel = Math.max(1, BondingManager.getWeaponLevel(player.getMainHandItem()));

                                List<WeaponComboStep> validSteps = pList.stream().filter(s -> weaponLevel >= (s.requiredLevel != null ? s.requiredLevel : 0)).toList();

                                if (!validSteps.isEmpty()) {
                                    int comboIndex = PlayerHelper.getComboIndex(player);
                                    WeaponComboStep currentStep = validSteps.get(comboIndex % validSteps.size());

                                    if (currentStep != null && currentStep.onPowerAttack != null
                                            && weaponLevel >= (currentStep.onPowerAttack.requiredLevel != null ? currentStep.onPowerAttack.requiredLevel : 0)
                                            && !(state.grappledEntity != null && state.grapplePowerAttackCount >= validSteps.size())) {
                                        legacyPowerStep = currentStep.onPowerAttack;
                                    }
                                }
                            }
                        }
                    }

                    boolean hasScriptedHold = CombatEventDispatcher.hasScriptedHoldListeners(player, player.getMainHandItem());
                    if (!canCharge || (legacyPowerStep == null && !hasScriptedHold) || (isUltimate && !hasScriptedHold)) {
                        return;
                    }

                    state.isPowerAttackCharging = true;
                    state.currentChargingStep = legacyPowerStep;
                    state.chargingActionTimers.clear();

                    Map<String, Object> holdParams = Map.of(
                            "isUltimateActive", isUltimate,
                            "isFirstPerson", isFirstPerson
                    );

                    // Fire onAttackHoldStart / onChargeStart (1x)
                    CombatEventDispatcher.dispatchHoldStart(player, player.getMainHandItem(), legacyPowerStep, holdParams);

                    // Fire initial execution of onAttackHolding / onCharging actions and seed timers
                    CombatEventDispatcher.dispatchHoldTick(
                            player, player.getMainHandItem(), legacyPowerStep,
                            state.chargingActionTimers, 0, true, holdParams
                    );

                    if (legacyPowerStep != null) {
                        boolean useLeft = legacyPowerStep.usedHand == UsedHand.LEFT;
                        String animId = resolveChargeAnimation(player, override, false);
                        if (animId != null && state.attackSlowdownTicks == 0) {
                            Animator.playPowerAttackChargeAnimation(player, animId, useLeft);
                        }
                    }
                }
            }

        }
    }
    /**
     * Retrieves the current bash cooldown progress percentage for the player (0.0 to 100.0).
     *
     * @param player The acting player.
     * @return 100.0 if not on cooldown, otherwise the percentage elapsed.
     */
    public static double getBashCooldownPercent(Player player) {
        if (player == null) return 100.0;
        ClientCombatState state = getState(player);
        if (state.bashStartTick < 0 || state.bashDurationTicks <= 0) {
            return 100.0;
        }
        int elapsed = player.tickCount - state.bashStartTick;
        if (elapsed >= state.bashDurationTicks) {
            return 100.0;
        }
        return ((double) elapsed / state.bashDurationTicks) * 100.0;
    }

    /**
     * Calculates the clamped playback speed for an attack animation based on weapon speed, step haste, and root motion constraints.
     */
    private static float calculateClampedSpeed(Player player, WeaponComboStep step, MoveDefinition move, boolean isBash, boolean isBasicAttack) {
        if (isBash) {
            float hasteFactor = step != null && step.haste != null ? step.haste : 1.0f;
            int totalDurationTicks = Math.max(5, (int) Math.round(20.0f / hasteFactor));
            if (player != null && player.level().isClientSide()) {
                ClientCombatState state = getState(player);
                state.bashStartTick = player.tickCount;
                state.bashDurationTicks = totalDurationTicks;
            }
            return Mth.clamp(hasteFactor, 0.1f, 10.0f);
        }

        String resolvedAnimId = (move != null && move.animation != null)
                ? move.animation
                : (step != null ? step.moveId : null);
        if (resolvedAnimId != null && AnimationTimelineCache.hasRootMotion(resolvedAnimId)) {
            float hasteFactor = (step != null && step.haste != null) ? step.haste : 1.0f;
            return Mth.clamp(hasteFactor, 0.1f, 10.0f);
        }

        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        float attackSpeed;
        if (isBasicAttack) {
            attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
            boolean hasAttackSpeedModifier = weapon.getAttributeModifiers().modifiers().stream()
                    .anyMatch(entry -> entry.attribute() == Attributes.ATTACK_SPEED);

            if (!hasAttackSpeedModifier && player instanceof LocalPlayer localPlayer) {
                float baseAttackSpeed = (float) player.getAttributeValue(Attributes.ATTACK_SPEED);
                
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
        } else {
            attackSpeed = ItemHelper.getBaseWeaponAttackSpeed(weapon, player);
        }
        
        attackSpeed = (float) Math.pow(Math.max(0.1, attackSpeed), 0.75);

        float hasteFactor = (step != null && step.haste != null) ? step.haste : 1.0f;
        float finalAttackSpeed = attackSpeed * hasteFactor;
        
        int totalDurationTicks = Math.max(2, (int) Math.round(20.0f / finalAttackSpeed));
        float targetDurationSeconds = totalDurationTicks / 20.0f;
        
        if ((step != null && step.hitType == HitType.ON_HIT) || (move != null && move.hitType == HitType.ON_HIT)) {
            return Mth.clamp(finalAttackSpeed, 0.1f, 10.0f);
        }
        
        float syncPoint = -1.0f;
        
        if (move != null && move.attackWindowEnd != null) {
            syncPoint = move.attackWindowEnd;
        } else if (resolvedAnimId != null) {
            String animId = resolvedAnimId.replace("hackersandslashers:", "");
            var timeline = AnimationTimelineCache.getTimeline(animId);
            for (var entry : timeline.entrySet()) {
                if ("attack_window_end".equals(entry.getValue())) {
                    syncPoint = entry.getKey();
                    break;
                }
            }
        }
        
        if (syncPoint > 0) {
            float desiredHitTime = targetDurationSeconds * 0.80f;
            float rawAnimSpeed = syncPoint / desiredHitTime;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        } else {
            float animLength = 1.0f;
            if (resolvedAnimId != null) {
                String animId = resolvedAnimId.replace("hackersandslashers:", "");
                animLength = AnimationTimelineCache.getAnimationLength(animId);
            }
            float rawAnimSpeed = animLength / targetDurationSeconds;
            return Mth.clamp(rawAnimSpeed, 0.1f, 10.0f);
        }
    }

    /**
     * Initializes attack slowdown timers, resets animation elapsed time, and prepares hitbox state for an attack.
     */
    public static void handleAttackLogic(Player player, WeaponComboStep step, MoveDefinition move, float animSpeed, ClientCombatState state, boolean isBasicAttack) {
        int totalDuration;
        if (state.currentRootMotionAnim != null) {
            float animLength = AnimationTimelineCache.getAnimationLength(state.currentRootMotionAnim);
            totalDuration = Math.max(2, Math.round((animLength / Math.max(0.1f, animSpeed)) * 20.0f));
        } else {
            ItemStack weapon = PlayerHelper.getLastAttackItem(player);
            float attackSpeed;
            if (isBasicAttack) {
                attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
            } else {
                attackSpeed = ItemHelper.getBaseWeaponAttackSpeed(weapon, player);
            }
            attackSpeed = (float) Math.pow(Math.max(0.1, attackSpeed), 0.75);

            float hasteFactor = (step != null && step.haste != null) ? step.haste : 1.0f;
            float finalAttackSpeed = attackSpeed * hasteFactor;
            totalDuration = Math.max(2, (int) Math.round(20.0f / finalAttackSpeed));
        }

        state.attackSlowdownTicks = totalDuration;
        state.maxAttackSlowdownDuration = totalDuration;
        
        if (BladeTracker.isEffectivelyAttacking()) {
            BladeTracker.forceStopAttack();
        }
        
        state.currentAnimationTimeSeconds = 0.0f;
        state.prevRootMotionTimeSeconds = 0.0f;
        state.firedInstructions.clear();
        
        HitType currentHitType = (step != null && step.hitType != null)
                ? step.hitType
                : (move != null && move.hitType != null ? move.hitType : HitType.SLASH);
        if (currentHitType == HitType.ON_HIT) {
            // Damage is deferred until onAttackWindowStart
        }
    }

    /**
     * Triggers the active attack hitbox, swing sounds, camera shake, and release events when the attack window opens.
     */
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

        MoveDefinition moveDef = MoveDefinitionLoader.getMove(state.currentMoveId);
        WeaponComboStep step = PlayerHelper.lastComboStep(localPlayer);
        HitType hitType = (step != null && step.hitType != null)
                ? step.hitType
                : (moveDef != null && moveDef.hitType != null ? moveDef.hitType : HitType.SLASH);
        boolean isPower = state.currentPowerAttackMultiplier > 0.0f;
        List<SoundLayer> impactSounds = null;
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
            ClientMovementHelper.applyDashEffects(localPlayer, localPlayer.getDeltaMovement().add(dashVec), false, 0, true);
        }
        if (state.pendingJumpImpulse != null && state.pendingJumpImpulse > 0.0f && !localPlayer.onGround()) {
            localPlayer.setDeltaMovement(localPlayer.getDeltaMovement().add(0, state.pendingJumpImpulse, 0));
            localPlayer.hasImpulse = true;
        }
        state.pendingDashImpulse = null;
        state.pendingJumpImpulse = null;

        float attackDamageMultiplier = state.currentPowerAttackMultiplier > 0.0f
                ? state.currentPowerAttackMultiplier
                : (step != null && step.damageMultiplier != null ? step.damageMultiplier : 1.0f);
        BladeTracker.startAttackWindow(localPlayer, hitType, rangeMultiplier, isPower, attackDamageMultiplier, impactSounds);

        if (hitType == HitType.ON_HIT) {
            HitResult hit = Minecraft.getInstance().hitResult;
            if (hit != null && hit.getType() == HitResult.Type.ENTITY) {
                Entity target = ((EntityHitResult) hit).getEntity();
                Vec3 hitPos = hit.getLocation();
                
                float maxRange = (float) localPlayer.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
                if (step != null && step.mobAttackRange != null) {
                    maxRange = step.mobAttackRange;
                }
                
                double distanceToHit = localPlayer.getEyePosition().distanceTo(hitPos);
                
                if (distanceToHit <= maxRange) {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(
                        target.getId(), isPower, attackDamageMultiplier,
                        true, hitPos.x, hitPos.y, hitPos.z, hitType, 0, 0, 0, impactSounds
                    ));

                    if (state.activeImpulseBrakeOnHit) {
                        state.activeImpulseBrakeOnHit = false;
                        ClientMovementHelper.triggerImpulseBraking(localPlayer, state);
                    }

                    WeaponTrailOverride trailOverride = step != null && step.weaponVfx != null
                            ? step.weaponVfx
                            : (moveDef != null && moveDef.weaponVfx != null ? moveDef.weaponVfx : TrailRenderingHelper.getActiveTrailOverride(localPlayer));

                    if (trailOverride != null) {
                        Vector3f exactHitPos = new Vector3f((float) hitPos.x, (float) hitPos.y, (float) hitPos.z);
                        Vector3f moveDir = localPlayer.getViewVector(1.0f).toVector3f();
                        if (moveDir.lengthSquared() < 0.0001f) {
                            moveDir.set(0, 0, 1);
                        } else {
                            moveDir.normalize();
                        }
                        int color = (weapon != null && !weapon.isEmpty()) ? WeaponAnalyzerCache.getAnalysis(weapon).color : 0xFFFFFF;
                        boolean isLeftHand = PlayerHelper.wasLastAttackLeftHanded(localPlayer);

                        TrailSystem.spawnImpactParticle(
                            localPlayer,
                            weapon,
                            exactHitPos,
                            moveDir,
                            1.0f,
                            color,
                            false,
                            isLeftHand,
                            trailOverride
                        );
                    }
                }
            }
        }
    }

    /**
     * Closes the active attack hitbox window and resets jump-attack state.
     */
    @OnlyIn(Dist.CLIENT)
    public static void onAttackWindowEnd(Player player) {
        BladeTracker.stopAttackWindow();
        ClientCombatState state = getState(player);
        if (state != null) {
            state.isJumpAttack = false;
            state.attackWindowStartTick = -1;
        }
        if (player instanceof AbstractClientPlayer clientPlayer) {
            DynamicAnimationHandler.restartIdleAnimation(clientPlayer);
        }
    }

    /**
     * Computes the player movement input multiplier based on active root motion, attack slowdown, or power charge state.
     */
    public static float getMovementMultiplier(Player player) {
        ClientCombatState state = getState(player);
        if (state.currentRootMotionAnim != null && state.hasRootMotionLockedYaw) {
            return 0.0f;
        }
        if (state.attackSlowdownTicks > 0) {
            return 1.0f - state.currentLerpedMovespeedReduction;
        }

        if (state.pressStartTick != -1 && !state.isNextAttackPowerAttack) {
            float duringReduction = state.holdMovespeedReduction > 0.0f ? state.holdMovespeedReduction : -1.0f;
            if (duringReduction < 0.0f) {
                var override = ItemHelper.resolveScriptStats(player.getMainHandItem(), player);
                if (override != null && override.moveset != null) {
                    var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                    if (attackAction != null) {
                        int comboIndex = PlayerHelper.getComboIndex(player);
                        boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                        List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                        if (!attackList.isEmpty()) {
                            WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                            if (currentStep != null && currentStep.onPowerAttack != null
                                    && currentStep.onPowerAttack.attackMovespeedReduction != null) {
                                duringReduction = currentStep.onPowerAttack.attackMovespeedReduction.duringAttack;
                            }
                        }
                    }
                }
            }
            if (duringReduction > 0.0f) {
                int holdDurationTicks = player.tickCount - state.pressStartTick;
                float targetSpeed = 1.0f - Mth.clamp(duringReduction, 0.0f, 1.0f);
                float progress = Mth.clamp((float) holdDurationTicks / 20.0f, 0f, 1f);
                return Mth.lerp(progress, 1.0f, targetSpeed);
            }
        }

        return 1.0f;
    }

    /**
     * Checks whether the player is currently holding the attack input to charge a power attack.
     */
    public static boolean isChargingPowerAttack(Player player) {
        return getState(player).pressStartTick != -1;
    }

    /**
     * Resolves the power attack charge animation for the player using the current camera perspective.
     */
    @OnlyIn(Dist.CLIENT)
    public static String resolveChargeAnimation(Player player, CombatItem override) {
        boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        return resolveChargeAnimation(player, override, isFirstPerson);
    }

    /**
     * Resolves the power attack charge animation for the player for either first-person or third-person view.
     */
    @OnlyIn(Dist.CLIENT)
    public static String resolveChargeAnimation(Player player, CombatItem override, boolean isFirstPerson) {
        if (override != null && override.moveset != null) {
            var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
            if (attackAction != null) {
                int comboIndex = PlayerHelper.getComboIndex(player);
                boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                if (!attackList.isEmpty()) {
                    WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                    if (currentStep != null && currentStep.onPowerAttack != null) {
                        String anim = currentStep.onPowerAttack.getChargeAnimation(isFirstPerson);
                        if (anim != null) {
                            return anim;
                        }
                    }
                }
            }
        }
        if (override != null && override.stances != null) {
            return override.stances.getOnPowerCharge(player, isFirstPerson);
        }
        return null;
    }

    /**
     * Cancels an ongoing attack or charge in its startup phase (Feint).
     * Halts animation playback, resets blade tracking, and restores player mobility.
     *
     * @param player The player performing the feint.
     */
    @OnlyIn(Dist.CLIENT)
    public static void performFeint(Player player) {
        if (player == null) return;
        ClientCombatState state = getState(player);
        if (state == null) return;

        boolean isHoldingAttack = Minecraft.getInstance().options.keyAttack.isDown() && ItemHelper.isHoldingCombatItem(player);
        int savedPressTick = isHoldingAttack ? state.pressStartTick : -1;

        state.resetCharge();
        state.clearAttackQueue();
        state.autoAttacksRemaining = 0;
        state.vaultAnimStartTick = -1;
        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        if (isHoldingAttack) {
            state.pressStartTick = savedPressTick != -1 ? savedPressTick : player.tickCount;
        }
        if (state.currentMoveId != null || state.attackSlowdownTicks > 0) {
            SpamTracker.trackFeint();
            Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
            BladeTracker.forceStopAttack();
            state.currentMoveId = null;
            state.attackSlowdownTicks = 0;
            state.currentLerpedMovespeedReduction = 0.0f;
            state.pendingDashImpulse = null;
            state.pendingJumpImpulse = null;
            state.activeImpulseBrakeOnHit = false;
            state.impulseBrakingTicks = 0;
            state.firedInstructions.clear();
        }
        clearRootMotion(player, state);
    }

    /**
     * Executes a buffered attack or power attack, consuming the queue and setting a debounce lockout.
     *
     * @param player The local player executing the attack.
     * @param state The local combat state.
     */
    @OnlyIn(Dist.CLIENT)
    private static void executeBufferedAttack(Player player, ClientCombatState state) {
        if (state.isRolling) {
            state.isRolling = false;
            state.rollStartTick = -1;
            RollVfxManager.endRoll();

            var playerData = player.getData(ModDataAttachments.IS_DODGING);
            if (playerData.getIsDodging()) {
                playerData.setDodging(false);
                PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, 0, 0, 0));
            }

            Animator.cancelAnimation(player, PlayerAnimator.PARKOUR_LAYER);

            Vec3 look = player.getLookAngle();
            Vec3 forwardSlide = new Vec3(look.x, 0.0, look.z).normalize().scale(0.35);
            player.setDeltaMovement(player.getDeltaMovement().add(forwardSlide));

            for (int i = 0; i < 4; i++) {
                double offsetX = (player.getRandom().nextDouble() - 0.5) * 0.4;
                double offsetZ = (player.getRandom().nextDouble() - 0.5) * 0.4;
                player.level().addParticle(
                    ModParticles.ACTION_SMOKE.get(),
                    player.getX() + offsetX,
                    player.getY() + 0.1,
                    player.getZ() + offsetZ,
                    0, 0.02, 0
                );
            }
        }

        boolean isPower = state.queuedPowerAttack;
        state.clearAttackQueue();
        state.bufferDebounceTicks = 4;
        state.isNextAttackPowerAttack = isPower;
        ClientUtils.invokeStartAttack();
    }

    /**
     * Buffers an attack or power attack into the input queue when an action lock prevents immediate execution.
     * Enforces late buffer windows and short time-to-live to prevent ghost attacks.
     *
     * @param player The local player.
     * @param isPowerAttack True if the queued attack should execute as a power attack.
     */
    @OnlyIn(Dist.CLIENT)
    public static void queueAttack(Player player, boolean isPowerAttack) {
        if (player == null) return;
        ClientCombatState state = getState(player);
        if (state == null) return;

        if (state.bufferDebounceTicks > 0) {
            return;
        }

        if (CombatHelper.isPerformingParkour(player)) {
            if (!CombatHelper.canBufferRollAttack(player)) {
                return;
            }
        } else if (state.currentMoveId != null) {
            if (!CombatHelper.canBufferComboAttack(player)) {
                return;
            }
        }

        state.clearAttackQueue();
        if (isPowerAttack) {
            state.queuedPowerAttack = true;
        } else {
            state.queuedAttack = true;
        }
        state.queuedAttackTicks = 6;
    }

    /**
     * Triggers one or more automatic attacks in quick succession.
     * If the player is currently idle or in recovery, initiates the first strike immediately.
     * Subsequent strikes are buffered to execute at the end of each attack window.
     *
     * @param player        The local player.
     * @param count         Total number of attacks to execute.
     * @param isPowerAttack Whether the attacks should be power attacks.
     */
    @OnlyIn(Dist.CLIENT)
    public static void triggerAutoAttack(Player player, int count, boolean isPowerAttack) {
        if (player == null) return;
        ClientCombatState state = getState(player);
        if (state == null) return;

        if (count <= 0) count = 1;

        boolean canFlurryNow = !isPowerAttack
                && ItemHelper.getAttackSpeed(player.getMainHandItem(), player) >= FLURRY_SPEED_THRESHOLD
                && (!AbilityManager.isUltimateActive(player) || FightStyleManager.hasRedirectedStyle(player));
        if (state.currentMoveId == null || CombatHelper.isInAttackRecovery(player) || canFlurryNow) {
            state.autoAttacksRemaining = count - 1;
            state.clearAttackQueue();
            state.bufferDebounceTicks = 0;
            state.isNextAttackPowerAttack = isPowerAttack;
            ClientUtils.invokeStartAttack();
        } else {
            state.autoAttacksRemaining = count;
            state.clearAttackQueue();
            state.queuedAttack = !isPowerAttack;
            state.queuedPowerAttack = isPowerAttack;
            state.queuedAttackTicks = 20;
            state.bufferDebounceTicks = 0;
        }
    }

    /**
     * Checks whether a resolved animation ID is actually loaded in Player Animation Library (PAL),
     * preventing broken attack steps from triggering ghost hitboxes when no animation exists.
     */
    @OnlyIn(Dist.CLIENT)
    public static boolean hasRegisteredAnimation(@Nullable String animationId) {
        if (animationId == null || animationId.isBlank()) {
            return false;
        }
        String trimmed = animationId.trim();
        ResourceLocation animLoc = trimmed.contains(":")
                ? ResourceLocation.tryParse(trimmed)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, trimmed);
        return animLoc != null && PlayerAnimResources.getAnimation(animLoc) != null;
    }

    private static Map<String, Object> buildAttackInputParams(
            Player player,
            @Nullable CombatItem mainOverride,
            @Nullable CombatItem offOverride,
            boolean isGrappling,
            boolean isMounted,
            boolean isGuarding,
            boolean isJumping
    ) {
        boolean sameStyle = mainOverride != null && offOverride != null
                && mainOverride.weaponStyle != null && mainOverride.weaponStyle.equalsIgnoreCase(offOverride.weaponStyle);
        Map<String, Object> params = new HashMap<>();
        params.put("player", player);
        params.put("isJumping", isJumping);
        params.put("onGround", player.onGround());
        params.put("isMounted", isMounted);
        params.put("isGuarding", isGuarding);
        params.put("isSprinting", player.isSprinting());
        params.put("isCrouching", player.isCrouching());
        params.put("isInWater", player.isInWater());
        params.put("isGrappling", isGrappling);
        params.put("isDualWielding", sameStyle);
        params.put("weaponStyle", mainOverride != null && mainOverride.weaponStyle != null ? mainOverride.weaponStyle : "");
        params.put("handedness", mainOverride != null && mainOverride.handedness != null ? mainOverride.handedness.name() : "");
        params.put("energy", CombatResourceHelper.getCurrent(player, "hackersandslashers:energy"));
        params.put("comboIndex", PlayerHelper.getComboIndex(player));
        return params;
    }

    /**
     * Executes a specific custom WeaponComboStep directly on the client,
     * triggering animation, blade visual trails, attack logic, and network damage packets.
     *
     * @param player The acting player.
     * @param step   The custom combo step definition.
     * @return {@code true} if the step started successfully, or {@code false} if blocked or missing its animation.
     */
    @OnlyIn(Dist.CLIENT)
    public static boolean executeCustomAttackStep(Player player, WeaponComboStep rawStep) {
        if (player == null || rawStep == null) return false;
        WeaponComboStep step = rawStep.copyShallow();
        ClientCombatState state = getState(player);
        if (state == null) return false;

        boolean useLeft = step.usedHand == UsedHand.LEFT;
        ItemStack attackItem = useLeft && !player.getOffhandItem().isEmpty()
                ? player.getOffhandItem()
                : player.getMainHandItem();

        String chosenMoveId = step.moveId != null ? step.moveId : "";
        MoveDefinition move = MoveDefinitionLoader.getMove(chosenMoveId);
        String animToPlay = (move != null && move.animation != null) ? move.animation : chosenMoveId;
        if (!hasRegisteredAnimation(animToPlay)) {
            HackersAndSlashers.LOGGER.warn("Skipping custom attack step '{}': animation '{}' does not exist", chosenMoveId, animToPlay);
            return false;
        }

        ResourceCostSpec stepCostSpec = step.resolveEffectiveCostSpec();
        if (!CombatResourceHelper.canAffordCostSpec(player, stepCostSpec)) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (Boolean.TRUE.equals(step.respectCooldown)) {
            boolean hasEnded = state.firedInstructions.stream().anyMatch(s -> s.startsWith("attack_window_end"));
            if (state.currentMoveId != null && !hasEnded) {
                return false;
            }
            float rawSpeed = ItemHelper.getBaseWeaponAttackSpeed(attackItem, player);
            float hasteFactor = step.haste != null ? step.haste : 1.0f;
            float effectiveSpeed = rawSpeed * hasteFactor;
            long minCooldownMs = (long) (1000.0f / Math.max(1.0f, effectiveSpeed));
            if (now - state.lastAttackClickMs < minCooldownMs) {
                return false;
            }
        }

        Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

        if (!player.onGround() && CombatHelper.isPerformingParkour(player)) {
            CombatParkourManager.interruptAerialParkour(player);
        }

        state.pendingTarget = Minecraft.getInstance().hitResult;

        if (!stepCostSpec.isEmpty()) {
            CombatResourceHelper.consumeCostSpec(player, stepCostSpec, false, false);
            float legacyEnergy = step.energyCost != null ? step.energyCost : 0.0f;
            if (legacyEnergy > 0.0f && player.level().isClientSide()) {
                PacketDistributor.sendToServer(new C2S_PacketStartPowerAttack(legacyEnergy));
            }
        }
        if (Boolean.TRUE.equals(step.respectCooldown)) {
            state.lastAttackClickMs = now;
        }
        state.isJumpAttack = "jump_attack".equalsIgnoreCase(step.tag);
        if (state.isJumpAttack) {
            state.hasJumpedFromGround = false;
        }

        WeaponComboStep prevStepScope = DamageModificationHelper.pushComboStepScope(step);
        try {
            ActionExecutor.executeEvent(player, null, step, "onAttackStart");
        } finally {
            DamageModificationHelper.popComboStepScope(prevStepScope);
        }

        if (Boolean.TRUE.equals(step.isCrit) && step.moveCritId != null) {
            chosenMoveId = step.moveCritId;
            MoveDefinition critMove = MoveDefinitionLoader.getMove(chosenMoveId);
            String critAnim = (critMove != null && critMove.animation != null) ? critMove.animation : chosenMoveId;
            if (hasRegisteredAnimation(critAnim)) {
                move = critMove;
                animToPlay = critAnim;
            }
        }

        PlayerHelper.setLastHandLeft(player, useLeft);
        PlayerHelper.setLastStep(player, step);
        PlayerHelper.setLastAttackItem(player, attackItem);

        WeaponTrailOverride trailOverride = step.weaponVfx != null ? step.weaponVfx : (move != null ? move.weaponVfx : null);
        BladeTracker.cacheAttackVisuals(step.usedHand != null && step.usedHand.equals(UsedHand.BOTH), trailOverride);

        float finalAnimSpeed = calculateClampedSpeed(player, step, move, false, false);

        state.currentLastAttackComboTicker = 0;
        List<SoundLayer> soundsToPlay = null;
        if (move != null && move.sounds != null && move.sounds.containsKey("swing") && !move.sounds.get("swing").isEmpty()) {
            soundsToPlay = move.sounds.get("swing");
        } else if (step.sounds != null && step.sounds.containsKey("swing") && !step.sounds.get("swing").isEmpty()) {
            soundsToPlay = step.sounds.get("swing");
        }

        if (soundsToPlay == null || soundsToPlay.isEmpty()) {
            soundsToPlay = CombatSoundHelper.getFallbackSwingSounds(player, attackItem, move, chosenMoveId);
        }

        AnimationHelper.playAnimation(player, animToPlay, finalAnimSpeed, useLeft);
        initializeRootMotion(player, state, animToPlay, step, move);

        state.pendingAttackSounds.clear();
        state.pendingAttackSounds.addAll(soundsToPlay);

        state.currentMoveId = chosenMoveId;
        state.currentAttackAnimSpeed = finalAnimSpeed;
        state.currentPowerAttackMultiplier = Boolean.TRUE.equals(step.isPowerAttack)
                ? (step.damageMultiplier != null ? step.damageMultiplier : 2.0f)
                : 0.0f;
        state.currentAttackMovespeedReduction = step.attackMovespeedReduction != null ? step.attackMovespeedReduction : WeaponComboStep.MovespeedReductionData.defaultReduction();

        state.firedInstructions.clear();
        state.powerComboOffset = 0;
        handleAttackLogic(player, step, move, finalAnimSpeed, state, false);
        return true;
    }

    /**
     * Initializes or clears root motion state on the player based on whether the animation defines a root_motion bone.
     */
    private static void initializeRootMotion(
            Player player,
            ClientCombatState state,
            String animToPlay,
            WeaponComboStep step,
            MoveDefinition move
    ) {
        if (animToPlay != null && AnimationTimelineCache.hasRootMotion(animToPlay)) {
            HitType hitType = CombatHelper.resolveHitType(step, move);
            if (hitType == null) {
                hitType = HitType.SLASH;
            }
            double groundDist = player.onGround()
                    ? 0.0
                    : CombatHelper.getDistanceToGround(player, RootMotionHelper.MAX_GROUND_SCAN);
            state.currentRootMotionAnim = animToPlay;
            state.rootMotionStartX = player.getX();
            state.rootMotionStartY = player.getY();
            state.rootMotionStartZ = player.getZ();
            state.rootMotionStartYaw = player.getYRot();
            state.rootMotionStartPitch = player.getXRot();
            state.rootMotionHitType = hitType;
            state.rootMotionStartedGrounded = player.onGround() || groundDist <= RootMotionHelper.GROUNDED_TOLERANCE;
            state.rootMotionInitialGroundDist = state.rootMotionStartedGrounded ? 0.0 : groundDist;
            state.rootMotionInitialVelY = player.getDeltaMovement().y;
            state.rootMotionDescentAnchored = false;
            state.rootMotionDescentBaseOffset = 0.0;
            state.rootMotionDescentDrop = 0.0;
            state.rootMotionAppliedVerticalOffset = 0.0;
            state.prevRootMotionTimeSeconds = 0.0f;
            state.hasRootMotionLockedYaw = false;
        } else {
            clearRootMotion(player, state);
        }
    }

    /**
     * Clears active root motion state and restores normal gravity and horizontal velocity on the player.
     */
    private static void clearRootMotion(Player player, ClientCombatState state) {
        if (state.currentRootMotionAnim != null) {
            state.currentRootMotionAnim = null;
            state.prevRootMotionTimeSeconds = 0.0f;
            state.hasRootMotionLockedYaw = false;
            state.rootMotionHitType = HitType.SLASH;
            state.rootMotionStartedGrounded = true;
            state.rootMotionInitialGroundDist = 0.0;
            state.rootMotionInitialVelY = 0.0;
            state.rootMotionDescentAnchored = false;
            state.rootMotionDescentBaseOffset = 0.0;
            state.rootMotionDescentDrop = 0.0;
            state.rootMotionAppliedVerticalOffset = 0.0;
            if (player != null) {
                player.setNoGravity(false);
                player.fallDistance = 0f;
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
            }
        } else {
            state.prevRootMotionTimeSeconds = 0.0f;
            state.hasRootMotionLockedYaw = false;
            state.rootMotionHitType = HitType.SLASH;
            state.rootMotionStartedGrounded = true;
            state.rootMotionInitialGroundDist = 0.0;
            state.rootMotionInitialVelY = 0.0;
            state.rootMotionDescentAnchored = false;
            state.rootMotionDescentBaseOffset = 0.0;
            state.rootMotionDescentDrop = 0.0;
            state.rootMotionAppliedVerticalOffset = 0.0;
        }
    }
}