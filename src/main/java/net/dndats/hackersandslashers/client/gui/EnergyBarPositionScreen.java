package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.utils.helper.OverlayHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EnergyBarPositionScreen extends Screen {

    private final Screen parent;

    private static final int DEFAULT_OFFSET_X = 10;
    private static final int DEFAULT_OFFSET_Y = -48;

    private static final int BOX_WIDTH = 89;
    private static final int BOX_HEIGHT = 16;
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private int currentOffsetX;
    private int currentOffsetY;

    private boolean isDragging = false;
    private int dragStartMouseX;
    private int dragStartMouseY;
    private int dragStartOffsetX;
    private int dragStartOffsetY;

    private float currentDimAlpha = 0.0f;
    private long lastFrameTime;

    public EnergyBarPositionScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
        this.currentOffsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        this.currentOffsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();
        this.lastFrameTime = System.currentTimeMillis();
    }

    @Override
    protected void init() {
        // Native size of ui_config_button_green texture is exactly 61x21
        int btnWidth = 61;
        int btnHeight = 21;
        int spacing = 10;
        int totalWidth = btnWidth * 3 + spacing * 2;
        int startBtnX = (this.width - totalWidth) / 2;
        int btnY = 32;

        // Save Button
        this.addRenderableWidget(new ConfigButton(startBtnX, btnY, btnWidth, btnHeight,
                Component.literal("Save"), ModSounds.UI_CONFIG_BUTTON_SAVE, btn -> saveAndClose()));

        // Reset Button
        this.addRenderableWidget(new ConfigButton(startBtnX + btnWidth + spacing, btnY, btnWidth, btnHeight,
                Component.literal("Reset"), ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> resetToDefault()));

        // Cancel Button
        this.addRenderableWidget(new ConfigButton(startBtnX + (btnWidth + spacing) * 2, btnY, btnWidth, btnHeight,
                Component.literal("Cancel"), ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> onClose()));
    }

    private void saveAndClose() {
        ClientConfig.ENERGY_BAR_OFFSET_X.set(this.currentOffsetX);
        ClientConfig.ENERGY_BAR_OFFSET_Y.set(this.currentOffsetY);
        ClientConfig.SPEC.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private void resetToDefault() {
        this.currentOffsetX = DEFAULT_OFFSET_X;
        this.currentOffsetY = DEFAULT_OFFSET_Y;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void renderBlurredBackground(float partialTick) {
        // Suppress blur so the world and hotbar remain visible
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1. Dynamic Smooth Dimming (smooth fade-out to lower opacity when dragging, quick fade-in when idle)
        long now = System.currentTimeMillis();
        float dt = Math.clamp((now - this.lastFrameTime) / 1000.0f, 0.001f, 0.1f);
        this.lastFrameTime = now;

        float targetAlpha = this.isDragging ? 0.12f : 0.50f;
        float fadeSpeed = this.isDragging ? 3.5f : 9.0f;
        this.currentDimAlpha += (targetAlpha - this.currentDimAlpha) * Math.min(1.0f, dt * fadeSpeed);

        int alphaMask = (int) (this.currentDimAlpha * 255.0f);
        if (alphaMask > 0) {
            graphics.fill(0, 0, this.width, this.height, (alphaMask << 24));
        }

        // 2. Draw Player's Hotbar Items for context
        int hotbarX = (this.width / 2) - 91;
        int hotbarY = this.height - 22;
        if (this.minecraft != null && this.minecraft.player != null) {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = this.minecraft.player.getInventory().getItem(i);
                if (!stack.isEmpty()) {
                    int slotX = hotbarX + 3 + i * 20;
                    int slotY = hotbarY + 3;
                    graphics.renderItem(stack, slotX, slotY);
                    graphics.renderItemDecorations(this.font, stack, slotX, slotY);
                }
            }
        }

        // 3. Top Title with Quinquefive font
        MutableComponent titleComp = Component.literal("HUD LAYOUT")
                .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        graphics.drawCenteredString(this.font, titleComp, this.width / 2, 14, 0xFFFFFF);

        // 4. Energy Bar Coordinates
        int energyX = (this.width / 2) + this.currentOffsetX;
        int energyY = this.height + this.currentOffsetY;

        int boxX = energyX - 3;
        int boxW = BOX_WIDTH;
        int centerX = boxX + (boxW / 2);

        // 5. Render Centered "ENERGY BAR" label above pods with Quinquefive font
        MutableComponent barLabel = Component.literal("ENERGY BAR")
                .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        float labelScale = 0.65F;
        int labelWidth = this.font.width(barLabel);

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, energyY - 14, 0);
        graphics.pose().scale(labelScale, labelScale, 1.0F);
        graphics.drawString(this.font, barLabel, (int) (-labelWidth / 2.0F), 0, 0xFFFFFF, false);
        graphics.pose().popPose();

        // 6. Render Energy Bar & Style Meter Preview (without any bounding box outlines)
        OverlayHelper.renderEnergyPreview(graphics, energyX, energyY, 1.0f);

        // 7. Render Buttons (Save, Reset, Cancel)
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) { // Left click
            int energyX = (this.width / 2) + this.currentOffsetX;
            int energyY = this.height + this.currentOffsetY;
            int boxX = energyX - 3;
            int boxY = energyY - 16;
            int boxW = BOX_WIDTH;
            int boxH = BOX_HEIGHT + 16; // Include label area in draggable zone

            if (mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH) {
                this.isDragging = true;
                this.dragStartMouseX = (int) mouseX;
                this.dragStartMouseY = (int) mouseY;
                this.dragStartOffsetX = this.currentOffsetX;
                this.dragStartOffsetY = this.currentOffsetY;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.isDragging && button == 0) {
            int deltaX = (int) mouseX - this.dragStartMouseX;
            int deltaY = (int) mouseY - this.dragStartMouseY;

            int targetX = this.dragStartOffsetX + deltaX;
            int targetY = this.dragStartOffsetY + deltaY;

            // Magnetic Snapping (within 4 pixels of default or screen center)
            if (Math.abs(targetX - DEFAULT_OFFSET_X) <= 4) {
                targetX = DEFAULT_OFFSET_X;
            } else if (Math.abs(targetX) <= 4) {
                targetX = 0;
            }

            if (Math.abs(targetY - DEFAULT_OFFSET_Y) <= 4) {
                targetY = DEFAULT_OFFSET_Y;
            }

            // Keep on-screen within reasonable bounds
            int minX = -(this.width / 2);
            int maxX = (this.width / 2) - BOX_WIDTH;
            int minY = -this.height + 60;
            int maxY = -BOX_HEIGHT;

            this.currentOffsetX = Math.clamp(targetX, minX, maxX);
            this.currentOffsetY = Math.clamp(targetY, minY, maxY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.isDragging) {
            this.isDragging = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
