package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper;
import net.dndats.hackersandslashers.utils.helper.OverlayHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Interactive in-game screen allowing players to drag, drop, snap,
 * and preview layout coordinates for both the Energy Bar and the weapon Combat HUD.
 */
@OnlyIn(Dist.CLIENT)
public class EnergyBarPositionScreen extends Screen {

    private final Screen parent;

    private static final int DEFAULT_ENERGY_OFFSET_X = 10;
    private static final int DEFAULT_ENERGY_OFFSET_Y = -48;
    private static final int DEFAULT_COMBAT_HUD_OFFSET_X = 98;
    private static final int DEFAULT_COMBAT_HUD_OFFSET_Y = -20;

    private static final int ENERGY_BOX_WIDTH = 89;
    private static final int ENERGY_BOX_HEIGHT = 16;
    private static final int COMBAT_HUD_BOX_WIDTH = 65;
    private static final int COMBAT_HUD_BOX_HEIGHT = 22;

    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private enum DraggedElement {
        NONE,
        ENERGY,
        COMBAT_HUD
    }

    private int currentEnergyOffsetX;
    private int currentEnergyOffsetY;
    private int currentCombatHudOffsetX;
    private int currentCombatHudOffsetY;

    private DraggedElement draggedElement = DraggedElement.NONE;
    private int dragStartMouseX;
    private int dragStartMouseY;
    private int dragStartEnergyOffsetX;
    private int dragStartEnergyOffsetY;
    private int dragStartCombatHudOffsetX;
    private int dragStartCombatHudOffsetY;

    private float currentDimAlpha = 0.0f;
    private long lastFrameTime;

