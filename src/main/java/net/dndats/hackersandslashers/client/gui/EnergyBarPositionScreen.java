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

    private static final int DEFAULT_ENERGY_OFFSET_X = 10;
    private static final int DEFAULT_ENERGY_OFFSET_Y = -48;
    private static final int DEFAULT_STYLE_OFFSET_X = 10;
    private static final int DEFAULT_STYLE_OFFSET_Y = -54;

    private static final int ENERGY_BOX_WIDTH = 89;
    private static final int ENERGY_BOX_HEIGHT = 16;
    private static final int STYLE_BOX_WIDTH = 86;
    private static final int STYLE_BOX_HEIGHT = 12;

    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private enum DraggedElement {
        NONE,
        ENERGY,
        STYLE
    }

    private int currentEnergyOffsetX;
    private int currentEnergyOffsetY;
    private int currentStyleOffsetX;
    private int currentStyleOffsetY;

    private DraggedElement draggedElement = DraggedElement.NONE;
    private boolean wasStyleDockedWhenEnergyDragStarted = false;
    private int dragStartMouseX;
    private int dragStartMouseY;
    private int dragStartEnergyOffsetX;
    private int dragStartEnergyOffsetY;
    private int dragStartStyleOffsetX;
    private int dragStartStyleOffsetY;

    private float currentDimAlpha = 0.0f;
    private long lastFrameTime;

    public EnergyBarPositionScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
        this.currentEnergyOffsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        this.currentEnergyOffsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();
        this.currentStyleOffsetX = ClientConfig.STYLE_METER_OFFSET_X.get();
        this.currentStyleOffsetY = ClientConfig.STYLE_METER_OFFSET_Y.get();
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
        ClientConfig.ENERGY_BAR_OFFSET_X.set(this.currentEnergyOffsetX);
        ClientConfig.ENERGY_BAR_OFFSET_Y.set(this.currentEnergyOffsetY);
        ClientConfig.STYLE_METER_OFFSET_X.set(this.currentStyleOffsetX);
        ClientConfig.STYLE_METER_OFFSET_Y.set(this.currentStyleOffsetY);
        ClientConfig.SPEC.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private void resetToDefault() {
        this.currentEnergyOffsetX = DEFAULT_ENERGY_OFFSET_X;
        this.currentEnergyOffsetY = DEFAULT_ENERGY_OFFSET_Y;
        this.currentStyleOffsetX = DEFAULT_STYLE_OFFSET_X;
        this.currentStyleOffsetY = DEFAULT_STYLE_OFFSET_Y;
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
        long now = System.currentTimeMillis();
        float dt = Math.clamp((now - this.lastFrameTime) / 1000.0f, 0.001f, 0.1f);
        this.lastFrameTime = now;

        // 1. Dynamic Smooth Dimming (smooth fade-out to lower opacity when dragging, quick fade-in when idle)
        boolean isDraggingAny = this.draggedElement != DraggedElement.NONE;
        float targetDimAlpha = isDraggingAny ? 0.12f : 0.50f;
        float fadeSpeed = isDraggingAny ? 3.5f : 9.0f;
        this.currentDimAlpha += (targetDimAlpha - this.currentDimAlpha) * Math.min(1.0f, dt * fadeSpeed);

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

        // 4. Energy Bar Coordinates & Hitbox
        int energyX = (this.width / 2) + this.currentEnergyOffsetX;
        int energyY = this.height + this.currentEnergyOffsetY;
        int energyBoxX = energyX - 3;
        int energyBoxY = energyY - 14;
        int energyBoxW = ENERGY_BOX_WIDTH;
        int energyBoxH = ENERGY_BOX_HEIGHT + 14;

        // 5. Ultimate/Style Bar Coordinates & Hitbox
        int styleX = (this.width / 2) + this.currentStyleOffsetX;
        int styleY = this.height + this.currentStyleOffsetY;
        int styleBoxX = styleX - 3;
        int styleBoxY = styleY - 14;
        int styleBoxW = STYLE_BOX_WIDTH;
        int styleBoxH = STYLE_BOX_HEIGHT + 14;

        // 6. Label Hover logic (visible only on hover, hidden immediately during click/drag)
        boolean showEnergyLabel = mouseX >= energyBoxX && mouseX <= energyBoxX + energyBoxW
                && mouseY >= energyBoxY && mouseY <= energyBoxY + energyBoxH
                && this.draggedElement == DraggedElement.NONE;
        boolean showStyleLabel = mouseX >= styleBoxX && mouseX <= styleBoxX + styleBoxW
                && mouseY >= styleBoxY && mouseY <= styleBoxY + styleBoxH
                && this.draggedElement == DraggedElement.NONE;

        // 7. Render Energy Bar Label
        if (showEnergyLabel) {
            MutableComponent energyLabel = Component.literal("ENERGY BAR")
                    .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
            float labelScale = 0.65F;
            int labelWidth = this.font.width(energyLabel);
            int energyCenterX = energyX - 3 + (ENERGY_BOX_WIDTH / 2);

            graphics.pose().pushPose();
            graphics.pose().translate(energyCenterX, energyY - 12, 0);
            graphics.pose().scale(labelScale, labelScale, 1.0F);
            graphics.drawString(this.font, energyLabel, (int) (-labelWidth / 2.0F), 0, 0xFFFFFFFF, false);
            graphics.pose().popPose();
        }

        // 8. Render Ultimate Bar Label
        if (showStyleLabel) {
            MutableComponent styleLabel = Component.literal("ULTIMATE BAR")
                    .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
            float labelScale = 0.65F;
            int labelWidth = this.font.width(styleLabel);
            int styleCenterX = styleX - 3 + (STYLE_BOX_WIDTH / 2);

            graphics.pose().pushPose();
            graphics.pose().translate(styleCenterX, styleY - 12, 0);
            graphics.pose().scale(labelScale, labelScale, 1.0F);
            graphics.drawString(this.font, styleLabel, (int) (-labelWidth / 2.0F), 0, 0xFFFFFFFF, false);
            graphics.pose().popPose();
        }

        // 9. Render Bar Previews
        OverlayHelper.renderEnergyPreview(graphics, energyX, energyY, 1.0f);
        OverlayHelper.renderStylePreview(graphics, styleX, styleY, 1.0f);

        // 10. Render Buttons (Save, Reset, Cancel)
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) { // Left click
            int styleX = (this.width / 2) + this.currentStyleOffsetX;
            int styleY = this.height + this.currentStyleOffsetY;
            int styleBoxX = styleX - 3;
            int styleBoxY = styleY - 4;
            int styleBoxW = STYLE_BOX_WIDTH;
            int styleBoxH = STYLE_BOX_HEIGHT;

            int energyX = (this.width / 2) + this.currentEnergyOffsetX;
            int energyY = this.height + this.currentEnergyOffsetY;
            int energyBoxX = energyX - 3;
            int energyBoxY = energyY - 4;
            int energyBoxW = ENERGY_BOX_WIDTH;
            int energyBoxH = ENERGY_BOX_HEIGHT;

            // Prioritize Style Bar if clicked directly
            if (mouseX >= styleBoxX && mouseX <= styleBoxX + styleBoxW && mouseY >= styleBoxY && mouseY <= styleBoxY + styleBoxH) {
                this.draggedElement = DraggedElement.STYLE;
                this.dragStartMouseX = (int) mouseX;
                this.dragStartMouseY = (int) mouseY;
                this.dragStartStyleOffsetX = this.currentStyleOffsetX;
                this.dragStartStyleOffsetY = this.currentStyleOffsetY;
                return true;
            }

            // Energy Bar clicked
            if (mouseX >= energyBoxX && mouseX <= energyBoxX + energyBoxW && mouseY >= energyBoxY && mouseY <= energyBoxY + energyBoxH) {
                this.draggedElement = DraggedElement.ENERGY;
                this.dragStartMouseX = (int) mouseX;
                this.dragStartMouseY = (int) mouseY;
                this.dragStartEnergyOffsetX = this.currentEnergyOffsetX;
                this.dragStartEnergyOffsetY = this.currentEnergyOffsetY;
                this.dragStartStyleOffsetX = this.currentStyleOffsetX;
                this.dragStartStyleOffsetY = this.currentStyleOffsetY;
                this.wasStyleDockedWhenEnergyDragStarted = Math.abs(this.currentStyleOffsetX - this.currentEnergyOffsetX) <= 2
                        && Math.abs(this.currentStyleOffsetY - (this.currentEnergyOffsetY - 6)) <= 2;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0) {
            int deltaX = (int) mouseX - this.dragStartMouseX;
            int deltaY = (int) mouseY - this.dragStartMouseY;

            if (this.draggedElement == DraggedElement.STYLE) {
                int targetX = this.dragStartStyleOffsetX + deltaX;
                int targetY = this.dragStartStyleOffsetY + deltaY;

                // Snap directly onto top of Energy Bar (docked)
                if (Math.abs(targetX - this.currentEnergyOffsetX) <= 6 && Math.abs(targetY - (this.currentEnergyOffsetY - 6)) <= 6) {
                    targetX = this.currentEnergyOffsetX;
                    targetY = this.currentEnergyOffsetY - 6;
                } else {
                    // Magnetic snapping to defaults or center
                    if (Math.abs(targetX - DEFAULT_STYLE_OFFSET_X) <= 4) {
                        targetX = DEFAULT_STYLE_OFFSET_X;
                    } else if (Math.abs(targetX - (-91)) <= 4) { // Snap above vanilla armor bar
                        targetX = -91;
                    } else if (Math.abs(targetX) <= 4) {
                        targetX = 0;
                    }

                    if (Math.abs(targetY - DEFAULT_STYLE_OFFSET_Y) <= 4) {
                        targetY = DEFAULT_STYLE_OFFSET_Y;
                    }
                }

                int minX = -(this.width / 2);
                int maxX = (this.width / 2) - STYLE_BOX_WIDTH;
                int minY = -this.height + 60;
                int maxY = -STYLE_BOX_HEIGHT;

                this.currentStyleOffsetX = Math.clamp(targetX, minX, maxX);
                this.currentStyleOffsetY = Math.clamp(targetY, minY, maxY);
                return true;
            } else if (this.draggedElement == DraggedElement.ENERGY) {
                int targetX = this.dragStartEnergyOffsetX + deltaX;
                int targetY = this.dragStartEnergyOffsetY + deltaY;

                if (Math.abs(targetX - DEFAULT_ENERGY_OFFSET_X) <= 4) {
                    targetX = DEFAULT_ENERGY_OFFSET_X;
                } else if (Math.abs(targetX) <= 4) {
                    targetX = 0;
                }

                if (Math.abs(targetY - DEFAULT_ENERGY_OFFSET_Y) <= 4) {
                    targetY = DEFAULT_ENERGY_OFFSET_Y;
                }

                int minX = -(this.width / 2);
                int maxX = (this.width / 2) - ENERGY_BOX_WIDTH;
                int minY = -this.height + 60;
                int maxY = -ENERGY_BOX_HEIGHT;

                this.currentEnergyOffsetX = Math.clamp(targetX, minX, maxX);
                this.currentEnergyOffsetY = Math.clamp(targetY, minY, maxY);

                // If style bar was docked to energy bar, follow it
                if (this.wasStyleDockedWhenEnergyDragStarted) {
                    this.currentStyleOffsetX = this.currentEnergyOffsetX;
                    this.currentStyleOffsetY = this.currentEnergyOffsetY - 6;
                }
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.draggedElement != DraggedElement.NONE) {
            this.draggedElement = DraggedElement.NONE;
            this.wasStyleDockedWhenEnergyDragStarted = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
