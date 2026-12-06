package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.modifiers.ShortestPathFadeModifier;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side animation handler responsible for dynamically updating player poses,
 * defense stances, and first-person weapon handling each client tick.
 */
@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class DynamicAnimationHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.level == null) return;

        for (AbstractClientPlayer player : mc.level.players()) {
            updatePlayerPose(player);
            sanitizeOrphanedLayers(player);
        }
    }
    
    @SubscribeEvent
    public static void onItemUseStop(LivingEntityUseItemEvent.Stop event) {
        handleItemUseEnd(event.getEntity(), event.getItem());
    }
    
    @SubscribeEvent
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        handleItemUseEnd(event.getEntity(), event.getItem());
    }
    
    private static void handleItemUseEnd(LivingEntity entity, ItemStack stack) {
        if (entity instanceof Player player && player.level().isClientSide()) {
            StancesData stances = ItemHelper.getStances(stack);
            if (stances != null) {
                String anim = stances.getOnItemRelease(player);
                if (anim != null) {
                    Animator.playAnimation(player, anim, 1, false);
                } else {
                    Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
                }
            } else {
                Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            StancesData stances = ItemHelper.getStances(event.getItemStack());
            if (stances != null) {
                String anim = stances.getOnRightClickItem(player);
                if (anim != null) {
                    Animator.playAnimation(player, anim, 1, false);
                }
            }
        }
    }


    /**
     * Restarts the idle animations for the player, respecting custom timeline
     * instructions (such as "unsheathe_end") if present, or falling back to 0.0s.
     *
     * @param player The client player whose idle animations should be refreshed.
     */
    public static void restartIdleAnimation(AbstractClientPlayer player) {
        var poseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER);
        if (poseLayer instanceof IHnSPoseController poseCtrl && poseCtrl.getCurrentPoseAnim() != null) {
            ResourceLocation anim = poseCtrl.getCurrentPoseAnim();
            Float unsheatheEnd = AnimationTimelineCache.getUnsheatheEndTime(anim.toString());
            float startTicks = (unsheatheEnd != null) ? (unsheatheEnd * 20.0f) : 0.0f;
            poseCtrl.replaceAnimationWithFade(ShortestPathFadeModifier.fadeIn(5, EasingType.EASE_IN_OUT_QUAD), anim, startTicks);
        }

        var fpPoseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.FIRST_PERSON_POSE_LAYER);
        if (fpPoseLayer instanceof IHnSPoseController fpPoseCtrl && fpPoseCtrl.getCurrentPoseAnim() != null) {
            ResourceLocation anim = fpPoseCtrl.getCurrentPoseAnim();
            Float unsheatheEnd = AnimationTimelineCache.getUnsheatheEndTime(anim.toString());
            float startTicks = (unsheatheEnd != null) ? (unsheatheEnd * 20.0f) : 0.0f;
            fpPoseCtrl.replaceAnimationWithFade(ShortestPathFadeModifier.fadeIn(5, EasingType.EASE_IN_OUT_QUAD), anim, startTicks);
        }
    }

    public static void updatePlayerPose(AbstractClientPlayer player) {
        var poseLayer = (HnSPlayerPoseController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.POSE_LAYER);
                
        var fpPoseLayer = (HnSPlayerFirstPersonPoseController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.FIRST_PERSON_POSE_LAYER);

        var attackLayer = (HnSPlayerAttackController) PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);

        var actionLayer = PlayerAnimationAccess
                .getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);

        if (poseLayer == null || attackLayer == null || fpPoseLayer == null) return;

        if (attackLayer.isActive()) {
            poseLayer.resetJumpCycle();
        }

        poseLayer.setFirstPersonConfiguration(
                new FirstPersonConfiguration()
                        .setShowArmor(false)
        );
        
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();
        boolean isUnarmedCombat = ItemHelper.isHoldingCombatItem(player) && mainHand.isEmpty();
        boolean isUsingItem = player.isUsingItem();
        boolean isUsingOffhandItem = isUsingItem && player.getUsedItemHand() == InteractionHand.OFF_HAND;
        boolean isUsingMainhandItem = isUsingItem && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean shouldAttackDisplayLeftArm = ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED)
                || ItemHelper.getHandedness(offHand).equals(WeaponHandedness.MULTI_HANDED)
                || ItemHelper.isMeleeWeapon(offHand)
                || isUsingOffhandItem
                || isUnarmedCombat;

        fpPoseLayer.setFirstPersonConfiguration(
                new FirstPersonConfiguration()
                        .setShowArmor(false)
                        .setShowRightArm(!mainHand.isEmpty() || isUnarmedCombat || isUsingMainhandItem)
                        .setShowLeftArm(shouldAttackDisplayLeftArm)
        );

        String animPathTp = "idle";
        String animPathFp = "idle";

        ClientCombatState state = ComboManager.getState(player);
        CombatItem customIdle = ItemHelper.resolveScriptStats(mainHand, player);

        boolean isMoving = PlayerHelper.isWalkingOrRunning(player);
        boolean isCrouching = player.isCrouching();
        String itemUseTp = isUsingItem ? resolveItemUseAnimation(player, false) : null;
        String itemUseFp = isUsingItem ? resolveItemUseAnimation(player, true) : null;
        
        boolean isDefending = false;
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
            isDefending = defCtrl.isActive() && defCtrl.currentAnim != null && !defCtrl.currentAnim.getPath().equals("idle");
            if (customIdle != null && customIdle.handling != null) {
                defCtrl.cameraModifier.handlingData = customIdle.handling;
            } else {
                defCtrl.cameraModifier.handlingData = new CombatItem.WeaponHandlingData();
            }
        }
        
        boolean isAction = false;
        if (actionLayer instanceof HnSPlayerActionController actCtrl) {
            if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                String path = actCtrl.currentAnim.getPath();
                isAction = !path.equals("idle") && !path.contains("dash") && !path.contains("roll");
            }
        }
        
        boolean isSprinting = player.isSprinting() && !isDefending && !isAction && !isUsingItem;
        boolean isAirborne = !player.onGround() && !player.isPassenger() && !PlayerHelper.isFlying(player) && !player.isInWater() && !player.onClimbable();
        boolean isPlayingFpJump = false;

        if (customIdle != null && customIdle.stances != null) {
            var stances = customIdle.stances;
            
            boolean isGrappling = state != null && state.grappledEntity != null;
            boolean isVaulting = state != null && state.vaultAnimStartTick != -1;
            boolean isDodging = PlayerHelper.isDodging(player);
            boolean isCharging = state != null && state.isPowerAttackCharging && state.attackSlowdownTicks == 0;
            
            if (isGrappling) {
                boolean canClimbVertically = state.grappledEntity.getBbHeight() >= player.getBbHeight() + 1.0;
                boolean isGrappleMoving = canClimbVertically
                        ? isMoving
                        : (player instanceof LocalPlayer lp && (lp.input.left || lp.input.right));

                if (isGrappleMoving && stances.getOnGrappleMove(player, false) != null) {
                    animPathTp = stances.getOnGrappleMove(player, false);
                    animPathFp = stances.getOnGrappleMove(player, true);
                } else if (stances.getOnGrappleHold(player, false) != null) {
                    animPathTp = stances.getOnGrappleHold(player, false);
                    animPathFp = stances.getOnGrappleHold(player, true);
                } else {
                    animPathTp = stances.getOnIdle(player, false);
                    animPathFp = stances.getOnIdle(player, true);
                }
            } else if (isVaulting) {
                animPathTp = stances.getOnVault(player, false);
                animPathFp = stances.getOnVault(player, true);
            } else if (isDodging) {
                // PARKOUR_LAYER handles roll and dash animations exclusively (priority 2100).
                // POSE_LAYER maintains base stance so it does not unroll when dodge finishes.
                animPathTp = stances.getOnIdle(player, false);
                animPathFp = stances.getOnIdle(player, true);
            } else if (isCharging) {
                String chargeFp = (state.scriptedFirstPersonOverride != null && !state.scriptedFirstPersonOverride.isBlank())
                        ? state.scriptedFirstPersonOverride
                        : ComboManager.resolveChargeAnimation(player, customIdle, true);
                animPathTp = stances.getOnIdle(player, false);
                animPathFp = chargeFp != null ? chargeFp : stances.getOnIdle(player, true);
            } else if (state != null
                    && state.scriptedFirstPersonOverride != null
                    && !state.scriptedFirstPersonOverride.isBlank()
                    && state.attackSlowdownTicks == 0
                    && isLayerActiveForOverride(player, state.scriptedFirstPersonSourceLayer)) {
                animPathTp = stances.getOnIdle(player, false);
                animPathFp = state.scriptedFirstPersonOverride;
            } else if (isUsingItem) {
                animPathTp = itemUseTp != null ? itemUseTp : "idle";
                animPathFp = itemUseFp != null ? itemUseFp : "idle";
            } else if (isCrouching) {
                poseLayer.resetJumpCycle();
                if (state != null && state.isLeaningLeft) {
                    animPathTp = "hns_lean_left";
                } else if (state != null && state.isLeaningRight) {
                    animPathTp = "hns_lean_right";
                } else {
                    String customSneak = stances.getOnSneak(player, false);
                    if (customSneak != null) {
                        animPathTp = customSneak;
                    } else if (isMoving) {
                        animPathTp = stances.getOnWalk(player, false);
                    } else {
                        animPathTp = stances.getOnIdle(player, false);
                    }
                }
                animPathFp = stances.getOnIdle(player, true);
            } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.LANDING) {
                poseLayer.landingRemainingTicks--;
                boolean cancelLandingByMove = (isMoving || isSprinting) && poseLayer.landingRemainingTicks <= 3;
                if (poseLayer.landingRemainingTicks <= 0 || isAirborne || cancelLandingByMove) {
                    poseLayer.resetJumpCycle();
                    if (isSprinting) {
                        animPathTp = stances.getOnSprint(player, false);
                        animPathFp = stances.getOnSprint(player, true);
                    } else if (isMoving) {
                        animPathTp = stances.getOnWalk(player, false);
                        animPathFp = stances.getOnWalk(player, true);
                    } else {
                        animPathTp = stances.getOnIdle(player, false);
                        animPathFp = stances.getOnIdle(player, true);
                    }
                } else if (poseLayer.activeJumpAnim != null) {
                    animPathTp = poseLayer.activeJumpAnim.toString();
                    animPathFp = stances.getOnIdle(player, true);
                }
            } else if (isAirborne) {
                String customJump = stances.getOnJump(player, false);
                boolean hasJumped = (state != null && state.hasJumpedFromGround)
                        || (poseLayer.jumpState != HnSPlayerPoseController.JumpCycleState.GROUNDED);

                if (customJump != null && hasJumped) {
                    ResourceLocation jumpLoc = customJump.contains(":")
                            ? ResourceLocation.parse(customJump)
                            : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, customJump);

                    if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.GROUNDED) {
                        Float vTime = AnimationTimelineCache.getJumpVertexTime(customJump);
                        Float eTime = AnimationTimelineCache.getJumpEndTime(customJump);
                        float totalLen = AnimationTimelineCache.getAnimationLength(customJump);

                        poseLayer.activeJumpAnim = jumpLoc;
                        poseLayer.jumpVertexTime = (vTime != null) ? vTime : 0.25f;
                        poseLayer.jumpEndTime = (eTime != null) ? eTime : totalLen;
                        poseLayer.jumpAnimLength = totalLen;
                        poseLayer.jumpElapsedSeconds = 0f;

                        float takeoffSpeed = computeJumpTakeoffSpeed(player);
                        poseLayer.jumpTakeoffSpeed = takeoffSpeed;
                        poseLayer.jumpState = HnSPlayerPoseController.JumpCycleState.TAKEOFF;
                        poseLayer.speedModifier.setDynamicSpeed(takeoffSpeed);
                        animPathTp = customJump;
                    } else {
                        animPathTp = customJump;
                        double anticipationDist = Math.max(1.6, Math.abs(player.getDeltaMovement().y) * 4.0);
                        boolean nearGround = isGroundNear(player, anticipationDist);

                        if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.TAKEOFF) {
                            poseLayer.jumpTakeoffSpeed = computeJumpTakeoffSpeed(player);
                            poseLayer.jumpElapsedSeconds += 0.05f * poseLayer.jumpTakeoffSpeed;
                            if (poseLayer.jumpElapsedSeconds >= poseLayer.jumpVertexTime) {
                                boolean stillRising = player.getDeltaMovement().y > 0.08;
                                if (nearGround && !stillRising) {
                                    // Near ground at apex/descent of a normal jump: flow smoothly through vertex
                                    poseLayer.jumpState = HnSPlayerPoseController.JumpCycleState.DESCENDING;
                                    poseLayer.speedModifier.setDynamicSpeed(1.0f);
                                } else {
                                    // High jump, Jump Boost ascent, or airborne high above ground: hold vertex pose
                                    poseLayer.jumpState = HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD;
                                    poseLayer.speedModifier.setDynamicSpeed(0.0f);
                                }
                            } else {
                                poseLayer.speedModifier.setDynamicSpeed(poseLayer.jumpTakeoffSpeed);
                            }
                        } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD) {
                            if (player.getDeltaMovement().y < 0 && nearGround) {
                                // Ground approaching: unpause animation in mid-air to anticipate landing!
                                poseLayer.jumpState = HnSPlayerPoseController.JumpCycleState.DESCENDING;
                                poseLayer.speedModifier.setDynamicSpeed(1.0f);
                            } else {
                                poseLayer.speedModifier.setDynamicSpeed(0.0f);
                            }
                        } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.DESCENDING) {
                            poseLayer.speedModifier.setDynamicSpeed(1.0f);
                        }
                    }
                    animPathFp = stances.getOnJump(player, true);
                    isPlayingFpJump = animPathFp != null;
                } else {
                    // Not a jump (e.g. stepping down stairs, falling off 1-block ledge):
                    // Stay in normal walk/sprint/idle locomotion without triggering jump animation!
                    poseLayer.resetJumpCycle();
                    if (isSprinting) {
                        animPathTp = stances.getOnSprint(player, false);
                        animPathFp = stances.getOnSprint(player, true);
                    } else if (isMoving) {
                        animPathTp = stances.getOnWalk(player, false);
                        animPathFp = stances.getOnWalk(player, true);
                    } else {
                        animPathTp = stances.getOnIdle(player, false);
                        animPathFp = stances.getOnIdle(player, true);
                    }
                }
            } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD
                    || poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.TAKEOFF
                    || poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.DESCENDING) {
                // Ground impact! Animation unpaused in mid-air and naturally arrives at landing squash (no cuts)
                poseLayer.jumpState = HnSPlayerPoseController.JumpCycleState.LANDING;
                poseLayer.speedModifier.setDynamicSpeed(1.0f);

                float remainingSecs = Math.max(0.15f, poseLayer.jumpAnimLength - poseLayer.jumpVertexTime);
                poseLayer.landingRemainingTicks = Mth.clamp(Math.round(remainingSecs * 20.0f), 3, 7);

                if (poseLayer.activeJumpAnim != null) {
                    animPathTp = poseLayer.activeJumpAnim.toString();
                    animPathFp = stances.getOnIdle(player, true);
                }
            } else if (isSprinting) {
                poseLayer.resetJumpCycle();
                animPathTp = stances.getOnSprint(player, false);
                animPathFp = stances.getOnSprint(player, true);
            } else if (isMoving) {
                poseLayer.resetJumpCycle();
                animPathTp = stances.getOnWalk(player, false);
                animPathFp = stances.getOnWalk(player, true);
            } else {
                poseLayer.resetJumpCycle();
                animPathTp = stances.getOnIdle(player, false);
                animPathFp = stances.getOnIdle(player, true);
            }
        } else if (isUsingItem) {
            poseLayer.resetJumpCycle();
            animPathTp = itemUseTp != null ? itemUseTp : "idle";
            animPathFp = itemUseFp != null ? itemUseFp : "idle";
        } else if (isCrouching) {
            poseLayer.resetJumpCycle();
            if (state != null && state.isLeaningLeft) {
                animPathTp = "hns_lean_left";
            } else if (state != null && state.isLeaningRight) {
                animPathTp = "hns_lean_right";
            } else {
                animPathTp = "idle";
            }
            animPathFp = "idle";
        } else if (ItemHelper.isMeleeWeapon(mainHand) || ItemHelper.isRangedWeapon(mainHand)) {
            poseLayer.resetJumpCycle();
            boolean isTwoHanded = ItemHelper.getHandedness(mainHand).equals(WeaponHandedness.TWO_HANDED);
            if (isTwoHanded) {
                animPathTp = "hns_greatsword_idle";
                animPathFp = "hns_greatsword_idle";
            }
        }

        if (isCrouching && attackLayer != null && attackLayer.isActive()) {
            poseLayer.resetJumpCycle();
            animPathTp = "idle";
            animPathFp = "idle";
        } else if (isCrouching && isDefending) {
            poseLayer.resetJumpCycle();
            animPathTp = "idle";
            animPathFp = "idle";
        } else if (isDefending) {
            poseLayer.resetJumpCycle();
            animPathFp = "idle";
        }

        if (animPathTp == null) animPathTp = "idle";
        
        ResourceLocation targetAnimTp = parseAnimationLocation(animPathTp);
        ResourceLocation targetAnimFp = parseAnimationLocation(animPathFp);

        int fadeTicks = 5;

        // ─── THIRD PERSON LAYER ───
        boolean isDefaultIdleTp = animPathTp.equals("idle");
        poseLayer.combatModifier.enabled = !isDefaultIdleTp;
        poseLayer.aimModifier.enabled = isUsingItem && !isDefaultIdleTp;

        if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD) {
            poseLayer.speedModifier.setDynamicSpeed(0.0F);
        } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.TAKEOFF) {
            poseLayer.speedModifier.setDynamicSpeed(poseLayer.jumpTakeoffSpeed);
        } else {
            poseLayer.speedModifier.setDynamicSpeed(1.0F);
        }

        boolean itemChanged = !ItemStack.isSameItem(poseLayer.getLastMainHandItem(), mainHand);

        if (itemChanged || !targetAnimTp.equals(poseLayer.getCurrentPoseAnim())) {
            poseLayer.setLastMainHandItem(mainHand.copy());
            poseLayer.setCurrentPoseAnim(targetAnimTp);

            float startTicks = 0.0f;
            int currentFadeTicks = fadeTicks;

            if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.VERTEX_HOLD) {
                startTicks = poseLayer.jumpVertexTime * 20.0f;
                currentFadeTicks = 3;
            } else if (poseLayer.jumpState == HnSPlayerPoseController.JumpCycleState.TAKEOFF) {
                startTicks = 0.0f;
                currentFadeTicks = 2;
            } else {
                Float unsheatheStart = AnimationTimelineCache.getUnsheatheStartTime(targetAnimTp.toString());
                startTicks = (unsheatheStart != null) ? (unsheatheStart * 20.0f) : 0.0f;
            }

            var actualFade = ShortestPathFadeModifier.fadeIn(currentFadeTicks, EasingType.EASE_IN_OUT_QUAD);
            poseLayer.replaceAnimationWithFade(actualFade, targetAnimTp, startTicks);
        }
        
        // ─── FIRST PERSON LAYER ───
        if (customIdle != null && customIdle.handling != null) {
            fpPoseLayer.cameraModifier.handlingData = customIdle.handling;
        } else {
            fpPoseLayer.cameraModifier.handlingData = new CombatItem.WeaponHandlingData();
        }

        boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        boolean isLocalPlayer = player == Minecraft.getInstance().player;
        boolean shouldPlayFp = isFirstPerson && isLocalPlayer && targetAnimFp != null && !animPathFp.equals("idle");
        
        if (shouldPlayFp) {
            fpPoseLayer.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            fpPoseLayer.speedModifier.setDynamicSpeed(isPlayingFpJump ? poseLayer.speedModifier.getDynamicSpeed() : 1.0F);
            
            if (itemChanged || !targetAnimFp.equals(fpPoseLayer.getCurrentPoseAnim())) {
                var actualFade = (fpPoseLayer.getCurrentPoseAnim() == null)
                        ? ShortestPathFadeModifier.fadeIn(0, EasingType.LINEAR)
                        : ShortestPathFadeModifier.fadeIn(fadeTicks, EasingType.EASE_IN_OUT_QUAD);

                fpPoseLayer.setLastMainHandItem(mainHand.copy());
                fpPoseLayer.setCurrentPoseAnim(targetAnimFp);
                Float unsheatheStart = AnimationTimelineCache.getUnsheatheStartTime(targetAnimFp.toString());
                float startTicks = (unsheatheStart != null) ? (unsheatheStart * 20.0f) : 0.0f;
                fpPoseLayer.replaceAnimationWithFade(actualFade, targetAnimFp, startTicks);
            }
        } else {
            if (fpPoseLayer.getCurrentPoseAnim() != null) {
                fpPoseLayer.setCurrentPoseAnim(null);
                fpPoseLayer.setFirstPersonMode(FirstPersonMode.NONE);
                fpPoseLayer.stop();
            }
        }
    }

    // ─── Watchdog: Cleanup Orphaned Layers ─────────────────────────────────────
    //
    // Safety net that runs every tick. Detects layers that are still isActive()
    // but have no real animation (currentAnim == null — set by cancelLayerSafe).
    // During the idle.json fade-out period (~7 ticks), the controller stays active
    // and its modifiers/FirstPersonConfig persist. This method ensures those
    // properties are cleaned up even if the cancel was interrupted by a new input.

    private static void sanitizeOrphanedLayers(AbstractClientPlayer player) {
        // ACTION_LAYER: Should only be active during bash, charge, or ground slam
        var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
        if (actionLayer instanceof HnSPlayerActionController actCtrl && actCtrl.isActive()) {
            if (actCtrl.currentAnim == null) {
                actCtrl.stepOrphanedFadeOut();
            } else if (actCtrl.currentAnim.getPath().contains("charge") && !CombatHelper.isChargingAttack(player)) {
                Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);
            }
        }

        // DEFENSE_LAYER: Should only be active while parrying
        var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);
        if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
            defCtrl.stepOrphanedFadeOut();
        }

        // ATTACK_LAYER: Should only be active during attack cooldown
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController atkCtrl && player == Minecraft.getInstance().player) {
            ClientCombatState state = ComboManager.getState(player);
            if (state.currentMoveId == null && state.attackSlowdownTicks <= 0) {
                atkCtrl.stepOrphanedFadeOut();
            }
        }

        // PARKOUR_LAYER: Should only be active during dodge/roll/dash
        var parkourLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.PARKOUR_LAYER);
        if (parkourLayer instanceof HnSPlayerParkourController pkCtrl) {
            pkCtrl.stepOrphanedFadeOut();
        }
    }

    private static boolean isLayerActiveForOverride(AbstractClientPlayer player, ResourceLocation layerId) {
        if (player == null || layerId == null) {
            return false;
        }
        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, layerId);
        if (!(layer instanceof PlayerAnimationController ctrl) || !ctrl.isActive()) {
            return false;
        }
        if (ctrl instanceof HnSPlayerActionController actCtrl) {
            return actCtrl.currentAnim != null && !actCtrl.currentAnim.getPath().equals("idle");
        }
        return true;
    }

    /**
     * Checks if solid ground (collider) is within the specified distance directly below the player's feet.
     */
    private static boolean isGroundNear(Player player, double distance) {
        if (player.level() == null) return true;
        Vec3 feetPos = player.position();
        Vec3 checkPos = feetPos.subtract(0, distance, 0);
        HitResult hit = player.level().clip(new ClipContext(feetPos, checkPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() != HitResult.Type.MISS;
    }

    private static float computeJumpTakeoffSpeed(Player player) {
        float baseStrength = player.getAttributes().hasAttribute(Attributes.JUMP_STRENGTH)
                ? (float) player.getAttributeValue(Attributes.JUMP_STRENGTH)
                : 0.42f;
        var jumpEffect = player.getEffect(MobEffects.JUMP);
        int jumpBoostLevel = jumpEffect != null ? jumpEffect.getAmplifier() + 1 : 0;
        return CombatHelper.computeJumpTakeoffSpeed(baseStrength, jumpBoostLevel);
    }

    /**
     * Resolves an explicitly configured {@code onItemUse} animation from the currently used item
     * (mainhand or offhand), returning {@code null} when none is configured or the animation asset
     * is not loaded so callers fall back cleanly to the vanilla pose.
     *
     * @param player        The player currently using an item.
     * @param isFirstPerson Whether the first-person variant should be resolved.
     * @return The animation ID if configured and loaded, otherwise {@code null}.
     */
    @Nullable
    private static String resolveItemUseAnimation(Player player, boolean isFirstPerson) {
        ItemStack useItem = player.getUseItem();
        if (useItem.isEmpty()) {
            return null;
        }
        CombatItem useStats = ItemHelper.resolveScriptStats(useItem, player);
        if (useStats == null || useStats.stances == null || useStats.stances.onItemUse == null) {
            return null;
        }
        String anim = useStats.stances.getExplicitOnItemUse(player, isFirstPerson);
        if (anim == null || anim.isBlank() || anim.equals("idle")) {
            return null;
        }
        ResourceLocation animLoc = parseAnimationLocation(anim);
        return animLoc != null && PlayerAnimResources.hasAnimation(animLoc) ? anim : null;
    }

    @Nullable
    private static ResourceLocation parseAnimationLocation(@Nullable String animPath) {
        if (animPath == null || animPath.isBlank()) {
            return null;
        }
        return animPath.contains(":")
                ? ResourceLocation.parse(animPath)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, animPath);
    }
}
