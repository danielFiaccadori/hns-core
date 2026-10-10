package net.dndats.api.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class WeaponInertiaModifier extends AbstractModifier {
    private final AbstractClientPlayer player;
    
    private static final float FORWARD_MULTIPLIER = 0.8f;
    private static final float VERTICAL_MULTIPLIER = 0.4f;

    private float targetPitch = 0f;
    private float lastTargetPitch = 0f;
    private int lastTickCount = -1;

    public WeaponInertiaModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        boolean isRightArm = name.equals("right_arm");
        boolean isLeftArm = name.equals("left_arm");

        if (!isRightArm && !isLeftArm) return bone;

        boolean isTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
        boolean hasMainHandMelee = ItemHelper.isMeleeWeapon(player.getMainHandItem());
        boolean hasOffHandMelee = ItemHelper.isMeleeWeapon(player.getOffhandItem());

        boolean shouldAffectRight = (hasMainHandMelee && !isTwoHanded) || isTwoHanded;
        boolean shouldAffectLeft = hasOffHandMelee || isTwoHanded;

        if (isRightArm && !shouldAffectRight) return bone;
        if (isLeftArm && !shouldAffectLeft) return bone;

        if (player.tickCount != lastTickCount) {
            lastTickCount = player.tickCount;
            this.lastTargetPitch = this.targetPitch;

            double dx = player.getX() - player.xo;
            double dy = player.getY() - player.yo;
            double dz = player.getZ() - player.zo;

            Vec3 look = player.getLookAngle();
            double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
            double forwardSpeed = 0;
            
            if (lookLength > 0.001) {
                double normX = look.x / lookLength;
                double normZ = look.z / lookLength;
                forwardSpeed = (dx * normX + dz * normZ);
            }

            float pitchOffset = (float) (forwardSpeed * FORWARD_MULTIPLIER + dy * VERTICAL_MULTIPLIER);
            
            this.targetPitch = Mth.clamp(pitchOffset, -0.6f, 0.6f);
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float interpolatedPitch = Mth.lerp(partialTicks, this.lastTargetPitch, this.targetPitch);

        bone.setRotX(bone.getRotX() + interpolatedPitch);

        return bone;
    }
}
