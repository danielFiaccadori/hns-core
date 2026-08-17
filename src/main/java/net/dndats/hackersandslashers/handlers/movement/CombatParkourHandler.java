package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour.CombatParkourManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class CombatParkourHandler {

    @SubscribeEvent
    public static void handleDodgeBehavior(LivingIncomingDamageEvent event) {
        try {
            CombatParkourManager.dodgeBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
    public static class Client {

        private static boolean wasJumping = false;
        private static boolean wasWDown = false;
        private static boolean wasADown = false;
        private static boolean wasSDown = false;
        private static boolean wasDDown = false;

        private static int lastWReleaseTick = -100;
        private static int lastAReleaseTick = -100;
        private static int lastSReleaseTick = -100;
        private static int lastDReleaseTick = -100;

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Pre event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            // Tick cooldowns and states in Manager
            CombatParkourManager.tickCooldowns();
            CombatParkourManager.tickState(player);

            // -- Parkour Logic (Vault / Kick-off) --
            boolean isJumping = Minecraft.getInstance().options.keyJump.isDown();
            boolean justPressedJump = isJumping && !wasJumping;
            wasJumping = isJumping;

            if (!player.onGround() && justPressedJump && CombatParkourManager.getParkourCooldown() == 0 && !player.isBlocking() && !PlayerHelper.isParrying(player)) {
                AABB searchBox = player.getBoundingBox().inflate(1.25);
                List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

                if (!entities.isEmpty()) {
                    LivingEntity target = entities.get(0);

                    boolean isMoveBackwardDown = Minecraft.getInstance().options.keyDown.isDown();
                    boolean isTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
                    boolean hasShield = player.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem;

                    if (!isTwoHanded && !hasShield) {
                        if (isMoveBackwardDown) {
                            if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.KICK_OFF)) {
                                CombatParkourManager.performKickOff(player, target);
                                CombatParkourManager.setParkourCooldown(5);
                            }
                        } else {
                            if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.VAULT)) {
                                CombatParkourManager.performVault(player, target);
                                CombatParkourManager.setParkourCooldown(5);
                            }
                        }
                    }
                }
            }

            // -- Dodge Logic (Alt = Roll) --
            if (ModKeybinds.DODGE.consumeClick()) {
                tryTriggerRoll(player);
            }

            // -- Dash Logic (Double Tap W, A, S, D) --
            int currentTick = player.tickCount;
            boolean isWDown = Minecraft.getInstance().options.keyUp.isDown();
            boolean isADown = Minecraft.getInstance().options.keyLeft.isDown();
            boolean isSDown = Minecraft.getInstance().options.keyDown.isDown();
            boolean isDDown = Minecraft.getInstance().options.keyRight.isDown();

            if (!isWDown && wasWDown) {
                lastWReleaseTick = currentTick;
            }
            if (isWDown && !wasWDown) {
                if (currentTick - lastWReleaseTick <= 7) {
                    tryTriggerDash(player);
                    lastWReleaseTick = -100; // Consume the double tap
                }
            }

            if (!isADown && wasADown) {
                lastAReleaseTick = currentTick;
            }
            if (isADown && !wasADown) {
                if (currentTick - lastAReleaseTick <= 7) {
                    tryTriggerDash(player);
                    lastAReleaseTick = -100;
                }
            }

            if (!isSDown && wasSDown) {
                lastSReleaseTick = currentTick;
            }
            if (isSDown && !wasSDown) {
                if (currentTick - lastSReleaseTick <= 7) {
                    tryTriggerDash(player);
                    lastSReleaseTick = -100;
                }
            }

            if (!isDDown && wasDDown) {
                lastDReleaseTick = currentTick;
            }
            if (isDDown && !wasDDown) {
                if (currentTick - lastDReleaseTick <= 7) {
                    tryTriggerDash(player);
                    lastDReleaseTick = -100;
                }
            }

            wasWDown = isWDown;
            wasADown = isADown;
            wasSDown = isSDown;
            wasDDown = isDDown;
        }

        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            ClientCombatState state = ComboManager.getState(player);

            // Reset aerial action charges when landing
            if (player.onGround()) {
                state.hasPerformedAirRoll = false;
                state.hasPerformedAirDash = false;
            }
        }

        private static void tryTriggerRoll(LocalPlayer player) {
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canRoll(player)) {
                if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.ROLL)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerRoll(player);
                }
            }
        }

        private static void tryTriggerDash(LocalPlayer player) {
            if (player.isCrouching()) return;
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canDash(player)) {
                if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.DASH)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerDash(player);
                }
            }
        }
    }
}
