package net.dndats.hackersandslashers.impl.combat.mechanics.ultimate;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketStyleSync;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUltimateStateSync;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.events.EventPhase;
import net.dndats.hackersandslashers.scripting.loaders.UltimateLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class UltimateManager {

    public static class ActiveUltimate {
        private final ResourceLocation id;
        private final UltimateAbility ability;
        private int remainingTicks;

        public ActiveUltimate(ResourceLocation id, UltimateAbility ability, int durationTicks) {
            this.id = id;
            this.ability = ability;
            this.remainingTicks = durationTicks;
        }

        public ResourceLocation getId() {
            return id;
        }

        public UltimateAbility getAbility() {
            return ability;
        }

        public int getRemainingTicks() {
            return remainingTicks;
        }

        public void decrementTicks() {
            this.remainingTicks--;
        }
    }

    private static final Map<UUID, Integer> LAST_SELECTED_SLOTS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveUltimate> ACTIVE_ULTIMATES = new ConcurrentHashMap<>();

    private static final int DECAY_DELAY_TICKS = 200; // 10 seconds
    private static final int DECAY_RATE_TICKS = 10;   // Lose style every half second when decaying
    private static byte clientStylePoints = 0;
    
    // Client-side animation fields
    private static long lastStyleGainTime = 0;
    private static boolean isAnimatingBounce = false;

    public static final boolean IS_ULTIMATE_SYSTEM_ENABLED = true; // TODO: Re-enable ultimate system here

    public static byte getStylePoints(Player player) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED) return 0;
        
        if (player.level().isClientSide()) {
            return clientStylePoints;
        }
        return player.getData(ModDataAttachments.STYLE_POINTS);
    }

    public static void setStylePoints(Player player, byte points) {
        if (!IS_ULTIMATE_SYSTEM_ENABLED) points = 0;
        
        byte clamped = (byte) Math.max(0, Math.min(100, points));
        
        if (!player.level().isClientSide()) {
            player.setData(ModDataAttachments.STYLE_POINTS, clamped);
            if (player instanceof ServerPlayer serverPlayer) {
                PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketStyleSync(clamped));
            }
        } else {
            setClientStylePoints(clamped);
        }
    }

    public static void setClientStylePoints(byte points) {
        clientStylePoints = points;
    }

    /**
     * Checks if the player changed their active hotbar slot, resetting style if so.
     *
     * @param player The player to check.
     */
    public static void checkWeaponSlotChange(Player player) {
        if (player.level().isClientSide()) return;

        int currentSlot = player.getInventory().selected;
        Integer lastSlot = LAST_SELECTED_SLOTS.put(player.getUUID(), currentSlot);
        if (lastSlot != null && lastSlot != currentSlot) {
            resetStyle(player);
        }
    }

    /**
     * Resets style points to 0 and deactivates any active ultimate stance/state.
     *
     * @param player The player whose style is being reset.
     */
    public static void resetStyle(Player player) {
        if (getStylePoints(player) > 0) {
            setStylePoints(player, (byte) 0);
        }
        FightStyleManager.clearRedirectedStyle(player);
        if (isUltimateActive(player)) {
            ActiveUltimate active = ACTIVE_ULTIMATES.remove(player.getUUID());
            if (active != null && active.ability != null) {
                CombatEventDispatcher.dispatchScriptableObject(
                        player,
                        null,
                        player.getMainHandItem(),
                        active.ability,
                        "ultimate_" + active.ability.getId(),
                        CombatEventRegistry.ABILITY,
                        EventPhase.POST
                );
            }
            setUltimateState(player, false);
        }
    }

    /**
     * Cleans up player memory tracking on logout.
     *
     * @param uuid The player UUID.
     */
    public static void clearPlayer(UUID uuid) {
        LAST_SELECTED_SLOTS.remove(uuid);
        ACTIVE_ULTIMATES.remove(uuid);
        FightStyleManager.clearPlayer(uuid);
    }

    public static void onCombatEngaged(Player player) {
        if (!player.level().isClientSide()) {
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
        }
    }

    public static void tickStyleDecay(Player player) {
        if (player.level().isClientSide()) return;
        if (isUltimateActive(player)) return;

        int timer = player.getData(ModDataAttachments.STYLE_COMBAT_TIMER);
        byte currentStyle = getStylePoints(player);

        if (currentStyle > 0) {
            timer++;
            
            if (timer >= DECAY_DELAY_TICKS) {
                // Time to decay
                if ((timer - DECAY_DELAY_TICKS) % DECAY_RATE_TICKS == 0) {
                    setStylePoints(player, (byte) (currentStyle - 1));
                }
            }
            player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, timer);
        } else {
            // Reset timer if we have no style to prevent overflow or unnecessary counting
            if (timer > 0) {
                player.setData(ModDataAttachments.STYLE_COMBAT_TIMER, 0);
            }
        }
    }

    /**
     * Ticks the active ultimate ability lifecycle for a player, decrementing duration
     * and triggering DURING and POST combat event phases.
     *
     * @param player The player to tick.
     */
    public static void tickActiveUltimate(Player player) {
        if (player.level().isClientSide()) return;
        if (!isUltimateActive(player)) return;

        ActiveUltimate active = ACTIVE_ULTIMATES.get(player.getUUID());
        if (active != null) {
            CombatEventDispatcher.dispatchScriptableObject(
                    player,
                    null,
                    player.getMainHandItem(),
                    active.ability,
                    "ultimate_" + active.ability.getId(),
                    CombatEventRegistry.ABILITY,
                    EventPhase.DURING
            );

            if (active.remainingTicks > 0) {
                active.remainingTicks--;
                if (active.remainingTicks <= 0) {
                    endActiveUltimate(player, active);
                }
            }
        }
    }

    /**
     * Ends an active ultimate, dispatching POST events and clearing state.
     *
     * @param player The acting player.
     * @param active The active ultimate instance.
     */
    public static void endActiveUltimate(Player player, ActiveUltimate active) {
        if (active == null) {
            active = ACTIVE_ULTIMATES.remove(player.getUUID());
        } else {
            ACTIVE_ULTIMATES.remove(player.getUUID(), active);
        }

        if (active != null && active.ability != null) {
            CombatEventDispatcher.dispatchScriptableObject(
                    player,
                    null,
                    player.getMainHandItem(),
                    active.ability,
                    "ultimate_" + active.ability.getId(),
                    CombatEventRegistry.ABILITY,
                    EventPhase.POST
            );
        }
        FightStyleManager.clearRedirectedStyle(player);
        setUltimateState(player, false);
    }

    public static void consumeStyle(Player player) {
        if (player.level().isClientSide()) return;
        if (isUltimateActive(player)) return;

        ItemStack weapon = player.getMainHandItem();
        CombatItem combatItem = ItemHelper.resolveScriptStats(weapon, player);
        UltimateAbility ult = null;

        if (combatItem != null && combatItem.ultimateId != null) {
            ult = UltimateLoader.INSTANCE.getUltimate(combatItem.ultimateId);
        }

        if (ult != null) {
            int required = ult.getRequiredStylePoints();
            if (getStylePoints(player) >= required) {
                if (ult.isConsumeAllStyle()) {
                    setStylePoints(player, (byte) 0);
                } else {
                    setStylePoints(player, (byte) (getStylePoints(player) - required));
                }

                if (ult.getDurationTicks() <= 0) {
                    // Instant cast ultimate
                    CombatEventDispatcher.dispatchScriptableObject(
                            player,
                            null,
                            weapon,
                            ult,
                            "ultimate_" + ult.getId(),
                            CombatEventRegistry.ABILITY,
                            EventPhase.PRE
                    );
                    CombatEventDispatcher.dispatchScriptableObject(
                            player,
                            null,
                            weapon,
                            ult,
                            "ultimate_" + ult.getId(),
                            CombatEventRegistry.ABILITY,
                            EventPhase.POST
                    );
                    setUltimateState(player, false);
                } else {
                    setUltimateState(player, true);
                    ActiveUltimate active = new ActiveUltimate(combatItem.ultimateId, ult, ult.getDurationTicks());
                    ACTIVE_ULTIMATES.put(player.getUUID(), active);

                    CombatEventDispatcher.dispatchScriptableObject(
                            player,
                            null,
                            weapon,
                            ult,
                            "ultimate_" + ult.getId(),
                            CombatEventRegistry.ABILITY,
                            EventPhase.PRE
                    );
                }
            }
        } else {
            // Default / legacy ultimate when no scriptable ultimate is bound
            if (getStylePoints(player) >= 100) {
                setUltimateState(player, true);
            }
        }
    }

    public static UltimateAbility getActiveUltimate(Player player) {
        ActiveUltimate active = ACTIVE_ULTIMATES.get(player.getUUID());
        return active != null ? active.ability : null;
    }

    public static boolean isEnergyDecayFrozen(Player player) {
        if (!isUltimateActive(player)) return false;
        ActiveUltimate active = ACTIVE_ULTIMATES.get(player.getUUID());
        return active != null && active.ability != null && active.ability.isFreezeEnergyDecay();
    }

    public static void setUltimateState(Player player, boolean active) {
        boolean wasActive = isUltimateActive(player);
        player.setData(ModDataAttachments.IS_ULTIMATE_ACTIVE, active);
        
        if (active && !wasActive) {
            PlayerHelper.setComboIndex(player, 0);
        }

        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketUltimateStateSync(active));
        }
    }

    public static boolean isUltimateActive(Player player) {
        return player.getData(ModDataAttachments.IS_ULTIMATE_ACTIVE);
    }

    public static void triggerBounceAnimation() {
        lastStyleGainTime = System.currentTimeMillis();
        isAnimatingBounce = true;
    }
    
    public static long getLastStyleGainTime() {
        return lastStyleGainTime;
    }
    
    public static boolean isAnimatingBounce() {
        if (!isAnimatingBounce) return false;
        if (System.currentTimeMillis() - lastStyleGainTime > 300) {
            isAnimatingBounce = false;
            return false;
        }
        return true;
    }
    
    public static void stopBounceAnimation() {
        isAnimatingBounce = false;
    }
}
