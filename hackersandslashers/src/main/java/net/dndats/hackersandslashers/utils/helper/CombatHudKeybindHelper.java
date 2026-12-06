package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.client.utils.DynamicTextureManager.DynamicIconTexture;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Stateless utility helper for rendering compact keybind badges (mouse icons or 3-slice keyboard keycaps
 * with centered pixel text) anchored slightly overlapping the bottom edge of Combat HUD slots.
 */
@OnlyIn(Dist.CLIENT)
public final class CombatHudKeybindHelper {

    public static final ResourceLocation KEYCAP_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/gui/icons/keyboard_key.png");
    public static final ResourceLocation LEFT_MOUSE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/gui/icons/left_mouse_button.png");
    public static final ResourceLocation RIGHT_MOUSE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/gui/icons/right_mouse_button.png");

    private static final ResourceLocation QUINQUEFIVE_FONT = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "quinquefive");

    private static final int TEX_WIDTH = 17;
    private static final int TEX_HEIGHT = 17;
    private static final int KEYCAP_SRC_X = 3;
    private static final int KEYCAP_SRC_Y = 3;
    private static final int KEYCAP_SRC_W = 11;
    private static final int KEYCAP_SRC_H = 11;
    private static final int KEYCAP_SLICE_BORDER = 3;
    private static final int MOUSE_SRC_X = 2;
    private static final int MOUSE_SRC_Y = 2;
    private static final int MOUSE_SRC_W = 12;
    private static final int MOUSE_SRC_H = 12;

    private static final float TARGET_KEYCAP_HEIGHT = 7.0f;
    private static final float TARGET_MOUSE_SIZE = 8.0f;
    private static final int KEYCAP_TEXT_COLOR = 0xFF282828;
    public static final float DEFAULT_BADGE_ROW_OFFSET = 14.0f;

    private static final Map<String, Supplier<KeyMapping>> KEYBIND_LOOKUP = Map.ofEntries(
            Map.entry("ultimate", () -> ModKeybinds.ULTIMATE),
            Map.entry("defense", () -> ModKeybinds.DEFENSE),
            Map.entry("parry", () -> ModKeybinds.DEFENSE),
            Map.entry("use", () -> Minecraft.getInstance().options.keyUse),
            Map.entry("power_attack", () -> Minecraft.getInstance().options.keyAttack),
            Map.entry("attack", () -> Minecraft.getInstance().options.keyAttack),
            Map.entry("roll", () -> ModKeybinds.ROLL),
            Map.entry("dash", () -> ModKeybinds.DASH),
            Map.entry("ability_1", () -> ModKeybinds.ABILITY_1),
            Map.entry("ability_2", () -> ModKeybinds.ABILITY_2),
            Map.entry("ability_3", () -> ModKeybinds.ABILITY_3),
            Map.entry("ability_4", () -> ModKeybinds.ABILITY_4)
    );

    private static final Map<String, String> KEY_ABBREVIATIONS = Map.ofEntries(
            Map.entry("key.keyboard.left.alt", "ALT"),
            Map.entry("key.keyboard.right.alt", "ALT"),
            Map.entry("key.keyboard.left.shift", "SHF"),
            Map.entry("key.keyboard.right.shift", "SHF"),
            Map.entry("key.keyboard.left.control", "CTL"),
            Map.entry("key.keyboard.right.control", "CTL"),
            Map.entry("key.keyboard.space", "SPC"),
            Map.entry("key.keyboard.tab", "TAB"),
            Map.entry("key.keyboard.caps.lock", "CAP"),
            Map.entry("key.keyboard.enter", "ENT"),
            Map.entry("key.keyboard.keypad.enter", "ENT"),
            Map.entry("key.keyboard.backspace", "BSP"),
            Map.entry("key.keyboard.escape", "ESC"),
            Map.entry("key.keyboard.delete", "DEL"),
            Map.entry("key.keyboard.insert", "INS"),
            Map.entry("key.keyboard.home", "HOM"),
            Map.entry("key.keyboard.end", "END"),
            Map.entry("key.keyboard.page.up", "PGU"),
            Map.entry("key.keyboard.page.down", "PGD"),
            Map.entry("key.keyboard.up", "UP"),
            Map.entry("key.keyboard.down", "DN"),
            Map.entry("key.keyboard.left", "LT"),
            Map.entry("key.keyboard.right", "RT"),
            Map.entry("key.mouse.middle", "MMB"),
            Map.entry("key.mouse.4", "M4"),
            Map.entry("key.mouse.5", "M5")
    );

    private CombatHudKeybindHelper() {
    }

    /**
     * Resolves a logical keybind identifier (such as {@code "ultimate"} or {@code "ability_1"})
     * into its live client {@link KeyMapping}.
     *
     * @param logicalKeybind Logical binding identifier, or null.
     * @return Resolved {@link KeyMapping}, or null if unrecognized.
     */
    @Nullable
    public static KeyMapping resolveKeyMapping(@Nullable String logicalKeybind) {
        if (logicalKeybind == null || logicalKeybind.isBlank()) {
            return null;
        }
        Supplier<KeyMapping> supplier = KEYBIND_LOOKUP.get(logicalKeybind.trim().toLowerCase(Locale.ROOT));
        return supplier != null ? supplier.get() : null;
    }

    /**
     * Renders the keybind badge associated with an active or ultimate {@link Ability}
     * underneath its HUD slot, overlapping the bottom rim slightly.
     *
     * @param guiGraphics Target {@link GuiGraphics} instance.
     * @param slotX       Slot top-left X coordinate.
     * @param slotY       Slot top-left Y coordinate.
     * @param slotSize    Slot square size in GUI pixels.
     * @param ability     Target ability (ignored if null or passive).
     */
    public static void renderAbilityKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotY, int slotSize,
                                                 @Nullable Ability ability) {
        if (ability == null || !ability.isActiveTriggerable()) {
            return;
        }
        renderKeybindBadge(guiGraphics, slotX, slotY, slotSize, ability.getKeybind());
    }

    /**
     * Renders the keybind badge associated with an active or ultimate {@link Ability}
     * aligned to a shared horizontal row center Y coordinate.
     *
     * @param guiGraphics  Target {@link GuiGraphics} instance.
     * @param slotX        Slot top-left X coordinate.
     * @param slotSize     Slot square size in GUI pixels.
     * @param badgeCenterY Shared vertical center Y coordinate for the badge row.
     * @param ability      Target ability (ignored if null or passive).
     */
    public static void renderAbilityKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotSize, float badgeCenterY,
                                                 @Nullable Ability ability) {
        if (ability == null || !ability.isActiveTriggerable()) {
            return;
        }
        renderKeybindBadge(guiGraphics, slotX, slotSize, badgeCenterY, ability.getKeybind());
    }

    /**
     * Renders the keybind badge for a logical keybind identifier underneath a HUD slot.
     *
     * @param guiGraphics    Target {@link GuiGraphics} instance.
     * @param slotX          Slot top-left X coordinate.
     * @param slotY          Slot top-left Y coordinate.
     * @param slotSize       Slot square size in GUI pixels.
     * @param logicalKeybind Logical keybind identifier.
     */
    public static void renderKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotY, int slotSize,
                                          @Nullable String logicalKeybind) {
        renderKeybindBadge(guiGraphics, slotX, slotY, slotSize, resolveKeyMapping(logicalKeybind));
    }

    /**
     * Renders the keybind badge for a logical keybind identifier aligned to a shared row center Y coordinate.
     *
     * @param guiGraphics    Target {@link GuiGraphics} instance.
     * @param slotX          Slot top-left X coordinate.
     * @param slotSize       Slot square size in GUI pixels.
     * @param badgeCenterY   Shared vertical center Y coordinate for the badge row.
     * @param logicalKeybind Logical keybind identifier.
     */
    public static void renderKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotSize, float badgeCenterY,
                                          @Nullable String logicalKeybind) {
        renderKeybindBadge(guiGraphics, slotX, slotSize, badgeCenterY, resolveKeyMapping(logicalKeybind));
    }

    /**
     * Renders a compact mouse icon or scaled 3-slice keyboard keycap badge for a {@link KeyMapping},
     * centered horizontally beneath the slot and overlapping its bottom edge by 2-3 pixels.
     *
     * @param guiGraphics Target {@link GuiGraphics} instance.
     * @param slotX       Slot top-left X coordinate.
     * @param slotY       Slot top-left Y coordinate.
     * @param slotSize    Slot square size in GUI pixels.
     * @param keyMapping  Bound {@link KeyMapping} to display.
     */
    public static void renderKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotY, int slotSize,
                                          @Nullable KeyMapping keyMapping) {
        float defaultCenterY = slotY + slotSize - resolveOverlapPixels(slotSize) + (TARGET_MOUSE_SIZE / 2.0f);
        renderKeybindBadge(guiGraphics, slotX, slotSize, defaultCenterY, keyMapping);
    }

    /**
     * Renders a compact mouse icon or scaled 3-slice keyboard keycap badge for a {@link KeyMapping},
     * centered horizontally beneath the slot and aligned vertically to {@code badgeCenterY}.
     *
     * @param guiGraphics  Target {@link GuiGraphics} instance.
     * @param slotX        Slot top-left X coordinate.
     * @param slotSize     Slot square size in GUI pixels.
     * @param badgeCenterY Shared vertical center Y coordinate for the badge row.
     * @param keyMapping   Bound {@link KeyMapping} to display.
     */
    public static void renderKeybindBadge(GuiGraphics guiGraphics, int slotX, int slotSize, float badgeCenterY,
                                          @Nullable KeyMapping keyMapping) {
        if (guiGraphics == null || keyMapping == null || keyMapping.isUnbound()) {
            return;
        }

        InputConstants.Key key = keyMapping.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            if (key.getValue() == InputConstants.MOUSE_BUTTON_LEFT) {
                renderMouseBadge(guiGraphics, LEFT_MOUSE_TEXTURE, slotX, slotSize, badgeCenterY);
                return;
            }
            if (key.getValue() == InputConstants.MOUSE_BUTTON_RIGHT) {
                renderMouseBadge(guiGraphics, RIGHT_MOUSE_TEXTURE, slotX, slotSize, badgeCenterY);
                return;
            }
        }

        renderKeyboardBadge(guiGraphics, slotX, slotSize, badgeCenterY, formatKeyLabel(keyMapping));
    }

    /**
     * Renders a compact left or right mouse button sprite centered underneath the slot.
     *
     * @param guiGraphics  Target {@link GuiGraphics} instance.
     * @param texture      Mouse button icon texture.
     * @param slotX        Slot top-left X coordinate.
     * @param slotSize     Slot square size in GUI pixels.
     * @param badgeCenterY Vertical center Y coordinate of the badge.
     */
    private static void renderMouseBadge(GuiGraphics guiGraphics, ResourceLocation texture,
                                         int slotX, int slotSize, float badgeCenterY) {
        DynamicIconTexture resolved = UiIconHelper.resolveIconTexture(texture);
        ResourceLocation targetLoc = resolved != null ? resolved.location() : texture;
        int texW = resolved != null ? resolved.width() : TEX_WIDTH;
        int texH = resolved != null ? resolved.height() : TEX_HEIGHT;

        float scale = TARGET_MOUSE_SIZE / MOUSE_SRC_H;
        float drawX = slotX + (slotSize - TARGET_MOUSE_SIZE) / 2.0f;
        float drawY = badgeCenterY - (TARGET_MOUSE_SIZE / 2.0f);

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(drawX, drawY, 0.0f);
        pose.scale(scale, scale, 1.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        guiGraphics.blit(targetLoc, 0, 0, MOUSE_SRC_W, MOUSE_SRC_H,
                (float) MOUSE_SRC_X, (float) MOUSE_SRC_Y, MOUSE_SRC_W, MOUSE_SRC_H, texW, texH);
        RenderSystem.disableBlend();

        pose.popPose();
    }

    /**
     * Renders a compact 3-slice keyboard keycap frame with the key label centered inside its inner face.
     *
     * @param guiGraphics  Target {@link GuiGraphics} instance.
     * @param slotX        Slot top-left X coordinate.
     * @param slotSize     Slot square size in GUI pixels.
     * @param badgeCenterY Vertical center Y coordinate of the badge.
     * @param label        Formatted short key label.
     */
    private static void renderKeyboardBadge(GuiGraphics guiGraphics, int slotX, int slotSize, float badgeCenterY, String label) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        Component styledLabel = Component.literal(label).withStyle(style -> style.withFont(QUINQUEFIVE_FONT));

        int rawAdvanceWidth = font.width(styledLabel);
        int visibleInkWidth = Math.max(1, rawAdvanceWidth - 1);
        float innerTextScale = visibleInkWidth <= 6 ? 1.0f : 0.72f;
        int scaledInkWidth = Math.round(visibleInkWidth * innerTextScale);
        int unscaledKeyWidth = Math.max(KEYCAP_SRC_W, scaledInkWidth + 6);

        float badgeScale = TARGET_KEYCAP_HEIGHT / KEYCAP_SRC_H;
        float renderedWidth = unscaledKeyWidth * badgeScale;
        float drawX = slotX + (slotSize - renderedWidth) / 2.0f;
        float drawY = badgeCenterY - (TARGET_KEYCAP_HEIGHT / 2.0f);

        DynamicIconTexture resolved = UiIconHelper.resolveIconTexture(KEYCAP_TEXTURE);
        ResourceLocation targetLoc = resolved != null ? resolved.location() : KEYCAP_TEXTURE;
        int texW = resolved != null ? resolved.width() : TEX_WIDTH;
        int texH = resolved != null ? resolved.height() : TEX_HEIGHT;

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(drawX, drawY, 0.0f);
        pose.scale(badgeScale, badgeScale, 1.0f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        guiGraphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        CombatHudHelper.drawThreeSlice(guiGraphics, targetLoc, 0, 0, unscaledKeyWidth, KEYCAP_SRC_H,
                KEYCAP_SRC_X, KEYCAP_SRC_Y, KEYCAP_SRC_W, KEYCAP_SRC_H,
                texW, texH, KEYCAP_SLICE_BORDER, KEYCAP_SLICE_BORDER);
        RenderSystem.disableBlend();

        float localCenterX = unscaledKeyWidth / 2.0f;
        float localTextX = localCenterX - ((visibleInkWidth * innerTextScale) / 2.0f);
        float localTextY = 5.5f - (3.0f * innerTextScale) - 2.5f;

        pose.pushPose();
        pose.translate(localTextX, localTextY, 0.0f);
        pose.scale(innerTextScale, innerTextScale, 1.0f);
        guiGraphics.drawString(font, styledLabel, 0, 0, KEYCAP_TEXT_COLOR, false);
        pose.popPose();

        pose.popPose();
    }

    /**
     * Computes vertical slot overlap in pixels (capped at 2-3 pixels depending on slot diameter).
     *
     * @param slotSize Diameter of the parent HUD slot.
     * @return Overlap amount in GUI pixels.
     */
    private static int resolveOverlapPixels(int slotSize) {
        return slotSize >= 20 ? 3 : 2;
    }

    /**
     * Produces a concise uppercase display label for any keybind or extra mouse button.
     *
     * @param keyMapping Bound {@link KeyMapping}.
     * @return Concise uppercase label suitable for a compact keycap badge.
     */
    private static String formatKeyLabel(KeyMapping keyMapping) {
        InputConstants.Key key = keyMapping.getKey();
        String keyName = key.getName();

        String baseLabel = KEY_ABBREVIATIONS.get(keyName);
        if (baseLabel == null) {
            if (key.getType() == InputConstants.Type.MOUSE) {
                baseLabel = "M" + (key.getValue() + 1);
            } else {
                String translated = keyMapping.getTranslatedKeyMessage().getString().trim().toUpperCase(Locale.ROOT);
                baseLabel = translated.length() > 4 ? translated.substring(0, 4) : translated;
            }
        }

        String modifierPrefix = resolveModifierPrefix(keyMapping.getKeyModifier());
        return modifierPrefix + baseLabel;
    }

    /**
     * Resolves a single-character modifier prefix for modified keybindings.
     *
     * @param modifier NeoForge {@link KeyModifier}.
     * @return Prefix string (e.g. {@code "S+"}), or empty string if {@link KeyModifier#NONE}.
     */
    private static String resolveModifierPrefix(KeyModifier modifier) {
        if (modifier == KeyModifier.SHIFT) {
            return "S+";
        }
        if (modifier == KeyModifier.CONTROL) {
            return "C+";
        }
        if (modifier == KeyModifier.ALT) {
            return "A+";
        }
        return "";
    }
}