    /**
     * Constructs the HUD repositioning screen, loading initial offsets from configuration.
     *
     * @param parent The parent screen to return to upon closing or saving.
     */
    public EnergyBarPositionScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
        this.currentEnergyOffsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        this.currentEnergyOffsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();
        this.currentCombatHudOffsetX = ClientConfig.COMBAT_HUD_OFFSET_X.get();
        this.currentCombatHudOffsetY = ClientConfig.COMBAT_HUD_OFFSET_Y.get();
        this.lastFrameTime = System.currentTimeMillis();
    }

    @Override
    protected void init() {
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

    /**
     * Persists the updated layout offsets to client configuration and returns to the parent screen.
     */
    private void saveAndClose() {
        ClientConfig.ENERGY_BAR_OFFSET_X.set(this.currentEnergyOffsetX);
        ClientConfig.ENERGY_BAR_OFFSET_Y.set(this.currentEnergyOffsetY);
        ClientConfig.COMBAT_HUD_OFFSET_X.set(this.currentCombatHudOffsetX);
        ClientConfig.COMBAT_HUD_OFFSET_Y.set(this.currentCombatHudOffsetY);
        ClientConfig.SPEC.save();
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    /**
     * Restores all HUD offsets to their default aesthetic positions.
     */
    private void resetToDefault() {
        this.currentEnergyOffsetX = DEFAULT_ENERGY_OFFSET_X;
        this.currentEnergyOffsetY = DEFAULT_ENERGY_OFFSET_Y;
        this.currentCombatHudOffsetX = DEFAULT_COMBAT_HUD_OFFSET_X;
        this.currentCombatHudOffsetY = DEFAULT_COMBAT_HUD_OFFSET_Y;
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

        // 1. Dynamic Smooth Dimming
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

        // 5. Combat HUD Coordinates & Hitbox
        int hudX = (this.width / 2) + this.currentCombatHudOffsetX;
        int hudY = this.height + this.currentCombatHudOffsetY;
        int hudBoxX = hudX - 3;
        int hudBoxY = hudY - 14;
        int hudBoxW = COMBAT_HUD_BOX_WIDTH + 6;
        int hudBoxH = COMBAT_HUD_BOX_HEIGHT + 14;

        // 6. Label Hover logic
        boolean showEnergyLabel = mouseX >= energyBoxX && mouseX <= energyBoxX + energyBoxW
                && mouseY >= energyBoxY && mouseY <= energyBoxY + energyBoxH
                && this.draggedElement == DraggedElement.NONE;
        boolean showCombatHudLabel = mouseX >= hudBoxX && mouseX <= hudBoxX + hudBoxW
                && mouseY >= hudBoxY && mouseY <= hudBoxY + hudBoxH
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

        // 8. Render Combat HUD Label
        if (showCombatHudLabel) {
            MutableComponent hudLabel = Component.literal("COMBAT HUD")
                    .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
            float labelScale = 0.65F;
            int labelWidth = this.font.width(hudLabel);
            int hudCenterX = hudX + (COMBAT_HUD_BOX_WIDTH / 2);

            graphics.pose().pushPose();
            graphics.pose().translate(hudCenterX, hudY - 12, 0);
            graphics.pose().scale(labelScale, labelScale, 1.0F);
            graphics.drawString(this.font, hudLabel, (int) (-labelWidth / 2.0F), 0, 0xFFFFFFFF, false);
            graphics.pose().popPose();
        }

        // 9. Render Previews
        OverlayHelper.renderEnergyPreview(graphics, energyX, energyY, 1.0f);
        CombatHudHelper.renderPreview(graphics, hudX, hudY);

        // 10. Render Buttons (Save, Reset, Cancel)
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) { // Left click
            int hudX = (this.width / 2) + this.currentCombatHudOffsetX;
            int hudY = this.height + this.currentCombatHudOffsetY;
            int hudBoxX = hudX - 3;
            int hudBoxY = hudY - 4;
            int hudBoxW = COMBAT_HUD_BOX_WIDTH + 6;
            int hudBoxH = COMBAT_HUD_BOX_HEIGHT;

            int energyX = (this.width / 2) + this.currentEnergyOffsetX;
            int energyY = this.height + this.currentEnergyOffsetY;
            int energyBoxX = energyX - 3;
            int energyBoxY = energyY - 4;
            int energyBoxW = ENERGY_BOX_WIDTH;
            int energyBoxH = ENERGY_BOX_HEIGHT;

            // Prioritize Combat HUD if clicked directly
            if (mouseX >= hudBoxX && mouseX <= hudBoxX + hudBoxW && mouseY >= hudBoxY && mouseY <= hudBoxY + hudBoxH) {
                this.draggedElement = DraggedElement.COMBAT_HUD;
                this.dragStartMouseX = (int) mouseX;
                this.dragStartMouseY = (int) mouseY;
                this.dragStartCombatHudOffsetX = this.currentCombatHudOffsetX;
                this.dragStartCombatHudOffsetY = this.currentCombatHudOffsetY;
                return true;
            }

            // Energy Bar clicked
            if (mouseX >= energyBoxX && mouseX <= energyBoxX + energyBoxW && mouseY >= energyBoxY && mouseY <= energyBoxY + energyBoxH) {
                this.draggedElement = DraggedElement.ENERGY;
                this.dragStartMouseX = (int) mouseX;
                this.dragStartMouseY = (int) mouseY;
                this.dragStartEnergyOffsetX = this.currentEnergyOffsetX;
                this.dragStartEnergyOffsetY = this.currentEnergyOffsetY;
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

            if (this.draggedElement == DraggedElement.COMBAT_HUD) {
                int targetX = this.dragStartCombatHudOffsetX + deltaX;
                int targetY = this.dragStartCombatHudOffsetY + deltaY;

                // Magnetic snapping
                if (Math.abs(targetX - DEFAULT_COMBAT_HUD_OFFSET_X) <= 5) {
                    targetX = DEFAULT_COMBAT_HUD_OFFSET_X;
                } else if (Math.abs(targetX - (-150)) <= 5) { // Snap left of hotbar
                    targetX = -150;
                } else if (Math.abs(targetX) <= 5) { // Snap center
                    targetX = 0;
                }

                if (Math.abs(targetY - DEFAULT_COMBAT_HUD_OFFSET_Y) <= 5) {
                    targetY = DEFAULT_COMBAT_HUD_OFFSET_Y;
                }

                int minX = -(this.width / 2);
                int maxX = (this.width / 2) - COMBAT_HUD_BOX_WIDTH;
                int minY = -this.height + 60;
                int maxY = -COMBAT_HUD_BOX_HEIGHT;

                this.currentCombatHudOffsetX = Math.clamp(targetX, minX, maxX);
                this.currentCombatHudOffsetY = Math.clamp(targetY, minY, maxY);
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
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.draggedElement != DraggedElement.NONE) {
            this.draggedElement = DraggedElement.NONE;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
