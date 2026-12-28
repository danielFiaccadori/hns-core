package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.client.gui.ClientHudLayoutManager.HudLayoutElement;
import net.dndats.hackersandslashers.common.setup.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public class EnergyBarPositionScreen extends Screen {

    private static final int LABEL_HOVER_PADDING_TOP = 14;
    private static final int LABEL_HOVER_PADDING_SIDE = 3;
    private static final int SNAP_TOLERANCE_PX = 5;
    private static final int SNAP_LEFT_OF_HOTBAR_X = -150;
    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    private final Screen parent;
    private final List<HudLayoutElement> elements;
    private final Map<ResourceLocation, int[]> workingOffsets = new HashMap<>();

    private HudLayoutElement draggedElement = null;
    private int dragStartMouseX;
    private int dragStartMouseY;
    private int dragStartOffsetX;
    private int dragStartOffsetY;

    private float currentDimAlpha = 0.0f;
    private long lastFrameTime;

    public EnergyBarPositionScreen(Screen parent) {
        super(Component.literal("HUD Layout"));
        this.parent = parent;
        this.elements = ClientHudLayoutManager.buildEditableElements();
        Map<ResourceLocation, int[]> saved = ClientHudLayoutManager.loadSavedOffsets();
        for (HudLayoutElement element : this.elements) {
            int[] existing = saved.get(element.id());
            this.workingOffsets.put(element.id(), existing != null
                    ? new int[]{existing[0], existing[1]}
                    : new int[]{element.defaultX(), element.defaultY()});
        }
        this.lastFrameTime = System.currentTimeMillis();
    }

    @Override
    protected void init() {
        int btnWidth = 61;
        int btnHeight = 21;
        int spacing = 10;
        int startBtnX = (this.width - (btnWidth * 3 + spacing * 2)) / 2;
        int btnY = 32;

        this.addRenderableWidget(new ConfigButton(startBtnX, btnY, btnWidth, btnHeight,
                Component.literal("Save"), ModSounds.UI_CONFIG_BUTTON_SAVE, btn -> saveAndClose()));
        this.addRenderableWidget(new ConfigButton(startBtnX + btnWidth + spacing, btnY, btnWidth, btnHeight,
                Component.literal("Reset"), ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> resetToDefault()));
        this.addRenderableWidget(new ConfigButton(startBtnX + (btnWidth + spacing) * 2, btnY, btnWidth, btnHeight,
                Component.literal("Cancel"), ModSounds.UI_CONFIG_BUTTON_CANCEL, btn -> onClose()));
    }

    private void saveAndClose() {
        ClientHudLayoutManager.saveOffsets(this.workingOffsets);
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private void resetToDefault() {
        for (HudLayoutElement element : this.elements) {
            this.workingOffsets.put(element.id(), new int[]{element.defaultX(), element.defaultY()});
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void renderBlurredBackground(float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float dt = Math.clamp((now - this.lastFrameTime) / 1000.0f, 0.001f, 0.1f);
        this.lastFrameTime = now;

        boolean isDraggingAny = this.draggedElement != null;
        float targetDimAlpha = isDraggingAny ? 0.12f : 0.50f;
        float fadeSpeed = isDraggingAny ? 3.5f : 9.0f;
        this.currentDimAlpha += (targetDimAlpha - this.currentDimAlpha) * Math.min(1.0f, dt * fadeSpeed);

        int alphaMask = (int) (this.currentDimAlpha * 255.0f);
        if (alphaMask > 0) {
            graphics.fill(0, 0, this.width, this.height, alphaMask << 24);
        }

        renderHotbarContext(graphics);

        MutableComponent titleComp = Component.literal("HUD LAYOUT").withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        graphics.drawCenteredString(this.font, titleComp, this.width / 2, 14, 0xFFFFFF);

        for (HudLayoutElement element : this.elements) {
            int[] offset = this.workingOffsets.get(element.id());
            int x = (this.width / 2) + offset[0];
            int y = this.height + offset[1];

            if (this.draggedElement == null && isInsideHoverBox(element, x, y, mouseX, mouseY)) {
                renderHoverLabel(graphics, element, x, y);
            }
            element.previewRenderer().render(graphics, x, y);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderHotbarContext(GuiGraphics graphics) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        int hotbarX = (this.width / 2) - 91;
        int hotbarY = this.height - 22;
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

    private void renderHoverLabel(GuiGraphics graphics, HudLayoutElement element, int x, int y) {
        MutableComponent styledLabel = element.label().copy().withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));
        float labelScale = 0.65F;
        int labelWidth = this.font.width(styledLabel);
        int centerX = x + (element.width() / 2);

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y - 12, 0);
        graphics.pose().scale(labelScale, labelScale, 1.0F);
        graphics.drawString(this.font, styledLabel, (int) (-labelWidth / 2.0F), 0, 0xFFFFFFFF, false);
        graphics.pose().popPose();
    }

    private static boolean isInsideHoverBox(HudLayoutElement element, int x, int y, double mouseX, double mouseY) {
        int boxX = x - LABEL_HOVER_PADDING_SIDE;
        int boxY = y - LABEL_HOVER_PADDING_TOP;
        int boxW = element.width() + (LABEL_HOVER_PADDING_SIDE * 2);
        int boxH = element.height() + LABEL_HOVER_PADDING_TOP;
        return mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;
    }

    private static boolean isInsideDragBox(HudLayoutElement element, int x, int y, double mouseX, double mouseY) {
        int boxX = x - LABEL_HOVER_PADDING_SIDE;
        int boxY = y - 4;
        int boxW = element.width() + (LABEL_HOVER_PADDING_SIDE * 2);
        int boxH = element.height() + 4;
        return mouseX >= boxX && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (HudLayoutElement element : this.elements) {
                int[] offset = this.workingOffsets.get(element.id());
                int x = (this.width / 2) + offset[0];
                int y = this.height + offset[1];
                if (isInsideDragBox(element, x, y, mouseX, mouseY)) {
                    this.draggedElement = element;
                    this.dragStartMouseX = (int) mouseX;
                    this.dragStartMouseY = (int) mouseY;
                    this.dragStartOffsetX = offset[0];
                    this.dragStartOffsetY = offset[1];
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || this.draggedElement == null) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        int targetX = this.dragStartOffsetX + ((int) mouseX - this.dragStartMouseX);
        int targetY = this.dragStartOffsetY + ((int) mouseY - this.dragStartMouseY);

        targetX = snapAxis(targetX, this.draggedElement.defaultX(), 0, SNAP_LEFT_OF_HOTBAR_X, true);
        targetY = snapAxis(targetY, this.draggedElement.defaultY(), Integer.MIN_VALUE, Integer.MIN_VALUE, false);

        int minX = -(this.width / 2);
        int maxX = (this.width / 2) - this.draggedElement.width();
        int minY = -this.height + 60;
        int maxY = -this.draggedElement.height();

        this.workingOffsets.put(this.draggedElement.id(), new int[]{
                Math.clamp(targetX, minX, maxX),
                Math.clamp(targetY, minY, maxY)
        });
        return true;
    }

    private int snapAxis(int candidate, int defaultVal, int anchorA, int anchorB, boolean isX) {
        if (Math.abs(candidate - defaultVal) <= SNAP_TOLERANCE_PX) {
            return defaultVal;
        }
        if (anchorA != Integer.MIN_VALUE && Math.abs(candidate - anchorA) <= SNAP_TOLERANCE_PX) {
            return anchorA;
        }
        if (anchorB != Integer.MIN_VALUE && Math.abs(candidate - anchorB) <= SNAP_TOLERANCE_PX) {
            return anchorB;
        }
        for (HudLayoutElement other : this.elements) {
            if (other == this.draggedElement) {
                continue;
            }
            int[] otherOffset = this.workingOffsets.get(other.id());
            int otherVal = isX ? otherOffset[0] : otherOffset[1];
            if (Math.abs(candidate - otherVal) <= SNAP_TOLERANCE_PX) {
                return otherVal;
            }
        }
        return candidate;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.draggedElement != null) {
            this.draggedElement = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
