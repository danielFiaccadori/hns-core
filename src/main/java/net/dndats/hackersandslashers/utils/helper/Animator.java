package net.dndats.hackersandslashers.utils.helper;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import net.dndats.api.animations.PlayerAnimator;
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
import net.neoforged.fml.ModList;

import static net.dndats.api.animations.PlayerAnimator.ANIMATION_LAYER_ID;

@OnlyIn(Dist.CLIENT)
public class Animator {

    private static void playAnimation(Player player, String animationKey) {
        PlayerAnimator.playAnimation(player, animationKey);
    }

    public static void cancelAnimation(Player player) {
        PlayerAnimator.cancelAnimation(player.level(), player);
    }

    public static void startBlockingAnimation(Player player) {
        playAnimation(player, getAnimationString(player));
        ClientTickScheduler.scheduleIf(() -> {
            if (ModKeybinds.PARRY.isDown() && PlayerHelper.isParrying(player)) {
                if (!isAnimationPlaying(player)) {
                    playAnimation(player, getAnimationString(player));
                }
            }
        }, 5, () -> Minecraft.getInstance().level != null);
    }

    public static boolean isAnimationPlaying(Player player) {
        PlayerAnimationController controller =
                (PlayerAnimationController) PlayerAnimationAccess
                        .getPlayerAnimationLayer((AbstractClientPlayer) player, ANIMATION_LAYER_ID);
        return controller != null && controller.getCurrentRawAnimation() != null;
    }

    private static String getAnimationString(Player player) {
        if (ModList.get().isLoaded("bettercombat")) {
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
        } else {
            return "hackersandslashers:parry_generic_oh";
        }
    }

    public static void playParryAnimation(Player player) {
        startBlockingAnimation(player);
//        if (ModList.get().isLoaded("bettercombat")) {
//            String weaponCategory = WeaponCategoryVerifier.getUsingSwordParryAnimation(player.getMainHandItem());
//            ItemStack mainHand = player.getMainHandItem();
//            ItemStack offHand = player.getOffhandItem();
//
//            if (ItemHelper.isParryItem(mainHand) && ItemHelper.isParryItem(offHand)) {
//                playAnimation(player, "hackersandslashers:" + weaponCategory + "_dh", false, true);
//            } else if (ItemHelper.isParryItem(mainHand)) {
//                playAnimation(player, "hackersandslashers:" + weaponCategory + "_oh", false, true);
//            } else {
//                playAnimation(player, "hackersandslashers:" + weaponCategory + "_oh", false, true);
//            }
//        } else {
//            playAnimation(player, "hackersandslashers:parry_generic_oh", false, true);
//        }
    }

    public static void playBashAnimation(Player player) {
        if (player.getMainHandItem().getItem() instanceof ShieldItem) {
            playAnimation(player, "hackersandslashers:bash_generic_rh");
        } else {
            playAnimation(player, "hackersandslashers:bash_generic_lh");
        }
    }

}
