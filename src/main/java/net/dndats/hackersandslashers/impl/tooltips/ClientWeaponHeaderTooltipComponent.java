package net.dndats.hackersandslashers.impl.tooltips;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Renders a weapon tooltip header with the item's baked model on the left
 * and the item name on the right, styled after Minecraft Dungeons.
 */
public class ClientWeaponHeaderTooltipComponent implements ClientTooltipComponent {

    private static final int MODEL_SIZE = 24;
    private static final int MODEL_TEXT_GAP = 4;
    private static final int VERTICAL_PADDING = 2;
    private static final int HORIZONTAL_MARGIN = 4; // Margin applied to left and right

    private final ItemStack stack;
    private final Component name;
    private final String category;

    public ClientWeaponHeaderTooltipComponent(WeaponHeaderTooltipComponent data) {
        this.stack = data.stack();
        this.name = data.name();
        this.category = data.category();
    }

    @Override
    public int getHeight() {
        return MODEL_SIZE + VERTICAL_PADDING;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        float titleScale = 0.9f;
        int titleWidth = (int) (font.width(this.name) * titleScale);
        
        int categoryWidth = 0;
        if (this.category != null && !this.category.isEmpty()) {
            Component catComp = Component.literal(this.category.replace('&', '§'))
                    .withStyle(style -> style.withFont(ClientHandednessTooltipComponent.QUINQUEFIVE_FONT));
            categoryWidth = (int) (font.width(catComp) * 0.5f);
        }
        
        int maxTextWidth = Math.max(titleWidth, categoryWidth);
        return HORIZONTAL_MARGIN + MODEL_SIZE + MODEL_TEXT_GAP + maxTextWidth + HORIZONTAL_MARGIN;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        int renderX = x + HORIZONTAL_MARGIN;
        
        // Render the item's baked model (scaled to 24x24 from the default 16x16)
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();

        float scale = MODEL_SIZE / 16f; // 24/16 = 1.5x
        pose.translate(renderX, y, 0);
        pose.scale(scale, scale, 1.0f);

        guiGraphics.renderItem(this.stack, 0, 0);

        pose.popPose();

        // Render text
        int textX = renderX + MODEL_SIZE + MODEL_TEXT_GAP;
        
        boolean hasCategory = this.category != null && !this.category.isEmpty();
        float titleScale = 0.9f;
        
        // Calculate vertical positions
        if (hasCategory) {
            // Draw title slightly higher
            int titleY = y + 2;
            
            pose.pushPose();
            pose.translate(textX, titleY, 0);
            pose.scale(titleScale, titleScale, 1.0f);
            guiGraphics.drawString(font, this.name, 0, 0, 0xFFFFFF, true);
            pose.popPose();
            
            // Draw category below
            float catScale = 0.5f;
            int categoryY = y + 2 + (int) (font.lineHeight * titleScale) + 1;
            // Parse formatting for category (replaces & with §)
            Component catComp = Component.literal(this.category.replace('&', '§'))
                    .withStyle(style -> style.withColor(0xAAAAAA).withFont(ClientHandednessTooltipComponent.QUINQUEFIVE_FONT));
            
            pose.pushPose();
            pose.translate(textX, categoryY, 0);
            pose.scale(catScale, catScale, 1.0f);
            guiGraphics.drawString(font, catComp, 0, 0, 0xFFFFFF, true);
            pose.popPose();
        } else {
            // Just center the title
            int textY = y + (MODEL_SIZE - (int)(font.lineHeight * titleScale)) / 2;
            
            pose.pushPose();
            pose.translate(textX, textY, 0);
            pose.scale(titleScale, titleScale, 1.0f);
            guiGraphics.drawString(font, this.name, 0, 0, 0xFFFFFF, true);
            pose.popPose();
        }
    }
}
