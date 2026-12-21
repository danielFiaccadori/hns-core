package net.dndats.hackersandslashers.impl.combat.mechanics.unarmed;

import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UnarmedCombatManager {

    private static final String PUNCH_ANIMATION = "hackersandslashers:hnsattack_punch";
    private static final String PUNCH_SWING_SOUND = "hackersandslashers:punch_swing";

    private static final Map<UUID, Boolean> NEXT_LEFT_HAND = new ConcurrentHashMap<>();
    private static volatile UUID pendingVanillaSwingSuppressionPlayer = null;

    private UnarmedCombatManager() {
    }

    public static boolean isEligibleForBareHandPunch(@Nullable Player player, @Nullable HitResult hitResult) {
        if (player == null || !player.getMainHandItem().isEmpty()) {
            return false;
        }
        if (ItemHelper.canComboSystemHandleAttack(player)) {
            return false;
        }
        if (player.isUsingItem()
                || PlayerHelper.isGuarding(player)
                || PlayerHelper.isParrying(player)
                || CombatHelper.isPerformingDodge(player)
                || player.hasEffect(ModMobEffects.STAGGER)) {
            return false;
        }
        if (hitResult != null) {
            if (hitResult.getType() == HitResult.Type.BLOCK) {
                return false;
            }
            if (hitResult instanceof EntityHitResult entityHit
                    && EntityHelper.isDecorativeOrNonCombatEntity(entityHit.getEntity())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Resolves whether the next bare-hand punch uses the left arm and toggles alternation
     * when the offhand is empty. Falls back to the right arm when the offhand holds an item.
     */
    public static boolean consumeNextPunchIsLeft(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        if (!player.getOffhandItem().isEmpty()) {
            NEXT_LEFT_HAND.put(player.getUUID(), false);
            return false;
        }
        UUID id = player.getUUID();
        boolean useLeft = NEXT_LEFT_HAND.getOrDefault(id, false);
        NEXT_LEFT_HAND.put(id, !useLeft);
        return useLeft;
    }

    public static void handleClientStartAttack(@Nullable Player player, @Nullable HitResult hitResult) {
        if (!isEligibleForBareHandPunch(player, hitResult)) {
            return;
        }
        boolean useLeft = consumeNextPunchIsLeft(player);
        // Unmirrored hnsattack_punch strikes with left_arm; mirror it for right-hand punches.
        boolean shouldMirror = !useLeft;

        pendingVanillaSwingSuppressionPlayer = player.getUUID();
        Animator.playAttackAnimation(player, PUNCH_ANIMATION, 1.0f, shouldMirror);

        float pitch = 1.0f + (player.getRandom().nextFloat() - 0.5f) * 0.2f;
        PlayerHelper.playSoundById(player, PUNCH_SWING_SOUND, 0.75f, pitch);
    }

    public static boolean consumeVanillaSwingSuppression(@Nullable Player player) {
        if (player == null || pendingVanillaSwingSuppressionPlayer == null) {
            return false;
        }
        if (pendingVanillaSwingSuppressionPlayer.equals(player.getUUID())) {
            pendingVanillaSwingSuppressionPlayer = null;
            return true;
        }
        return false;
    }

    public static void clearPlayer(@Nullable UUID uuid) {
        if (uuid != null) {
            NEXT_LEFT_HAND.remove(uuid);
            if (uuid.equals(pendingVanillaSwingSuppressionPlayer)) {
                pendingVanillaSwingSuppressionPlayer = null;
            }
        }
    }
}
