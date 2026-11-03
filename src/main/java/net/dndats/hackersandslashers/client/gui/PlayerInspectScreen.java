package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEquipPlayerRune;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketUnequipPlayerRune;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.dndats.hackersandslashers.mixin.accessor.SlotAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom player inspect screen allowing socketing and inspection of character-bound runes.
 * Features a 9-sliced black inspection card with a sliding vertical inventory drawer that
 * smoothly emerges from behind the main panel on enter, and immediately returns to the vanilla
 * inventory on exit.
 */
public class PlayerInspectScreen extends AbstractContainerScreen<InventoryMenu> {

    private static final ResourceLocation BLACK_BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/gui/black_inspection_background.png");

    public static final int INSPECT_WIDTH = 195;
    public static final int INSPECT_HEIGHT = 184;

    public static final int DRAWER_WIDTH = 80;   // 4 columns * 18 + 8px padding
    public static final int DRAWER_HEIGHT = 170; // 9 rows * 18 + 8px padding (7px margin top and bottom)

    private static final int ANIMATION_DURATION_MS = 220;
    private static final int DIAMOND_RADIUS = 13;

    // Diamond slots relative to the inspect card center
    private static final int[][] DIAMOND_OFFSETS = new int[][]{
            {140, 60},  // Slot 0: Top
            {116, 92},  // Slot 1: Left
            {164, 92},  // Slot 2: Right
            {140, 124}  // Slot 3: Bottom
    };

    private final Map<Slot, Integer> originalSlotX = new HashMap<>();
    private final Map<Slot, Integer> originalSlotY = new HashMap<>();
    private final Screen previousScreen;

    private long animStartTime;
    private float currentSlideProgress = 0.0f;

