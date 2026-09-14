package net.dndats.hackersandslashers.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.systems.RenderSystem;

public class SidebarButton extends Button {

    private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_side_menu.png");
    private static final ResourceLocation SELECTED_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_side_menu_selected.png");
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private boolean isSelected = false;

    public SidebarButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    public void setSelected(boolean selected) {
        this.isSelected = selected;
    }
    
    public boolean isSelected() {
        return this.isSelected;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();

        // Escolhe a textura baseada no estado selecionado ou hover
        ResourceLocation texture = (this.isSelected || (this.isHovered() && this.active)) ? SELECTED_TEXTURE : NORMAL_TEXTURE;

        // Desenha a textura esticando para o tamanho do widget
        graphics.blit(texture, this.getX(), this.getY(), 0, 0, this.width, this.height, this.width, this.height);

        // Prepara o texto
        int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;

        String fullText = this.getMessage().getString();
        int spaceIdx = fullText.indexOf(' ');
        String iconStr = "";
        String textStr = fullText.toUpperCase();
        if (spaceIdx != -1) {
            iconStr = fullText.substring(0, spaceIdx);
            textStr = fullText.substring(spaceIdx + 1).toUpperCase();
        }

        MutableComponent textComponent = Component.literal(textStr).withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        MutableComponent iconComponent = Component.literal(iconStr); // Usa fonte padrão do Minecraft

        // Desenhar Ícone (centralizado no quadradinho esquerdo que tem aprox 30px)
        int iconWidth = Minecraft.getInstance().font.width(iconComponent);
        int iconX = this.getX() + 15 - (iconWidth / 2);
        int iconY = this.getY() + (this.height - 8) / 2;
        graphics.drawString(Minecraft.getInstance().font, iconComponent, iconX, iconY, textColor);

        // Desenhar Texto (Escalado e com a fonte customizada)
        float textScale = 0.65F;
        graphics.pose().pushPose();
        
        int textWidth = Minecraft.getInstance().font.width(textComponent);
        int remainingWidth = this.width - 35;
        // Centraliza horizontalmente na área restante e verticalmente considerando o scale
        int textX = this.getX() + 35 + (int)((remainingWidth - (textWidth * textScale)) / 2);
        int textY = this.getY() + (int)((this.height - (8 * textScale)) / 2) + 1; 

        graphics.pose().translate(textX, textY, 0);
        graphics.pose().scale(textScale, textScale, 1.0F);
        
        graphics.drawString(Minecraft.getInstance().font, textComponent, 0, 0, textColor);
        
        graphics.pose().popPose();

        RenderSystem.disableBlend();
    }
}
