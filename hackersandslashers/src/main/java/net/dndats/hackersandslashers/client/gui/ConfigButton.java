package net.dndats.hackersandslashers.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Supplier;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;

public class ConfigButton extends Button {

    private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_button_green.png");
    private static final ResourceLocation HOVER_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_button_green_hover.png");
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private final Supplier<SoundEvent> clickSound;

    public ConfigButton(int x, int y, int width, int height, Component message, Supplier<SoundEvent> clickSound, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.clickSound = clickSound;
    }

    @Override
    public void playDownSound(SoundManager handler) {
        if (this.clickSound != null) {
            handler.play(SimpleSoundInstance.forUI(this.clickSound.get(), 1.0F, 1.0F));
        } else {
            super.playDownSound(handler);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();

        // Choose texture based on hover state (active and hovered)
        ResourceLocation texture = (this.isHovered() && this.active) ? HOVER_TEXTURE : NORMAL_TEXTURE;

        // Render texture (original image is 61x21)
        graphics.blit(texture, this.getX(), this.getY(), 0, 0, this.width, this.height, 61, 21);

        // Prepare text color
        int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;

        // Convert message to uppercase and apply custom Quinquefive font
        String uppercaseText = this.getMessage().getString().toUpperCase();
        MutableComponent textComponent = Component.literal(uppercaseText)
                .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));

        // Center the text vertically and horizontally
        graphics.drawCenteredString(
                Minecraft.getInstance().font,
                textComponent,
                this.getX() + this.width / 2,
                this.getY() + (this.height - 8) / 2 - 2,
                textColor
        );

        RenderSystem.disableBlend();
    }
}
