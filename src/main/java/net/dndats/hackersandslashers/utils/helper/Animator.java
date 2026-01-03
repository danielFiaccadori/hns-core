package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.helper.AnimationHelper;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.tooltips.WeaponCategoryVerifier;
import net.dndats.hackersandslashers.utils.ClientTickScheduler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import static net.dndats.api.animations.PlayerAnimator.ATTACK_LAYER;

@OnlyIn(Dist.CLIENT)
public class Animator {

    private static void playAnimation(Player player, String animationKey, float speed) {
        AnimationHelper.playAnimation(player, animationKey, speed);
    }

    public static void cancelAnimation(Player player) {
        AnimationHelper.cancelAnimation(player);
    }

    public static void startBlockingAnimation(Player player) {
        playAnimation(player, getAnimationString(player), 1);
        ClientTickScheduler.scheduleIf(() -> {
            if (ModKeybinds.PARRY.isDown() && PlayerHelper.isParrying(player)) {
                if (!isAnimationPlaying(player)) {
                    playAnimation(player, getAnimationString(player), 1);
                }
            }
        }, 5, () -> Minecraft.getInstance().level != null);
    }

    public static boolean isAnimationPlaying(Player player) {
        PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, ATTACK_LAYER);
        return controller != null && controller.getCurrentRawAnimation() != null;
    }

    private static String getAnimationString(Player player) {
        String weaponCategory = WeaponCategoryVerifier.getUsingSwordParryAnimation(player.getMainHandItem());
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offHand = player.getOffhandItem();

        if (ItemHelper.isParryItem(mainHand) && ItemHelper.isParryItem(offHand)) {
            return "hackersandslashers:" + weaponCategory + "_dh";
        } else if (ItemHelper.isParryItem(mainHand)) {
            return "hackersandslashers:" + weaponCategory + "_oh";
        } else {
            return "hackersandslashers:" + weaponCategory + "_oh";
        }
    }

    public static void playDodgeAnimation(Player player) {
        if (PlayerHelper.isParrying(player)) {
            playAnimation(player, "dash_front", 1);
        } else {
            playAnimation(player, "roll_front", 1);
        }
    }

    public static void playParryAnimation(Player player) {
        startBlockingAnimation(player);
    }

    public static void playBashAnimation(Player player) {
        if (player.getMainHandItem().getItem() instanceof ShieldItem) {
            playAnimation(player, "hackersandslashers:bash_generic_rh", 1);
        } else {
            playAnimation(player, "hackersandslashers:bash_generic_lh", 1);
        }
    }

}
