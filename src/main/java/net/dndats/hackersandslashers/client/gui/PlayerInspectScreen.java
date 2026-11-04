package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEquipPlayerAugment;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketUnequipPlayerAugment;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.mixin.accessor.SlotAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/black_inspection_background.png");

    private static final ResourceLocation RUNE_SLOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/rune_slot.png");

    private static final ResourceLocation FRAGMENT_SLOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/shard_slot.png");

    public static final int INSPECT_WIDTH = 195;
    public static final int INSPECT_HEIGHT = 184;

    public static final int DRAWER_WIDTH = 80;   // 4 columns * 18 + 8px padding
    public static final int DRAWER_HEIGHT = 170; // 9 rows * 18 + 8px padding (7px margin top and bottom)

    private static final int ANIMATION_DURATION_MS = 220;

    private static final int RUNE_SLOT_SIZE = 32;
    private static final int FRAGMENT_SLOT_SIZE = 24;

    private static final int RUNE_DIAMOND_RADIUS = 18;
    private static final int FRAGMENT_DIAMOND_RADIUS = 14;

    // Closely packed diamond slots: 1 large rune_slot on top and 3 fragment_slots tucked directly underneath
    private static final int[][] DIAMOND_OFFSETS = new int[][]{
            {140, 70},  // Slot 0: Top (rune_slot)
            {124, 90},  // Slot 1: Left (fragment_slot)
            {156, 90},  // Slot 2: Right (fragment_slot)
            {140, 106}  // Slot 3: Bottom (fragment_slot)
    };

    private final Map<Slot, Integer> originalSlotX = new HashMap<>();
    private final Map<Slot, Integer> originalSlotY = new HashMap<>();
    private final Screen previousScreen;

    private long animStartTime;
    private float currentSlideProgress = 0.0f;
    private boolean ignoreNextMouseRelease = true;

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
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.containerMenu = this.menu;
        }
        this.leftPos = (this.width - (INSPECT_WIDTH + DRAWER_WIDTH)) / 2;
        this.topPos = (this.height - INSPECT_HEIGHT) / 2;

        this.animStartTime = System.currentTimeMillis();
        this.currentSlideProgress = 0.0f;
        this.ignoreNextMouseRelease = true;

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

        // Tooltip rendering for equipped items in diamond slots
        if (this.minecraft != null && this.minecraft.player != null) {
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];
                int radius = (i == 0) ? RUNE_DIAMOND_RADIUS : FRAGMENT_DIAMOND_RADIUS;
                if (isInsideDiamond(mouseX, mouseY, cx, cy, radius)) {
                    ItemStack slotRune = runeData.getRune(i);
                    if (!slotRune.isEmpty()) {
                        guiGraphics.renderTooltip(this.font, slotRune, mouseX, mouseY);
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

            // 4. Render 1 main rune_slot on top and 3 fragment_slots below, rotated into diamonds
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];

                if (i == 0) {
                    drawRotatedSlotTexture(guiGraphics, RUNE_SLOT_TEXTURE, cx, cy, RUNE_SLOT_SIZE);
                } else {
                    drawRotatedSlotTexture(guiGraphics, FRAGMENT_SLOT_TEXTURE, cx, cy, FRAGMENT_SLOT_SIZE);
                }

                ItemStack rune = runeData.getRune(i);
                if (!rune.isEmpty()) {
                    guiGraphics.renderItem(rune, cx - 8, cy - 8);
                    guiGraphics.renderItemDecorations(this.font, rune, cx - 8, cy - 8);
                }
            }
        }
    }

    /**
     * Renders a square slot texture rotated by -45 degrees around its center so that
     * the top-right corner points straight up and the bottom-left corner points straight down.
     */
    private void drawRotatedSlotTexture(GuiGraphics guiGraphics, ResourceLocation texture, int cx, int cy, int size) {
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-45.0f));
        pose.translate(-size / 2.0f, -size / 2.0f, 0);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.blit(texture, 0, 0, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();

        pose.popPose();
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
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        // Prevent hovering or interacting with drawer slots while they are hidden behind the inspect panel
        if (x < INSPECT_WIDTH - 4) {
            return false;
        }
        return super.isHovering(x, y, width, height, mouseX, mouseY);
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
            this.ignoreNextMouseRelease = true;
            returnToVanillaInventory();
            return true;
        }

        // Check left-click (0) and right-click (1) on the 4 diamond augment slots
        if (button == 0 || button == 1) {
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                int cy = this.topPos + DIAMOND_OFFSETS[i][1];
                int radius = (i == 0) ? RUNE_DIAMOND_RADIUS : FRAGMENT_DIAMOND_RADIUS;

                if (isInsideDiamond(mouseX, mouseY, cx, cy, radius)) {
                    this.ignoreNextMouseRelease = true;
                    ItemStack carried = this.menu.getCarried();
                    ItemStack slotRune = runeData.getRune(i);

                    // Shift + Click on an equipped diamond slot: quick-move back into the player's inventory
                    if (Screen.hasShiftDown() && !slotRune.isEmpty()) {
                        if (this.minecraft.player.getInventory().add(slotRune.copy())) {
                            PacketDistributor.sendToServer(new C2S_PacketUnequipPlayerAugment(i, true));
                            runeData.setRune(i, ItemStack.EMPTY);
                            RuneManager.refreshPlayerRuneAttributes(this.minecraft.player);
                            syncCreativeInventorySlotsIfNeeded();
                        }
                        return true;
                    }

                    if (RuneManager.canEquipInSlot(carried, i)) {
                        ItemStack equippedCopy = carried.copyWithCount(1);
                        PacketDistributor.sendToServer(new C2S_PacketEquipPlayerAugment(i, equippedCopy.copy()));

                        carried.shrink(1);
                        if (carried.isEmpty()) {
                            this.menu.setCarried(ItemStack.EMPTY);
                        }

                        if (!slotRune.isEmpty()) {
                            if (this.menu.getCarried().isEmpty()) {
                                this.menu.setCarried(slotRune);
                            } else if (!this.minecraft.player.getInventory().add(slotRune)) {
                                this.minecraft.player.drop(slotRune, false);
                            }
                        }

                        runeData.setRune(i, equippedCopy);
                        RuneManager.refreshPlayerRuneAttributes(this.minecraft.player);
                        syncCreativeInventorySlotsIfNeeded();
                        return true;
                    } else if (carried.isEmpty() && !slotRune.isEmpty()) {
                        PacketDistributor.sendToServer(new C2S_PacketUnequipPlayerAugment(i, false));
                        this.menu.setCarried(slotRune);
                        runeData.setRune(i, ItemStack.EMPTY);
                        RuneManager.refreshPlayerRuneAttributes(this.minecraft.player);
                        return true;
                    }
                    return true;
                }
            }
        }

        // Prevent clicking slots while the drawer is still sliding out
        if (this.currentSlideProgress < 0.95f) {
            this.ignoreNextMouseRelease = true;
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.ignoreNextMouseRelease) {
            this.ignoreNextMouseRelease = false;
            return true;
        }
        if (this.currentSlideProgress < 0.95f) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        if (this.minecraft != null && this.minecraft.player != null) {
            // Shift + Click on an augment inside the inventory drawer: auto-equip into first compatible diamond slot
            if (type == ClickType.QUICK_MOVE && slot != null && slot.hasItem()) {
                ItemStack slotStack = slot.getItem();
                if (RuneManager.getAugmentType(slotStack) != null) {
                    PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
                    int targetDiamond = -1;
                    for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                        if (RuneManager.canEquipInSlot(slotStack, i) && runeData.getRune(i).isEmpty()) {
                            targetDiamond = i;
                            break;
                        }
                    }

                    if (targetDiamond != -1) {
                        ItemStack equippedCopy = slotStack.copyWithCount(1);
                        int invSlotIndex = slot.getSlotIndex();
                        PacketDistributor.sendToServer(new C2S_PacketEquipPlayerAugment(targetDiamond, invSlotIndex, equippedCopy.copy()));

                        slotStack.shrink(1);
                        if (slotStack.isEmpty()) {
                            slot.setByPlayer(ItemStack.EMPTY);
                        } else {
                            slot.setChanged();
                        }

                        runeData.setRune(targetDiamond, equippedCopy);
                        RuneManager.refreshPlayerRuneAttributes(this.minecraft.player);
                        syncCreativeInventorySlotsIfNeeded();
                        return;
                    }
                }
            }

            // Creative mode drawer interaction: keep client cursor intact and sync slots via Creative packet
            if (this.minecraft.gameMode != null && this.minecraft.gameMode.hasInfiniteItems()
                    && this.previousScreen instanceof CreativeModeInventoryScreen) {
                int index = slot != null ? slot.index : slotId;
                this.menu.clicked(index, mouseButton, type, this.minecraft.player);
                syncCreativeInventorySlotsIfNeeded();
                return;
            }
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    /**
     * Synchronizes the 36 main inventory slots to the server when modifying inventory from Creative mode.
     */
    private void syncCreativeInventorySlotsIfNeeded() {
        if (this.minecraft != null && this.minecraft.gameMode != null && this.minecraft.gameMode.hasInfiniteItems()) {
            for (int i = 9; i < 45 && i < this.menu.slots.size(); i++) {
                this.minecraft.gameMode.handleCreativeModeItemAdd(this.menu.slots.get(i).getItem(), i);
            }
        }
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
            ItemStack carried = this.menu.getCarried();
            if (this.previousScreen instanceof AbstractContainerScreen<?> containerScreen) {
                if (this.minecraft.player != null) {
                    this.minecraft.player.containerMenu = containerScreen.getMenu();
                }
                if (containerScreen.getMenu() != this.menu && !carried.isEmpty()) {
                    this.menu.setCarried(ItemStack.EMPTY);
                    containerScreen.getMenu().setCarried(carried);
                }
                this.minecraft.setScreen(this.previousScreen);
            } else if (this.previousScreen != null) {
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
}
