package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.HnSPlayerAttackController;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.StancesData;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.minecraft.core.registries.BuiltInRegistries;

import javax.annotation.Nullable;

import static net.dndats.api.animations.PlayerAnimator.ACTION_LAYER;
import static net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER;
import static net.dndats.api.animations.PlayerAnimator.DEFENSE_LAYER;

/**
 * Client-side animation utility helper for triggering combat, defense, and parkour animations.
 */
@OnlyIn(Dist.CLIENT)
public class Animator {

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        AnimationHelper.playAnimation(player, animationKey, speed, shouldMirror);
    }

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror, @Nullable ResourceLocation explicitLayer) {
        AnimationHelper.playAnimation(player, animationKey, speed, shouldMirror, explicitLayer);
    }

    public static void playActionAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        AnimationHelper.playAnimation(player, animationKey, speed, shouldMirror, ACTION_LAYER);
    }

    public static void playAttackAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        AnimationHelper.playAnimation(player, animationKey, speed, shouldMirror, ATTACK_LAYER);
    }

    /**
     * Sets the playback speed of the active attack animation dynamically.
     *
     * @param player The client player.
     * @param speed The target animation playback speed.
     */
    public static void setAttackAnimationSpeed(Player player, float speed) {
        if (!(player instanceof AbstractClientPlayer clientPlayer)) return;
        var controller = PlayerAnimationAccess.getPlayerAnimationLayer(clientPlayer, ATTACK_LAYER);
        if (controller instanceof HnSPlayerAttackController animCtrl) {
            animCtrl.speedModifier.setDynamicSpeed(speed);
        }
    }

    public static void cancelAnimation(Player player, @Nullable ResourceLocation layerId) {
        AnimationHelper.cancelAnimation(player, layerId);
    }

    public static boolean isAttackAnimationPlaying(Player player) {
        PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, ATTACK_LAYER);
        return controller != null && controller.getCurrentRawAnimation() != null;
    }

    public static boolean isDefenseAnimationPlaying(Player player) {
        PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, DEFENSE_LAYER);
        return controller != null && controller.getCurrentRawAnimation() != null;
    }

    public static String getParryAnimationString(Player player) {
        WeaponStatOverride override = WeaponStatOverrideLoader.INSTANCE.getOverride(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()));
        if (override == null) override = ItemHelper.resolvePresetStats(player.getMainHandItem());
        if (override != null && override.stances != null) {
            boolean isFirstPerson = Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (isFirstPerson) {
                String fpParry = override.stances.getExplicitOnParry(player, true);
                if (fpParry != null) {
                    return fpParry;
                }
            }
            return override.stances.getOnParry(player, false);
        }
        return null;
    }

    public static void playBreakFreeAnimation(Player player) {
        playAnimation(player, "break_free", 1, false);
    }

    public static void playSheatheAnimation(Player player, String sheatheAnimationId) {
        playAnimation(player, sheatheAnimationId, 1, false);
    }

    public static void playDashAnimation(Player player) {
        StancesData stances = ItemHelper.getStances(player.getMainHandItem());
        boolean inAir = !player.onGround();
        String anim = "dash";
        if (stances != null) {
            if (inAir && stances.getOnAirDash(player) != null) anim = stances.getOnAirDash(player);
            else if (stances.getOnDash(player) != null) anim = stances.getOnDash(player);
        }
        playAnimation(player, anim, 1, false);
    }

    public static void playRollAnimation(Player player, boolean isGoingBackwards) {
        StancesData stances = ItemHelper.getStances(player.getMainHandItem());
        boolean inAir = !player.onGround();
        String defaultRoll = isGoingBackwards ? "roll_back" : "roll_front";
        String anim = defaultRoll;
        if (stances != null) {
            if (inAir && stances.getOnAirRoll(player) != null) anim = stances.getOnAirRoll(player);
            else if (stances.getOnRoll(player) != null) anim = stances.getOnRoll(player);
        }
        playAnimation(player, anim, 1, false);
    }

    public static void playDodgeAnimation(Player player, boolean isGoingBackwards) {
        if (PlayerHelper.isParrying(player)) {
            playDashAnimation(player);
        } else {
            playRollAnimation(player, isGoingBackwards);
        }
    }

    public static void playPowerAttackChargeAnimation(Player player, String chargeAnimationId, boolean shouldMirror) {
        startPowerAttackChargingAnimation(player, chargeAnimationId, shouldMirror);
    }

    public static void playParryAnimation(Player player) {
        startBlockingAnimation(player);
    }

    public static void playBashAnimation(Player player) {
        StancesData offhandStances = ItemHelper.getStances(player.getOffhandItem());
        StancesData mainhandStances = ItemHelper.getStances(player.getMainHandItem());

        String anim = "hackersandslashers:bash"; // fallback
        if (offhandStances != null && offhandStances.getOnBash(player) != null) {
            anim = offhandStances.getOnBash(player);
        } else if (mainhandStances != null && mainhandStances.getOnBash(player) != null) {
            anim = mainhandStances.getOnBash(player);
        }

        playAnimation(player, anim, 1, false);
    }

    // Helper

    private static void startPowerAttackChargingAnimation(Player player, String chargeAnimationId, boolean shouldMirror) {
        playAnimation(player, chargeAnimationId, 1, shouldMirror);

        ClientTickScheduler.scheduleIf(() -> {
            if (Minecraft.getInstance().options.keyAttack.isDown() && ComboManager.isChargingPowerAttack(player)) {
                if (!isAttackAnimationPlaying(player)) {
                    playAnimation(player, chargeAnimationId, 1, shouldMirror);
                }
            }
        }, 5, () -> Minecraft.getInstance().level != null);
    }

    private static void startBlockingAnimation(Player player) {
        playAnimation(player, getParryAnimationString(player), 1, false);
        ClientTickScheduler.scheduleIf(() -> {
            if (ModKeybinds.PARRY.isDown() && PlayerHelper.isParrying(player)) {
                if (!isDefenseAnimationPlaying(player)) {
                    playAnimation(player, getParryAnimationString(player), 1, false);
                }
            }
        }, 5, () -> Minecraft.getInstance().level != null);
    }

}