    public PlayerInspectScreen(InventoryMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    public PlayerInspectScreen(InventoryMenu menu, Inventory inventory, Component title, Screen previousScreen) {
        super(menu, inventory, title);
        this.previousScreen = previousScreen;
        this.imageWidth = INSPECT_WIDTH + DRAWER_WIDTH;
        this.imageHeight = INSPECT_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - (INSPECT_WIDTH + DRAWER_WIDTH)) / 2;
        this.topPos = (this.height - INSPECT_HEIGHT) / 2;

        this.animStartTime = System.currentTimeMillis();
        this.currentSlideProgress = 0.0f;

        // Cache original vanilla slot positions before rearranging (preserve if resizing screen)
        if (this.originalSlotX.isEmpty()) {
            for (Slot slot : this.menu.slots) {
                this.originalSlotX.put(slot, slot.x);
                this.originalSlotY.put(slot, slot.y);
            }
        }

        // Park non-inventory vanilla slots (crafting, armor, offhand) offscreen
        parkUnusedSlots();
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateAnimationProgress();

        // Update real slot positions relative to leftPos and topPos to match the animated drawer position
        updateInventorySlotPositions();

        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // Tooltip rendering for diamond rune slots
        if (this.minecraft != null && this.minecraft.player != null) {
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];
                if (isInsideDiamond(mouseX, mouseY, cx, cy, DIAMOND_RADIUS)) {
                    ItemStack slotRune = runeData.getRune(i);
                    if (!slotRune.isEmpty()) {
                        guiGraphics.renderTooltip(this.font, slotRune, mouseX, mouseY);
                    } else {
                        guiGraphics.renderTooltip(this.font, Component.translatable("gui.hackersandslashers.empty_rune_slot"), mouseX, mouseY);
                    }
                    break;
                }
            }
        }

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // Suppress default vanilla labels ("Crafting", "Inventory") for clean aesthetics
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int localDrawerY = (INSPECT_HEIGHT - DRAWER_HEIGHT) / 2; // 7px margin top and bottom
        int localDrawerHiddenX = INSPECT_WIDTH - DRAWER_WIDTH;
        int localDrawerTargetX = INSPECT_WIDTH - 2;

        int localDrawerX = (int) Mth.lerp(this.currentSlideProgress, localDrawerHiddenX, localDrawerTargetX);
        int screenDrawerX = this.leftPos + localDrawerX;
        int screenDrawerY = this.topPos + localDrawerY;

        // 1. Draw Vertical Inventory Drawer (Rendered FIRST so it sits behind the inspect panel)
        renderInventoryDrawer(guiGraphics, screenDrawerX, screenDrawerY);

        // 2. Draw 9-Sliced Black Inspection Background (Rendered OVER the drawer)
        drawNineSlice(guiGraphics, BLACK_BACKGROUND, this.leftPos, this.topPos, INSPECT_WIDTH, INSPECT_HEIGHT, 15, 14, 4, 4, 4, 4);

        // 3. Render 3D player on the left of the inspect card
        if (this.minecraft != null && this.minecraft.player != null) {
            int pX1 = this.leftPos + 16;
            int pY1 = this.topPos + 16;
            int pX2 = this.leftPos + 86;
            int pY2 = this.topPos + 168;

            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    guiGraphics,
                    pX1, pY1, pX2, pY2,
                    50, 0.0625F,
                    mouseX, mouseY,
                    this.minecraft.player
            );

            // 4. Render 4 diamond socket slots on the right of the inspect card
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];

                boolean isHovered = isInsideDiamond(mouseX, mouseY, cx, cy, DIAMOND_RADIUS);
                int fillColor = isHovered ? 0xFF2A2A38 : 0xFF181724;
                int borderColor = isHovered ? 0xFF817EBF : 0xFF353450;

                drawDiamond(guiGraphics, cx, cy, DIAMOND_RADIUS, fillColor, borderColor);

                ItemStack rune = runeData.getRune(i);
                if (!rune.isEmpty()) {
                    guiGraphics.renderItem(rune, cx - 8, cy - 8);
                    guiGraphics.renderItemDecorations(this.font, rune, cx - 8, cy - 8);
                }
            }
        }
    }

    @Override
    protected void renderSlot(@NotNull GuiGraphics guiGraphics, @NotNull Slot slot) {
        // Prevent slots still hidden behind the black inspect panel from rendering items on top
        if (slot.x < INSPECT_WIDTH - 4) {
            return;
        }
        super.renderSlot(guiGraphics, slot);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        // Clicking on the 3D player immediately returns to the vanilla inventory
        int pX1 = this.leftPos + 16;
        int pY1 = this.topPos + 16;
        int pX2 = this.leftPos + 86;
        int pY2 = this.topPos + 168;
        if (mouseX >= pX1 && mouseX <= pX2 && mouseY >= pY1 && mouseY <= pY2) {
            returnToVanillaInventory();
            return true;
        }

        // Check clicks on the 4 diamond slots
        if (button == 0) {
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];

                if (isInsideDiamond(mouseX, mouseY, cx, cy, DIAMOND_RADIUS)) {
                    ItemStack carried = this.menu.getCarried();
                    ItemStack slotRune = runeData.getRune(i);

                    if (!carried.isEmpty() && carried.getItem() instanceof RuneItem) {
                        PacketDistributor.sendToServer(new C2S_PacketEquipPlayerRune(i));

                        ItemStack equippedCopy = carried.copyWithCount(1);
                        carried.shrink(1);
                        if (carried.isEmpty()) {
                            this.menu.setCarried(ItemStack.EMPTY);
                        }

                        if (!slotRune.isEmpty()) {
                            if (this.menu.getCarried().isEmpty()) {
                                this.menu.setCarried(slotRune);
                            }
                        }

                        runeData.setRune(i, equippedCopy);
                        return true;
                    } else if (carried.isEmpty() && !slotRune.isEmpty()) {
                        PacketDistributor.sendToServer(new C2S_PacketUnequipPlayerRune(i));
                        this.menu.setCarried(slotRune);
                        runeData.setRune(i, ItemStack.EMPTY);
                        return true;
                    }
                }
            }
        }

        // Prevent clicking slots while the drawer is still sliding out
        if (this.currentSlideProgress < 0.95f) {
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // ESC (256) or Inventory Key ('E') immediately returns to vanilla inventory
        if (keyCode == 256 || (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode))) {
            returnToVanillaInventory();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        restoreSlotPositions();
        super.onClose();
    }

    /**
     * Immediately restores vanilla coordinates and transitions back to the previous screen or vanilla inventory.
     */
    private void returnToVanillaInventory() {
        restoreSlotPositions();
        if (this.minecraft != null) {
            if (this.previousScreen != null) {
                this.minecraft.setScreen(this.previousScreen);
            } else if (this.minecraft.player != null) {
                this.minecraft.setScreen(new InventoryScreen(this.minecraft.player));
            }
        }
    }

    /**
     * Updates slide progress using cubic easing curve for smooth slide-out motion on enter.
     */
    private void updateAnimationProgress() {
        long elapsed = System.currentTimeMillis() - this.animStartTime;
        float t = Mth.clamp((float) elapsed / ANIMATION_DURATION_MS, 0.0f, 1.0f);
        this.currentSlideProgress = 1.0f - (float) Math.pow(1.0f - t, 3.0f);
    }

    /**
     * Repositions the 36 inventory slots (9 to 44) into a 4x9 grid aligned with the drawer.
     * Coordinates are specified relative to leftPos and topPos as required by AbstractContainerScreen.
     */
    private void updateInventorySlotPositions() {
        int localDrawerY = (INSPECT_HEIGHT - DRAWER_HEIGHT) / 2;
        int localDrawerHiddenX = INSPECT_WIDTH - DRAWER_WIDTH;
        int localDrawerTargetX = INSPECT_WIDTH - 2;
        int localDrawerX = (int) Mth.lerp(this.currentSlideProgress, localDrawerHiddenX, localDrawerTargetX);

        for (int i = 0; i < 36; i++) {
            int slotIndex = 9 + i;
            if (slotIndex < this.menu.slots.size()) {
                Slot slot = this.menu.slots.get(slotIndex);
                int col = i % 4;
                int row = i / 4;
                SlotAccessor accessor = (SlotAccessor) slot;
                accessor.hackersandslashers$setX(localDrawerX + 4 + col * 18 + 1);
                accessor.hackersandslashers$setY(localDrawerY + 4 + row * 18 + 1);
            }
        }
    }

    /**
     * Moves unused vanilla slots offscreen so they do not interfere.
     */
    private void parkUnusedSlots() {
        for (int i = 0; i <= 8; i++) {
            if (i < this.menu.slots.size()) {
                Slot slot = this.menu.slots.get(i);
                SlotAccessor accessor = (SlotAccessor) slot;
                accessor.hackersandslashers$setX(-9999);
                accessor.hackersandslashers$setY(-9999);
            }
        }
        if (45 < this.menu.slots.size()) {
            Slot slot = this.menu.slots.get(45);
            SlotAccessor accessor = (SlotAccessor) slot;
            accessor.hackersandslashers$setX(-9999);
            accessor.hackersandslashers$setY(-9999);
        }
    }

    /**
     * Restores all slots to their original vanilla coordinates.
     */
    private void restoreSlotPositions() {
        for (Map.Entry<Slot, Integer> entry : this.originalSlotX.entrySet()) {
            ((SlotAccessor) entry.getKey()).hackersandslashers$setX(entry.getValue());
        }
        for (Map.Entry<Slot, Integer> entry : this.originalSlotY.entrySet()) {
            ((SlotAccessor) entry.getKey()).hackersandslashers$setY(entry.getValue());
        }
    }

    /**
     * Renders the vertical inventory drawer frame and 4x9 slot cells.
     */
    private void renderInventoryDrawer(GuiGraphics guiGraphics, int x, int y) {
        // Drawer body background & outer border
        guiGraphics.fill(x, y, x + DRAWER_WIDTH, y + DRAWER_HEIGHT, 0xF0100F18);
        guiGraphics.fill(x, y, x + DRAWER_WIDTH, y + 1, 0xFF242236);
        guiGraphics.fill(x, y + DRAWER_HEIGHT - 1, x + DRAWER_WIDTH, y + DRAWER_HEIGHT, 0xFF242236);
        guiGraphics.fill(x + DRAWER_WIDTH - 1, y, x + DRAWER_WIDTH, y + DRAWER_HEIGHT, 0xFF242236);

        // Render 4x9 slot cell frames
        for (int row = 0; row < 9; row++) {
            for (int col = 0; col < 4; col++) {
                int cellX = x + 4 + col * 18;
                int cellY = y + 4 + row * 18;
                guiGraphics.fill(cellX, cellY, cellX + 18, cellY + 18, 0xFF212030);
                guiGraphics.fill(cellX + 1, cellY + 1, cellX + 17, cellY + 17, 0xFF12111D);
            }
        }
    }

    /**
     * Renders a scalable 9-slice frame from a texture atlas.
     */
    private void drawNineSlice(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height,
                               int texWidth, int texHeight, int cLeft, int cTop, int cRight, int cBottom) {
        int centerW = width - cLeft - cRight;
        int centerH = height - cTop - cBottom;
        int texCenterW = texWidth - cLeft - cRight;
        int texCenterH = texHeight - cTop - cBottom;

        // Corners
        guiGraphics.blit(texture, x, y, 0, 0, cLeft, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y, texWidth - cRight, 0, cRight, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x, y + height - cBottom, 0, texHeight - cBottom, cLeft, cBottom, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y + height - cBottom, texWidth - cRight, texHeight - cBottom, cRight, cBottom, texWidth, texHeight);

        // Edges
        guiGraphics.blit(texture, x + cLeft, y, centerW, cTop, (float) cLeft, 0f, texCenterW, cTop, texWidth, texHeight);
        guiGraphics.blit(texture, x + cLeft, y + height - cBottom, centerW, cBottom, (float) cLeft, (float) (texHeight - cBottom), texCenterW, cBottom, texWidth, texHeight);
        guiGraphics.blit(texture, x, y + cTop, cLeft, centerH, 0f, (float) cTop, cLeft, texCenterH, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - cRight, y + cTop, cRight, centerH, (float) (texWidth - cRight), (float) cTop, cRight, texCenterH, texWidth, texHeight);

        // Center
        guiGraphics.blit(texture, x + cLeft, y + cTop, centerW, centerH, (float) cLeft, (float) cTop, texCenterW, texCenterH, texWidth, texHeight);
    }

    /**
     * Checks if coordinates fall within a rhombus/diamond with the given center and radius.
     */
    private boolean isInsideDiamond(double x, double y, int cx, int cy, int radius) {
        return Math.abs(x - cx) + Math.abs(y - cy) <= radius;
    }

    /**
     * Renders a pixel-perfect filled diamond shape with a highlighted border.
     */
    private void drawDiamond(GuiGraphics guiGraphics, int cx, int cy, int radius, int fillColor, int borderColor) {
        for (int dy = -radius; dy <= radius; dy++) {
            int halfW = radius - Math.abs(dy);
            guiGraphics.fill(cx - halfW, cy + dy, cx + halfW + 1, cy + dy + 1, fillColor);

            guiGraphics.fill(cx - halfW, cy + dy, cx - halfW + 1, cy + dy + 1, borderColor);
            guiGraphics.fill(cx + halfW, cy + dy, cx + halfW + 1, cy + dy + 1, borderColor);
        }
    }
}
