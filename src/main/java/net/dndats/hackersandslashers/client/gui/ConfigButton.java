package net.dndats.hackersandslashers.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.systems.RenderSystem;

public class ConfigButton extends Button {

    private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_button_green.png");
    private static final ResourceLocation HOVER_TEXTURE = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/screens/config/ui_config_button_green_hover.png");
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private final java.util.function.Supplier<net.minecraft.sounds.SoundEvent> clickSound;

    public ConfigButton(int x, int y, int width, int height, Component message, java.util.function.Supplier<net.minecraft.sounds.SoundEvent> clickSound, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.clickSound = clickSound;
    }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager handler) {
        if (this.clickSound != null) {
            handler.play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(this.clickSound.get(), 1.0F, 1.0F));
        } else {
            super.playDownSound(handler);
        }
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();

        // Escolhe a textura baseada no hover (se está ativo e se o mouse está em cima)
        ResourceLocation texture = (this.isHovered() && this.active) ? HOVER_TEXTURE : NORMAL_TEXTURE;

        // Renderiza a textura (imagem original é 61x21)
        graphics.blit(texture, this.getX(), this.getY(), 0, 0, this.width, this.height, 61, 21);

        // Prepara o texto
        int textColor = this.active ? 0xFFFFFF : 0xA0A0A0;
        if (this.isHovered() && this.active) {
            textColor = 0xFFF1B72A; // Mantendo o dourado no hover também para combinar
        }

        // Converte a mensagem para maiúsculo e aplica a fonte
        String uppercaseText = this.getMessage().getString().toUpperCase();
        MutableComponent textComponent = Component.literal(uppercaseText)
                .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));

        // Centraliza o texto (a fonte quinquefive geralmente é um pouco diferente em altura, 
        // ajustamos o Y da mesma forma padrão por enquanto, centralizado)
        // Subtraindo alguns pixels no Y (ex: -3) para alinhar visualmente, pois a textura
        // do botão verde costuma ter uma borda inferior 3D grossa.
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
