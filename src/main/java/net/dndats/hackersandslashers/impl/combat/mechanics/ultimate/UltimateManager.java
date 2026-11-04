package net.dndats.hackersandslashers.impl.combat.mechanics.ultimate;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketStyleSync;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketUltimateStateSync;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

public class UltimateManager {

    private static final int DECAY_DELAY_TICKS = 200; // 10 seconds
    private static final int DECAY_RATE_TICKS = 10;   // Lose style every half second when decaying
    private static byte clientStylePoints = 0;
    
    // Client-side animation fields
    private static long lastStyleGainTime = 0;
    private static boolean isAnimatingBounce = false;

    public static final boolean IS_ULTIMATE_SYSTEM_ENABLED = false; // TODO: Re-enable ultimate system here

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
        if (points > clientStylePoints && (points / 20 > clientStylePoints / 20)) {
            triggerBounceAnimation();
        }
        clientStylePoints = points;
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

    public static void consumeStyle(Player player) {
        if (getStylePoints(player) >= 100 && !isUltimateActive(player)) {
            setUltimateState(player, true);
            executeUltimate(player);
        }
    }

    public static void setUltimateState(Player player, boolean active) {
        boolean wasActive = isUltimateActive(player);
        player.setData(ModDataAttachments.IS_ULTIMATE_ACTIVE, active);
        
        if (active && !wasActive) {
            PlayerHelper.setComboIndex(player, 0);
        }
        

        if (player.level().isClientSide() && wasActive != active) {
            StancesData stances = ItemHelper.getStances(player.getMainHandItem());
            if (stances != null && !stances.onUltimateStance.isEmpty()) {
                if (active && stances.onUltimateStance.containsKey("onUltimateStanceActivate")) {
                    Animator.playAnimation(player, stances.onUltimateStance.get("onUltimateStanceActivate").get(false), 1.0f, false);
                } else if (!active && stances.onUltimateStance.containsKey("onUltimateStanceDeactivate")) {
                    Animator.playAnimation(player, stances.onUltimateStance.get("onUltimateStanceDeactivate").get(false), 1.0f, false);
                }
            }
        }

        if (!player.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketUltimateStateSync(active));
        }
    }

    public static boolean isUltimateActive(Player player) {
        return player.getData(ModDataAttachments.IS_ULTIMATE_ACTIVE);
    }

    private static void executeUltimate(Player player) {
        // Sound is now handled by animation keyframes via AnimationSoundModifier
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
