package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public final class SynergyGuiRendererHelper {

    private static final ThreadLocal<Boolean> RENDERING_PAIRED_ICON = ThreadLocal.withInitial(() -> false);

    private SynergyGuiRendererHelper() {
    }

    public static boolean isRenderingPairedIcon() {
        return RENDERING_PAIRED_ICON.get();
    }

    public static void renderPairedItem(
            GuiGraphics graphics,
            @Nullable LivingEntity entity,
            @Nullable Level level,
            ItemStack primaryStack,
            int x,
            int y,
            int seed,
            int guiOffset,
            SingleItemRenderer singleRenderer
    ) {
        ItemStack secondaryStack = SynergyHelper.peekSecondaryWeapon(primaryStack);
        if (secondaryStack.isEmpty()) {
            singleRenderer.render(entity, level, primaryStack, x, y, seed, guiOffset);
            return;
        }

        RENDERING_PAIRED_ICON.set(true);
        try {
            PoseStack pose = graphics.pose();

            pose.pushPose();
            pose.translate(x + 6.0F, y + 6.0F, 0.0F);
            pose.scale(0.78F, 0.78F, 0.78F);
            pose.translate(-(x + 8.0F), -(y + 8.0F), 0.0F);
            singleRenderer.render(entity, level, secondaryStack, x, y, seed, guiOffset);
            pose.popPose();

            pose.pushPose();
            pose.translate(x + 10.0F, y + 10.0F, 12.0F);
            pose.scale(0.78F, 0.78F, 0.78F);
            pose.translate(-(x + 8.0F), -(y + 8.0F), 0.0F);
            singleRenderer.render(entity, level, primaryStack, x, y, seed + 1, guiOffset);
            pose.popPose();
        } finally {
            RENDERING_PAIRED_ICON.set(false);
        }
    }

    public static void renderPairedDurabilityBars(GuiGraphics graphics, ItemStack primaryStack, int x, int y) {
        ItemStack secondaryStack = SynergyHelper.peekSecondaryWeapon(primaryStack);
        if (primaryStack.isBarVisible()) {
            drawSingleDurabilityBar(graphics, primaryStack, x + 2, y + 13);
        }
        if (!secondaryStack.isEmpty() && secondaryStack.isBarVisible()) {
            drawSingleDurabilityBar(graphics, secondaryStack, x + 2, y + 10);
        }
    }

    private static void drawSingleDurabilityBar(GuiGraphics graphics, ItemStack stack, int barX, int barY) {
        int width = stack.getBarWidth();
        int color = stack.getBarColor();
        graphics.fill(RenderType.guiOverlay(), barX, barY, barX + 13, barY + 2, 0xFF000000);
        graphics.fill(RenderType.guiOverlay(), barX, barY, barX + width, barY + 1, color | 0xFF000000);
    }

    @FunctionalInterface
    public interface SingleItemRenderer {
        void render(@Nullable LivingEntity entity, @Nullable Level level, ItemStack stack, int x, int y, int seed, int guiOffset);
    }
}
