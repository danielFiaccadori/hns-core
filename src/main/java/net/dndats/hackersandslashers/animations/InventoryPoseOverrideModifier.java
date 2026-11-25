package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.client.utils.InventoryRenderFlag;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * Modifier placed at the END of the {@link HnSPlayerFirstPersonPoseController}
 * modifier chain. When the inventory is rendering the player preview, this
 * modifier reads bone transforms from the third-person {@code POSE_LAYER} and
 * copies them onto the first-person layer's bones, effectively making the
 * inventory display the TP animation instead of the broken FP one.
 *
 * <p>During normal gameplay this modifier is a no-op passthrough.</p>
 */
public class InventoryPoseOverrideModifier extends AbstractModifier {

    private final AbstractClientPlayer player;

    public InventoryPoseOverrideModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public @NotNull PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        if (!InventoryRenderFlag.isRenderingInventory) {
            return bone;
        }

        // Read the TP pose layer's bone for this same bone name.
        // Since POSE_LAYER (priority 1000) is evaluated BEFORE this layer (1050),
        // its bones already reflect the full animation + all TP modifiers.
        var tpLayer = PlayerAnimationAccess.getPlayerAnimationLayer(
                player, PlayerAnimator.POSE_LAYER);

        if (tpLayer instanceof PlayerAnimationController tpController) {
            PlayerAnimBone tpBone = tpController.getBone(bone.getName());
            if (tpBone != null) {
                bone.setRotX(tpBone.getRotX());
                bone.setRotY(tpBone.getRotY());
                bone.setRotZ(tpBone.getRotZ());
                bone.setPosX(tpBone.getPosX());
                bone.setPosY(tpBone.getPosY());
                bone.setPosZ(tpBone.getPosZ());
                bone.setScaleX(tpBone.getScaleX());
                bone.setScaleY(tpBone.getScaleY());
                bone.setScaleZ(tpBone.getScaleZ());
            }
        }

        return bone;
    }
}
