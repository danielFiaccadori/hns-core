package net.dndats.hackersandslashers.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;


public class DungeonsButton extends Button {

    public DungeonsButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int backgroundColor = 0xEE1E1E1E; 
        int borderColor = this.isHovered() ? 0xFFF1B72A : 0xFF88631B; 

        if (!this.active) {
            borderColor = 0xFF555555;
            backgroundColor = 0xCC111111;
        }

        // Fill background
        graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, backgroundColor);
        
        // Draw Borders
        graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, borderColor); 
        graphics.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, borderColor); 
        graphics.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, borderColor); 
        graphics.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, borderColor); 

        // Draw Text
        int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;
        if (this.isHovered() && this.active) {
            textColor = 0xFFF1B72A;
        }
        
        graphics.drawCenteredString(
                Minecraft.getInstance().font,
                this.getMessage(),
                this.getX() + this.width / 2,
                this.getY() + (this.height - 8) / 2,
                textColor
        );
    }
}
