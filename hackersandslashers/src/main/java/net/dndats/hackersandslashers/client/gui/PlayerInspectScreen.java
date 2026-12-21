package net.dndats.hackersandslashers.client.gui;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.effects.ModShaders;
import net.dndats.hackersandslashers.client.gui.inspection.InspectionManager;
import net.dndats.hackersandslashers.common.data.PlayerArtifactData;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEquipPlayerArtifact;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketEquipPlayerAugment;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketUnequipPlayerArtifact;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketUnequipPlayerAugment;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.manager.ArtifactManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.mixin.accessor.SlotAccessor;
import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.ShaderInstance;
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
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PlayerInspectScreen extends AbstractContainerScreen<InventoryMenu> {

    private static final ResourceLocation MAIN_BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/player_inspection_backgrond.png");

    private static final ResourceLocation SIDE_BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/player_inspection_side.png");

    private static final ResourceLocation RUNE_SLOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/rune_slot.png");

    private static final ResourceLocation FRAGMENT_SLOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/shard_slot.png");

    private static final ResourceLocation ARTIFACT_SLOT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/screens/player_inspection/artifact_slot.png");

    public static final int MAIN_WIDTH = 176;
    public static final int MAIN_HEIGHT = 190;
    public static final int SIDE_WIDTH = 105;
    public static final int SIDE_HEIGHT = 160;
    private static final int SIDE_OVERLAP = 2;

    private static final int CHAMBER_MIN_X = 3;
    private static final int CHAMBER_MIN_Y = 3;
    private static final int CHAMBER_MAX_X = 173;
    private static final int CHAMBER_MAX_Y = 106;

    private static final int ANIMATION_DURATION_MS = 220;

    private static final int RUNE_SLOT_SIZE = 32;
    private static final int FRAGMENT_SLOT_SIZE = 24;
    private static final int ARTIFACT_SLOT_SIZE = 24;
    private static final int ARTIFACT_INNER_OFFSET = 4;
    private static final int ARTIFACT_SLOT_GAP = 4;
    private static final int ARTIFACT_ROW_OFFSET_X = 12;
    private static final int ARTIFACT_ROW_OFFSET_Y = 127;
    private static final float ARTIFACT_DIORAMA_OFFSET_Y = -12.0f;
    private static final int RUNE_DIAMOND_RADIUS = 18;
    private static final int FRAGMENT_DIAMOND_RADIUS = 14;
    private static final int DEFAULT_RUNE_COLOR = 0xFFA855F7;

    private static final int[][] DIAMOND_OFFSETS = new int[][]{
            {88, 36},
            {72, 56},
            {104, 56},
            {88, 72}
    };

    private final Map<Slot, Integer> originalSlotX = new HashMap<>();
    private final Map<Slot, Integer> originalSlotY = new HashMap<>();
    private final Screen previousScreen;
    private final InspectionSmokeEffect smokeEffect = new InspectionSmokeEffect();

    private String activeInspectAnim = null;
    private boolean inspectionAnimSynced = false;
    private long animStartTime;
    private float currentSlideProgress = 0.0f;
    private boolean ignoreNextMouseRelease = true;

    public PlayerInspectScreen(InventoryMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, null);
    }

    public PlayerInspectScreen(InventoryMenu menu, Inventory inventory, Component title, Screen previousScreen) {
        super(menu, inventory, title);
        this.previousScreen = previousScreen;
        this.imageWidth = MAIN_WIDTH;
        this.imageHeight = MAIN_HEIGHT;
    }

    public static void openFrom(@Nullable Screen sourceScreen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (sourceScreen instanceof AbstractContainerScreen<?> containerScreen
                && containerScreen.getMenu() != mc.player.inventoryMenu) {
            ItemStack carried = containerScreen.getMenu().getCarried();
            if (!carried.isEmpty()) {
                containerScreen.getMenu().setCarried(ItemStack.EMPTY);
                mc.player.inventoryMenu.setCarried(carried);
            }
        }
        mc.setScreen(new PlayerInspectScreen(
                mc.player.inventoryMenu,
                mc.player.getInventory(),
                Component.translatable("gui.hackersandslashers.player_inspect"),
                sourceScreen
        ));
    }

    public int getMainPanelX() {
        return this.leftPos;
    }

    public int getMainPanelY() {
        return this.topPos;
    }

    public Screen getPreviousScreen() {
        return this.previousScreen;
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft == null || this.minecraft.player == null
                || !InspectionManager.hasAvailableSections(this.minecraft.player)) {
            returnToVanillaInventory();
            return;
        }
        this.minecraft.player.containerMenu = this.menu;
        this.leftPos = (this.width - MAIN_WIDTH) / 2;
        this.topPos = (this.height - MAIN_HEIGHT) / 2;

        this.animStartTime = System.currentTimeMillis();
        this.currentSlideProgress = 0.0f;
        this.ignoreNextMouseRelease = true;

        if (this.originalSlotX.isEmpty()) {
            for (Slot slot : this.menu.slots) {
                this.originalSlotX.put(slot, slot.x);
                this.originalSlotY.put(slot, slot.y);
            }
        }

        parkUnusedSlots();
        layoutInventorySlots();

        this.smokeEffect.clear();
        this.activeInspectAnim = null;
        this.inspectionAnimSynced = false;
        syncInspectionAnimation();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        syncInspectionAnimation();
    }

    private void syncInspectionAnimation() {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(this.minecraft.player);
        String desiredAnim = stances != null ? stances.getOnInspect(this.minecraft.player) : null;
        if (!this.inspectionAnimSynced || !Objects.equals(desiredAnim, this.activeInspectAnim)) {
            this.inspectionAnimSynced = true;
            this.activeInspectAnim = desiredAnim;
            if (desiredAnim != null && !desiredAnim.isBlank()) {
                PlayerAnimator.playInspectionAnimation(this.minecraft.player, desiredAnim);
            } else {
                PlayerAnimator.stopInspectionAnimation(this.minecraft.player);
            }
        }
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateAnimationProgress();

        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (this.minecraft != null && this.minecraft.player != null) {
            if (hasAugmentSection()) {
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

            if (hasArtifactSection()) {
                int hoveredArtifact = findHoveredArtifactSlot(mouseX, mouseY);
                if (hoveredArtifact != -1) {
                    ItemStack slotArtifact = this.minecraft.player
                            .getData(ModDataAttachments.PLAYER_ARTIFACT_DATA)
                            .getArtifact(hoveredArtifact);
                    if (!slotArtifact.isEmpty()) {
                        guiGraphics.renderTooltip(this.font, slotArtifact, mouseX, mouseY);
                    }
                }
            }
        }

        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int mainX = this.leftPos;
        int mainY = this.topPos;

        int sideX = computeSideX(mainX);
        int sideY = computeSideY(mainY);
        boolean showArtifacts = hasArtifactSection();

        guiGraphics.blit(SIDE_BACKGROUND, sideX, sideY, 0, 0, SIDE_WIDTH, SIDE_HEIGHT, SIDE_WIDTH, SIDE_HEIGHT);

        if (this.minecraft != null && this.minecraft.player != null) {
            int visibleLeft = sideX + 3;
            int visibleRight = Math.min(sideX + SIDE_WIDTH - 2, mainX);
            if (visibleRight > visibleLeft + 4) {
                guiGraphics.enableScissor(visibleLeft, sideY + 3, visibleRight, sideY + SIDE_HEIGHT - 3);
                PlayerDioramaRenderer.render(
                        guiGraphics, sideX, sideY, SIDE_WIDTH, SIDE_HEIGHT,
                        this.minecraft.player, showArtifacts ? ARTIFACT_DIORAMA_OFFSET_Y : 0.0f
                );
                if (showArtifacts) {
                    renderArtifactSlots(guiGraphics, sideX, sideY);
                }
                guiGraphics.disableScissor();
            }
        }

        guiGraphics.blit(MAIN_BACKGROUND, mainX, mainY, 0, 0, MAIN_WIDTH, MAIN_HEIGHT, MAIN_WIDTH, MAIN_HEIGHT);

        if (this.minecraft != null && this.minecraft.player != null && hasAugmentSection()) {
            PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            ItemStack mainRune = runeData.getRune(0);
            int mainRuneColor = resolveAugmentColor(mainRune);

            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                int cx = mainX + DIAMOND_OFFSETS[i][0];
                int cy = mainY + DIAMOND_OFFSETS[i][1];
                ItemStack slotStack = runeData.getRune(i);
                boolean hasSlotRune = !slotStack.isEmpty();
                int slotColor = hasSlotRune ? resolveAugmentColor(slotStack) : 0xFFFFFFFF;
                if (i == 0) {
                    drawRotatedSlotTexture(guiGraphics, RUNE_SLOT_TEXTURE, cx, cy, RUNE_SLOT_SIZE, hasSlotRune, slotColor);
                } else {
                    drawRotatedSlotTexture(guiGraphics, FRAGMENT_SLOT_TEXTURE, cx, cy, FRAGMENT_SLOT_SIZE, hasSlotRune, slotColor);
                }
            }

            this.smokeEffect.tickAndRenderBack(
                    guiGraphics, mainX, mainY,
                    CHAMBER_MIN_X, CHAMBER_MIN_Y, CHAMBER_MAX_X, CHAMBER_MAX_Y,
                    DIAMOND_OFFSETS[0][0], DIAMOND_OFFSETS[0][1],
                    mainRune, mainRuneColor
            );

            for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                ItemStack rune = runeData.getRune(i);
                if (!rune.isEmpty()) {
                    int cx = mainX + DIAMOND_OFFSETS[i][0];
                    int cy = mainY + DIAMOND_OFFSETS[i][1];
                    guiGraphics.renderItem(rune, cx - 8, cy - 8);
                    guiGraphics.renderItemDecorations(this.font, rune, cx - 8, cy - 8);
                }
            }

            this.smokeEffect.renderFrontWrap(
                    guiGraphics, mainX, mainY,
                    CHAMBER_MIN_X, CHAMBER_MIN_Y, CHAMBER_MAX_X, CHAMBER_MAX_Y,
                    DIAMOND_OFFSETS[0][0], DIAMOND_OFFSETS[0][1],
                    mainRune, mainRuneColor
            );
        }
    }

    private void drawRotatedSlotTexture(GuiGraphics guiGraphics, ResourceLocation texture, int cx, int cy, int size,
                                        boolean hasRune, int runeColor) {
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-45.0f));
        pose.translate(-size / 2.0f, -size / 2.0f, 0);

        ShaderInstance shader = ModShaders.getInspectionSlotShader();
        if (shader == null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            guiGraphics.blit(texture, 0, 0, 0, 0, size, size, size, size);
            RenderSystem.disableBlend();
            pose.popPose();
            return;
        }

        guiGraphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        float r = ((runeColor >> 16) & 0xFF) / 255.0f;
        float g = ((runeColor >> 8) & 0xFF) / 255.0f;
        float b = (runeColor & 0xFF) / 255.0f;

        Uniform uColor = shader.getUniform("RuneColor");
        if (uColor != null) {
            uColor.set(r, g, b);
        }
        Uniform uHasRune = shader.getUniform("HasRune");
        if (uHasRune != null) {
            uHasRune.set(hasRune ? 1.0f : 0.0f);
        }

        Matrix4f matrix = pose.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, 0.0f, 0.0f, 0.0f).setUv(0.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, 0.0f, size, 0.0f).setUv(0.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, size, size, 0.0f).setUv(1.0f, 1.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);
        buffer.addVertex(matrix, size, 0.0f, 0.0f).setUv(1.0f, 0.0f).setColor(1.0f, 1.0f, 1.0f, 1.0f);

        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, texture);
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int mouseButton) {
        int sideY = guiTop + (MAIN_HEIGHT - SIDE_HEIGHT) / 2;
        boolean insideSide = mouseX >= guiLeft - SIDE_WIDTH + SIDE_OVERLAP && mouseX < guiLeft
                && mouseY >= sideY && mouseY < sideY + SIDE_HEIGHT;
        if (insideSide) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, mouseButton);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        for (GuiEventListener child : this.children()) {
            if (child.mouseClicked(mouseX, mouseY, button)) {
                this.setFocused(child);
                if (button == 0) {
                    this.setDragging(true);
                }
                this.ignoreNextMouseRelease = true;
                return true;
            }
        }

        if (button == 0 || button == 1) {
            if (hasArtifactSection()) {
                int artifactSlot = findHoveredArtifactSlot(mouseX, mouseY);
                if (artifactSlot != -1) {
                    this.ignoreNextMouseRelease = true;
                    handleArtifactSlotClick(artifactSlot);
                    return true;
                }
            }

            if (hasAugmentSection()) {
                PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
                for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
                    int cx = this.leftPos + DIAMOND_OFFSETS[i][0];
                    int cy = this.topPos + DIAMOND_OFFSETS[i][1];
                    int radius = (i == 0) ? RUNE_DIAMOND_RADIUS : FRAGMENT_DIAMOND_RADIUS;

                    if (isInsideDiamond(mouseX, mouseY, cx, cy, radius)) {
                        this.ignoreNextMouseRelease = true;
                        ItemStack carried = this.menu.getCarried();
                        ItemStack slotRune = runeData.getRune(i);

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
                            swapIntoMenuCursor(carried, slotRune);
                            runeData.setRune(i, equippedCopy);
                            triggerEquipVisuals(i, equippedCopy);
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
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.ignoreNextMouseRelease) {
            this.ignoreNextMouseRelease = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        if (this.minecraft == null || this.minecraft.player == null) {
            super.slotClicked(slot, slotId, mouseButton, type);
            return;
        }

        if (type == ClickType.QUICK_MOVE && slot != null && slot.hasItem()
                && (tryQuickMoveAugment(slot) || tryQuickMoveArtifact(slot))) {
            return;
        }

        if (this.minecraft.gameMode != null && this.minecraft.gameMode.hasInfiniteItems()
                && this.previousScreen instanceof CreativeModeInventoryScreen) {
            int index = slot != null ? slot.index : slotId;
            this.menu.clicked(index, mouseButton, type, this.minecraft.player);
            syncCreativeInventorySlotsIfNeeded();
            return;
        }

        super.slotClicked(slot, slotId, mouseButton, type);
    }

    private boolean tryQuickMoveAugment(Slot slot) {
        if (this.minecraft == null || this.minecraft.player == null || !hasAugmentSection()) {
            return false;
        }
        ItemStack slotStack = slot.getItem();
        if (RuneManager.getAugmentType(slotStack) == null) {
            return false;
        }
        PlayerRuneData runeData = this.minecraft.player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        int targetDiamond = findFirstAvailableAugmentSlot(runeData, slotStack);
        if (targetDiamond == -1) {
            return false;
        }

        ItemStack equippedCopy = slotStack.copyWithCount(1);
        PacketDistributor.sendToServer(new C2S_PacketEquipPlayerAugment(targetDiamond, slot.getSlotIndex(), equippedCopy.copy()));

        slotStack.shrink(1);
        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        runeData.setRune(targetDiamond, equippedCopy);
        triggerEquipVisuals(targetDiamond, equippedCopy);
        RuneManager.refreshPlayerRuneAttributes(this.minecraft.player);
        syncCreativeInventorySlotsIfNeeded();
        return true;
    }

    private int findFirstAvailableAugmentSlot(PlayerRuneData runeData, ItemStack stack) {
        for (int i = 0; i < DIAMOND_OFFSETS.length; i++) {
            if (RuneManager.canEquipInSlot(stack, i) && runeData.getRune(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private boolean hasAugmentSection() {
        return !RuneDefinitionLoader.INSTANCE.getAllRunes().isEmpty();
    }

    private boolean hasArtifactSection() {
        return !ArtifactLoader.INSTANCE.getAllArtifacts().isEmpty();
    }

    private int computeSideX(int mainX) {
        int sideHiddenX = mainX + 4;
        int sideTargetX = mainX - SIDE_WIDTH + SIDE_OVERLAP;
        return (int) Mth.lerp(this.currentSlideProgress, sideHiddenX, sideTargetX);
    }

    private int computeSideY(int mainY) {
        return mainY + (MAIN_HEIGHT - SIDE_HEIGHT) / 2;
    }

    private int getArtifactSlotX(int sideX, int slotIndex) {
        return sideX + ARTIFACT_ROW_OFFSET_X + slotIndex * (ARTIFACT_SLOT_SIZE + ARTIFACT_SLOT_GAP);
    }

    private int getArtifactSlotY(int sideY) {
        return sideY + ARTIFACT_ROW_OFFSET_Y;
    }

    private void renderArtifactSlots(GuiGraphics guiGraphics, int sideX, int sideY) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        PlayerArtifactData artifactData = this.minecraft.player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        int slotY = getArtifactSlotY(sideY);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < PlayerArtifactData.SLOT_COUNT; i++) {
            int slotX = getArtifactSlotX(sideX, i);
            guiGraphics.blit(ARTIFACT_SLOT_TEXTURE, slotX, slotY, 0, 0, ARTIFACT_SLOT_SIZE, ARTIFACT_SLOT_SIZE, ARTIFACT_SLOT_SIZE, ARTIFACT_SLOT_SIZE);
            ItemStack stack = artifactData.getArtifact(i);
            if (!stack.isEmpty()) {
                int itemX = slotX + ARTIFACT_INNER_OFFSET;
                int itemY = slotY + ARTIFACT_INNER_OFFSET;
                guiGraphics.renderItem(stack, itemX, itemY);
                guiGraphics.renderItemDecorations(this.font, stack, itemX, itemY);
            }
        }
        RenderSystem.disableBlend();
    }

    private int findHoveredArtifactSlot(double mouseX, double mouseY) {
        int sideX = computeSideX(this.leftPos);
        int sideY = computeSideY(this.topPos);
        int visibleRight = Math.min(sideX + SIDE_WIDTH - 2, this.leftPos);
        int slotY = getArtifactSlotY(sideY);
        if (mouseY < slotY || mouseY >= slotY + ARTIFACT_SLOT_SIZE) {
            return -1;
        }
        for (int i = 0; i < PlayerArtifactData.SLOT_COUNT; i++) {
            int slotX = getArtifactSlotX(sideX, i);
            if (mouseX >= slotX && mouseX < Math.min(slotX + ARTIFACT_SLOT_SIZE, visibleRight)) {
                return i;
            }
        }
        return -1;
    }

    private void handleArtifactSlotClick(int slotIndex) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        PlayerArtifactData artifactData = this.minecraft.player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        ItemStack carried = this.menu.getCarried();
        ItemStack slotStack = artifactData.getArtifact(slotIndex);

        if (Screen.hasShiftDown() && !slotStack.isEmpty()) {
            if (this.minecraft.player.getInventory().add(slotStack.copy())) {
                PacketDistributor.sendToServer(new C2S_PacketUnequipPlayerArtifact(slotIndex, true));
                artifactData.setArtifact(slotIndex, ItemStack.EMPTY);
                syncCreativeInventorySlotsIfNeeded();
            }
            return;
        }

        if (ArtifactManager.canEquipInSlot(carried, slotIndex)) {
            ItemStack equippedCopy = carried.copyWithCount(1);
            PacketDistributor.sendToServer(new C2S_PacketEquipPlayerArtifact(slotIndex, equippedCopy.copy()));
            swapIntoMenuCursor(carried, slotStack);
            artifactData.setArtifact(slotIndex, equippedCopy);
            syncCreativeInventorySlotsIfNeeded();
            return;
        }

        if (carried.isEmpty() && !slotStack.isEmpty()) {
            PacketDistributor.sendToServer(new C2S_PacketUnequipPlayerArtifact(slotIndex, false));
            this.menu.setCarried(slotStack);
            artifactData.setArtifact(slotIndex, ItemStack.EMPTY);
        }
    }

    private boolean tryQuickMoveArtifact(Slot slot) {
        if (this.minecraft == null || this.minecraft.player == null || !hasArtifactSection()) {
            return false;
        }
        ItemStack slotStack = slot.getItem();
        if (!ArtifactManager.canEquipInSlot(slotStack, 0)) {
            return false;
        }
        PlayerArtifactData artifactData = this.minecraft.player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        int targetSlot = -1;
        for (int i = 0; i < PlayerArtifactData.SLOT_COUNT; i++) {
            if (artifactData.getArtifact(i).isEmpty()) {
                targetSlot = i;
                break;
            }
        }
        if (targetSlot == -1) {
            return false;
        }

        ItemStack equippedCopy = slotStack.copyWithCount(1);
        PacketDistributor.sendToServer(new C2S_PacketEquipPlayerArtifact(targetSlot, slot.getSlotIndex(), equippedCopy.copy()));

        slotStack.shrink(1);
        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        artifactData.setArtifact(targetSlot, equippedCopy);
        syncCreativeInventorySlotsIfNeeded();
        return true;
    }

    private void swapIntoMenuCursor(ItemStack carried, ItemStack previousSlotItem) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        carried.shrink(1);
        if (carried.isEmpty()) {
            this.menu.setCarried(ItemStack.EMPTY);
        }
        if (!previousSlotItem.isEmpty()) {
            if (this.menu.getCarried().isEmpty()) {
                this.menu.setCarried(previousSlotItem);
            } else if (!this.minecraft.player.getInventory().add(previousSlotItem)) {
                this.minecraft.player.drop(previousSlotItem, false);
            }
        }
    }

    private void triggerEquipVisuals(int slotIndex, ItemStack equippedStack) {
        int color = resolveAugmentColor(equippedStack);
        this.smokeEffect.spawnEquipDustBurst(DIAMOND_OFFSETS[slotIndex][0], DIAMOND_OFFSETS[slotIndex][1], color);
    }

    private int resolveAugmentColor(ItemStack stack) {
        RuneDefinition def = RuneManager.getRuneDefinition(stack);
        return (def != null && def.colorModifier() != 0) ? def.colorModifier() : DEFAULT_RUNE_COLOR;
    }

    private void syncCreativeInventorySlotsIfNeeded() {
        if (this.minecraft != null && this.minecraft.gameMode != null && this.minecraft.gameMode.hasInfiniteItems()) {
            for (int i = 9; i < 45 && i < this.menu.slots.size(); i++) {
                this.minecraft.gameMode.handleCreativeModeItemAdd(this.menu.slots.get(i).getItem(), i);
            }
        }
    }

    @Override
    public void removed() {
        this.activeInspectAnim = null;
        if (this.minecraft != null && this.minecraft.player != null) {
            PlayerAnimator.stopInspectionAnimation(this.minecraft.player);
        }
        super.removed();
    }

    @Override
    public void onClose() {
        this.activeInspectAnim = null;
        if (this.minecraft != null && this.minecraft.player != null) {
            PlayerAnimator.stopInspectionAnimation(this.minecraft.player);
        }
        restoreSlotPositions();
        super.onClose();
    }

    public void returnToVanillaInventory() {
        this.activeInspectAnim = null;
        if (this.minecraft != null && this.minecraft.player != null) {
            PlayerAnimator.stopInspectionAnimation(this.minecraft.player);
        }
        restoreSlotPositions();
        if (this.minecraft == null) {
            return;
        }
        switch (this.previousScreen) {
            case AbstractContainerScreen<?> containerScreen -> {
                if (this.minecraft.player != null) {
                    this.minecraft.player.containerMenu = containerScreen.getMenu();
                }
                ItemStack carried = this.menu.getCarried();
                if (containerScreen.getMenu() != this.menu && !carried.isEmpty()) {
                    this.menu.setCarried(ItemStack.EMPTY);
                    containerScreen.getMenu().setCarried(carried);
                }
                this.minecraft.setScreen(this.previousScreen);
            }
            case Screen screen -> this.minecraft.setScreen(screen);
            case null -> {
                if (this.minecraft.player != null) {
                    this.minecraft.setScreen(new InventoryScreen(this.minecraft.player));
                }
            }
        }
    }

    private void updateAnimationProgress() {
        long elapsed = System.currentTimeMillis() - this.animStartTime;
        float t = Mth.clamp((float) elapsed / ANIMATION_DURATION_MS, 0.0f, 1.0f);
        this.currentSlideProgress = 1.0f - (float) Math.pow(1.0f - t, 3.0f);
    }

    private void layoutInventorySlots() {
        for (int i = 0; i < 36; i++) {
            int slotIndex = 9 + i;
            if (slotIndex < this.menu.slots.size()) {
                Slot slot = this.menu.slots.get(slotIndex);
                int col = i % 9;
                int row = i / 9;
                int y = (row < 3) ? (108 + row * 18) : 166;
                SlotAccessor accessor = (SlotAccessor) slot;
                accessor.hackersandslashers$setX(8 + col * 18);
                accessor.hackersandslashers$setY(y);
            }
        }
    }

    private void parkUnusedSlots() {
        for (int i = 0; i <= 8; i++) {
            if (i < this.menu.slots.size()) {
                SlotAccessor accessor = (SlotAccessor) this.menu.slots.get(i);
                accessor.hackersandslashers$setX(-9999);
                accessor.hackersandslashers$setY(-9999);
            }
        }
        if (45 < this.menu.slots.size()) {
            SlotAccessor accessor = (SlotAccessor) this.menu.slots.get(45);
            accessor.hackersandslashers$setX(-9999);
            accessor.hackersandslashers$setY(-9999);
        }
    }

    private void restoreSlotPositions() {
        for (Map.Entry<Slot, Integer> entry : this.originalSlotX.entrySet()) {
            ((SlotAccessor) entry.getKey()).hackersandslashers$setX(entry.getValue());
        }
        for (Map.Entry<Slot, Integer> entry : this.originalSlotY.entrySet()) {
            ((SlotAccessor) entry.getKey()).hackersandslashers$setY(entry.getValue());
        }
    }

    private boolean isInsideDiamond(double x, double y, int cx, int cy, int radius) {
        return Math.abs(x - cx) + Math.abs(y - cy) <= radius;
    }
}
