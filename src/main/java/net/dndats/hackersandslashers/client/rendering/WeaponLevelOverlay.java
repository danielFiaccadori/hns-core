package net.dndats.hackersandslashers.client.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.impl.manager.BondingManager;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.IItemDecorator;

/**
 * Renders the weapon bonding level on any item slot (inventory, hotbar, chest).
 * Renders at the top-left corner, at half scale, overlapping the item texture.
 * Only renders if the weapon has at least 1 EXP of bonding data.
 */
@OnlyIn(Dist.CLIENT)
public class WeaponLevelOverlay implements IItemDecorator {

    public static final WeaponLevelOverlay INSTANCE = new WeaponLevelOverlay();

    private static final ResourceLocation QUINQUEFIVE_FONT =
            ResourceLocation.fromNamespaceAndPath("hackersandslashers", "quinquefive");

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int xOffset, int yOffset) {
        if (stack.isEmpty() || !BondingManager.hasBondingData(stack)) return false;

        WeaponStatOverride override = ItemHelper.resolvePresetStats(stack);
        if (override == null || !override.hasProgressionRequirements()) return false;

        int level = BondingManager.getWeaponLevel(stack);
        if (level <= 0) return false;

        String levelText = String.valueOf(level);
        MutableComponent component = Component.literal(levelText)
                .withStyle(Style.EMPTY.withFont(QUINQUEFIVE_FONT));

        PoseStack pose = graphics.pose();
        pose.pushPose();

        // Translate to the top-left corner of the slot
        // xOffset/yOffset is the starting coordinate of the 16x16 item icon
        // We push Z up by 200 to ensure it renders over the item texture (usually drawn at Z=100-150)
        pose.translate(xOffset + 2, yOffset, 200.0f);
        
        // Scale to 0.5x (half size)
        float scale = 0.5f;
        pose.scale(scale, scale, 1.0f);

        // Render at 0, 0 local space (which is top-left due to translation)
        // With a tiny shadow for readability over complex textures
        graphics.drawString(font, component, 0, 0, 0xFFFFFF, true);

        pose.popPose();

        return false; // Return false to allow other decorators (like durability bar) to render
    }
}

