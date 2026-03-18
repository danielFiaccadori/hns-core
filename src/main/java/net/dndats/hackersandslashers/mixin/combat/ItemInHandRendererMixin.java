package net.dndats.hackersandslashers.mixin.combat;

import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

//    @Inject(method = "renderItem", at = @At("HEAD"))
//    private void HnS$captureTrailPosition(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext, boolean leftHand, PoseStack poseStack, MultiBufferSource buffer, int combinedLight, CallbackInfo ci) {
//
//        if (entity != Minecraft.getInstance().player) return;
//
//        if (!BladeTracker.isEffectivellyAttacking()) return;
//
//        if (leftHand) return;
//
//        var override = ItemHelper.resolvePresetStats(stack);
//        if (override != null && override.visuals != null) {
//
//            Vector3f jsonStart = override.visuals.trailStart != null ?
//                    new Vector3f(override.visuals.trailStart.get(0), override.visuals.trailStart.get(1), override.visuals.trailStart.get(2)) :
//                    new Vector3f(0, 0, 0);
//
//            Vector3f jsonEnd = override.visuals.trailEnd != null ?
//                    new Vector3f(override.visuals.trailEnd.get(0), override.visuals.trailEnd.get(1), override.visuals.trailEnd.get(2)) :
//                    new Vector3f(0, 1.0f, 0);
//
//            Matrix4f matrix = poseStack.last().pose();
//
//            Vector4f startVec = new Vector4f(jsonStart, 1.0f).mul(matrix);
//            Vector4f endVec = new Vector4f(jsonEnd, 1.0f).mul(matrix);
//
//            Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
//
//            Vector3f worldStart = new Vector3f(startVec.x, startVec.y, startVec.z)
//                    .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);
//
//            Vector3f worldEnd = new Vector3f(endVec.x, endVec.y, endVec.z)
//                    .add((float)cameraPos.x, (float)cameraPos.y, (float)cameraPos.z);
//
//            TrailSystem.recordPoint(worldStart, worldEnd);
//        }
//    }

}
