package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.datapacks.enums.WeaponStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

import static net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER;
import static net.dndats.api.animations.PlayerAnimator.DEFENSE_LAYER;

@OnlyIn(Dist.CLIENT)
public class Animator {

    public static void playAnimation(Player player, String animationKey, float speed, boolean shouldMirror) {
        AnimationHelper.playAnimation(player, animationKey, speed, shouldMirror);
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

    private static String getParryAnimationString(Player player) {
        var override = net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader.INSTANCE.getOverride(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()));
        if (override == null) override = net.dndats.hackersandslashers.utils.helper.ItemHelper.resolvePresetStats(player.getMainHandItem());
        String weaponCategory = override != null && override.stances != null ? override.stances.getOnParry(player, false) : null;
        if (weaponCategory == null) return null;
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        if (ItemHelper.isParryItem(mainHand) && ItemHelper.isParryItem(offHand)) {
            return weaponCategory + "_dh";
        } else if (ItemHelper.isParryItem(mainHand)) {
            return weaponCategory + "_oh";
        } else {
            return weaponCategory + "_oh";
        }
    }

    public static void playBreakFreeAnimation(Player player) {
        playAnimation(player, "break_free", 1, false);
    }

    public static void playSheatheAnimation(Player player, String sheatheAnimationId) {
        playAnimation(player, sheatheAnimationId, 1, false);
    }

    public static void playDashAnimation(Player player) {
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData stances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());
        boolean inAir = !player.onGround();
        String anim = "dash";
        if (stances != null) {
            if (inAir && stances.getOnAirDash(player) != null) anim = stances.getOnAirDash(player);
            else if (stances.getOnDash(player) != null) anim = stances.getOnDash(player);
        }
        playAnimation(player, anim, 1, false);
    }

    public static void playRollAnimation(Player player, boolean isGoingBackwards) {
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData stances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());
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
        boolean isTwoHanded = net.dndats.hackersandslashers.utils.helper.ItemHelper.getHandedness(player.getMainHandItem()) == net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness.TWO_HANDED;
        
        if (PlayerHelper.isParrying(player) || isTwoHanded) {
            playDashAnimation(player);
        } else {
            playRollAnimation(player, isGoingBackwards);
        }
    }

    public static void playPowerAttackChargeAnimation(Player player, String chargeAnimationId) {
        startPowerAttackChargingAnimation(player, chargeAnimationId);
    }

    public static void playParryAnimation(Player player) {
        startBlockingAnimation(player);
    }

    public static void playBashAnimation(Player player) {
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData offhandStances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getOffhandItem());
        net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.WeaponStancesData mainhandStances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());

        String anim = "hackersandslashers:bash"; // fallback
        if (offhandStances != null && offhandStances.getOnBash(player) != null) {
            anim = offhandStances.getOnBash(player);
        } else if (mainhandStances != null && mainhandStances.getOnBash(player) != null) {
            anim = mainhandStances.getOnBash(player);
        }

        playAnimation(player, anim, 1, false);
    }

    // Helper

    private static void startPowerAttackChargingAnimation(Player player, String chargeAnimationId) {
        playAnimation(player, chargeAnimationId, 1, false);

        ClientTickScheduler.scheduleIf(() -> {
            if (Minecraft.getInstance().options.keyAttack.isDown() && net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager.isChargingPowerAttack(player)) {
                if (!isAttackAnimationPlaying(player)) {
                    playAnimation(player, chargeAnimationId, 1, false);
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
