package net.dndats.hackersandslashers.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Consumer;

public class SwitchButton extends AbstractButton {

    private static final ResourceLocation SWITCH_OFF = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_switch_off.png");
    private static final ResourceLocation SWITCH_ON = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_switch_on.png");
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private boolean isSwitchedOn;
    private final String title;
    private final Consumer<Boolean> onToggle;

    public SwitchButton(int x, int y, int width, int height, String title, boolean initialState, Consumer<Boolean> onToggle) {
        super(x, y, width, height, Component.literal(title));
        this.title = title;
        this.isSwitchedOn = initialState;
        this.onToggle = onToggle;
    }

    @Override
    public void onPress() {
        this.isSwitchedOn = !this.isSwitchedOn;
        this.onToggle.accept(this.isSwitchedOn);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();

        // Draw the title above the switch
        graphics.drawCenteredString(Minecraft.getInstance().font, this.title, this.getX() + this.width / 2, this.getY() - 10, 0xFFFFFF);

        // Switch dimensions
        ResourceLocation texture = this.isSwitchedOn ? SWITCH_ON : SWITCH_OFF;

        // Draw "OFF" and "ON" using Quinquefive font
        MutableComponent offText = Component.literal("OFF").withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        MutableComponent onText = Component.literal("ON").withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));

        int textColorOff = this.isSwitchedOn ? 0xA0A0A0 : 0xFFFFFF;
        int textColorOn = this.isSwitchedOn ? 0xFFFFFF : 0xA0A0A0;

        // Scale Quinquefive text so it isn't gigantic
        float textScale = 0.5F;
        
        int offWidth = Minecraft.getInstance().font.width(offText);
        int onWidth = Minecraft.getInstance().font.width(onText);
        
        int scaledOffWidth = (int)(offWidth * textScale);
        int scaledOnWidth = (int)(onWidth * textScale);
        
        // Switch dimensions
        int switchTextureWidth = 32; 
        int switchTextureHeight = 21;  
        
        int totalWidth = scaledOffWidth + 10 + switchTextureWidth + 10 + scaledOnWidth;
        int startX = this.getX() + (this.width - totalWidth) / 2;
        
        int textY = this.getY() + (this.height - (int)(8 * textScale)) / 2;

        // Draw OFF
        graphics.pose().pushPose();
        int offX = startX;
        graphics.pose().translate(offX, textY, 0);
        graphics.pose().scale(textScale, textScale, 1.0F);
        graphics.drawString(Minecraft.getInstance().font, offText, 0, 0, textColorOff);
        graphics.pose().popPose();

        // Draw Switch (centered vertically in the button)
        int switchX = startX + scaledOffWidth + 10;
        int switchY = this.getY() + (this.height - switchTextureHeight) / 2;
        graphics.blit(texture, switchX, switchY, 0, 0, switchTextureWidth, switchTextureHeight, switchTextureWidth, switchTextureHeight);

        // Draw ON
        graphics.pose().pushPose();
        int onX = switchX + switchTextureWidth + 10;
        graphics.pose().translate(onX, textY, 0);
        graphics.pose().scale(textScale, textScale, 1.0F);
        graphics.drawString(Minecraft.getInstance().font, onText, 0, 0, textColorOn);
        graphics.pose().popPose();

        RenderSystem.disableBlend();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
