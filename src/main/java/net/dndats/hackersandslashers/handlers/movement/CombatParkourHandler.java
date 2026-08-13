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
                AABB searchBox = player.getBoundingBox().inflate(1.0);
                List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

                if (!entities.isEmpty()) {
                    LivingEntity target = entities.get(0);
                    
                    ClientCombatState state = ComboManager.getState(player);
                    boolean isShiftActive = state.isShiftBufferActive || Minecraft.getInstance().options.keyShift.isDown();
                    boolean isTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
                    
                    if (isShiftActive) {
                        if (!isTwoHanded) {
                            CombatParkourManager.performKickOff(player, target);
                            state.isShiftBufferActive = false;
                            state.shiftPressTick = -1;
                            CombatParkourManager.setParkourCooldown(15);
                        }
                    } else {
                        CombatParkourManager.performVault(player, target);
                        CombatParkourManager.setParkourCooldown(15);
                    }
                }
            }

            // -- Dodge Logic --
            if (ModKeybinds.DODGE.consumeClick()) { // Alt Key
                ClientCombatState state = ComboManager.getState(player);
                
                if (state.isShiftBufferActive || Minecraft.getInstance().options.keyShift.isDown()) {
                    // Shift + Alt -> Roll / Air Roll
                    tryTriggerRoll(player, state);
                } else {
                    // Alt -> Dash / Air Dash
                    tryTriggerDash(player);
                }
            }
        }

        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;
            
            ClientCombatState state = ComboManager.getState(player);
            
            if (player.onGround()) {
                state.hasPerformedAirRoll = false;
                state.hasPerformedAirDash = false;
            }

            boolean isShiftDown = Minecraft.getInstance().options.keyShift.isDown();
            
            if (isShiftDown) {
                if (state.shiftPressTick == -1) {
                    state.shiftPressTick = player.tickCount;
                    state.isShiftBufferActive = true;
                }
                
                if (state.isShiftBufferActive) {
                    if (player.tickCount - state.shiftPressTick <= 3) {
                        event.getInput().shiftKeyDown = false; // Block sneak
                    } else {
                        state.isShiftBufferActive = false; // Buffer expired
                    }
                }
            } else {
                if (state.shiftPressTick != -1 && state.isShiftBufferActive) {
                    // Tapped shift
                    tryTriggerRoll(player, state);
                }
                state.shiftPressTick = -1;
                state.isShiftBufferActive = false;
            }
        }

        private static void tryTriggerRoll(LocalPlayer player, ClientCombatState state) {
            if (CombatParkourManager.getDodgeCooldown() >= 20 && CombatParkourManager.canRoll(player)) {
                if (EnergyHelper.tryConsume(player, 10)) {
                    CombatParkourManager.setDodgeCooldown(0);
                    CombatParkourManager.triggerRoll(player);
                    
                    state.isShiftBufferActive = false;
                    state.shiftPressTick = -1;
                }
            }
        }

        private static void tryTriggerDash(LocalPlayer player) {
            if (CombatParkourManager.getDodgeCooldown() >= 20 && CombatParkourManager.canDash(player)) {
                if (EnergyHelper.tryConsume(player, 5)) {
                    CombatParkourManager.setDodgeCooldown(0);
                    CombatParkourManager.triggerDash(player);
                }
            }
        }
    }
}
