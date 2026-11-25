package net.dndats.hackersandslashers.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.client.rendering.StealthModeBufferSource;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.dndats.hackersandslashers.common.setup.ModTags;

@Mixin(ItemInHandRenderer.class)
public class TranslucentFirstPersonMixin {

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource HnS$wrapBufferForItem(MultiBufferSource original, LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext) {
        if (entity == Minecraft.getInstance().player) {
            if (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
                boolean hasAbsolute = entity.getActiveEffects().stream().anyMatch(e -> e.getEffect().is(ModTags.Effects.ABSOLUTE_STEALTH));
                if (!hasAbsolute) return original; // Vanilla invisibility shouldn't hide the item

                float alpha = StealthClientManager.getShadowFormIntensity(entity.getUUID());
                if (alpha > 0.0f && alpha < 1.0f) {
                    return new StealthModeBufferSource(original, alpha);
                }
            }
        }
        return original;
    }

    @ModifyVariable(method = "renderPlayerArm", at = @At("HEAD"), argsOnly = true)
    private MultiBufferSource HnS$wrapBufferForArm(MultiBufferSource original) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            float alpha = StealthClientManager.getShadowFormIntensity(player.getUUID());
            if (alpha > 0.0f && alpha < 1.0f) {
                return new StealthModeBufferSource(original, alpha);
            }
        }
        return original;
    }
}
