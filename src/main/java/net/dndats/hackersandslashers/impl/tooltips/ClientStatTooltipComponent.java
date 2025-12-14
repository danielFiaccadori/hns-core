package net.dndats.hackersandslashers.impl.tooltips;

import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.impl.manager.stats.WeightStats;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class ClientStatTooltipComponent implements ClientTooltipComponent {

    private static final int ICON_SIZE = 7;
    private static final int PADDING = 1;
    private static final int VERTICAL_PADDING = 4;
    private final float textScale = 0.75f;

    private final List<TooltipElement> elements;

    public ClientStatTooltipComponent(StatTooltipComponent dataComponent) {
        this.elements = buildTooltipElements(dataComponent.stack(), dataComponent.player());
    }

    @Override
    public int getHeight() {
        return ICON_SIZE + VERTICAL_PADDING;
    }

    @Override
    public int getWidth(@NotNull Font font) {
        int totalWidth = 0;
        for (TooltipElement element : this.elements) {
            if (element instanceof TooltipElement.ImageElement img) {
                totalWidth += img.width();
            } else if (element instanceof TooltipElement.TextElement txt) {
                totalWidth += (int) (font.width(txt.text()) * this.textScale);
            }
            totalWidth += PADDING;
        }
        return totalWidth > 0 ? totalWidth - PADDING : 0;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics guiGraphics) {
        int currentX = x;
        float centeredY = y + (this.getHeight() - ICON_SIZE) / 2f - 1;

        for (TooltipElement element : this.elements) {
            if (element instanceof TooltipElement.ImageElement img) {
                guiGraphics.blit(img.texture(), currentX, (int)centeredY, 0, 0, img.width(), img.height(), img.width(), img.height());
                currentX += img.width() + PADDING;
            } else if (element instanceof TooltipElement.TextElement txt) {
                guiGraphics.pose().pushPose();

                float yOffsetText = centeredY + (ICON_SIZE / 2f) - (font.lineHeight * this.textScale / 2f);

                guiGraphics.pose().translate(currentX, yOffsetText, 0);
                guiGraphics.pose().scale(this.textScale, this.textScale, 1.0f);

                guiGraphics.drawString(font, txt.text(), 0, 0, -1, false);

                guiGraphics.pose().popPose();

                currentX += (int) (font.width(txt.text()) * this.textScale) + PADDING;
            }
        }
    }

    private List<TooltipElement> buildTooltipElements(ItemStack stack, Player player) {

        List<TooltipElement> result = new ArrayList<>();

        if (stack.getItem() instanceof ArmorItem armorItem) {
            WeightStats weightStats = StealthHelper.getArmorWeight(armorItem, player);
            result.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/armor_weight.png"), ICON_SIZE, ICON_SIZE ));
            result.add(new TooltipElement.TextElement(Component.literal(" " + weightStats.getArmorWeight().getDescription())));

            return result;
        }

        CriticalStats criticalStats = DamageManager.calculateCriticalStats(stack, player);
        PiercingStats piercingStats = DamageManager.calculatePiercingStats(stack, player);
        SoulWeaponData soulData = stack.get(ModDataComponents.SOUL_WEAPON_DATA);

        float critMultiplier = criticalStats.getFinalRounded();
        float lethality = piercingStats.getFinalLethalityRounded();
        float armorPenetration = piercingStats.getFinalArmorPenetrationRounded();

        if (critMultiplier > 1) {
            result.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/crit.png"), ICON_SIZE, ICON_SIZE));
            if (criticalStats.enchantmentBonus > 1) {
                result.add(new TooltipElement.TextElement(Component.literal(" " + critMultiplier + "x").withColor(Color.YELLOW.getRGB())));
            } else {
                result.add(new TooltipElement.TextElement(Component.literal(" " + critMultiplier + "x")));
            }
        }

        if (armorPenetration > 0) {
            result.add(new TooltipElement.TextElement(Component.literal("§7 | ")));

            result.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), ICON_SIZE, ICON_SIZE));
            result.add(new TooltipElement.TextElement(Component.literal(" " + armorPenetration + "%")));

        }

        if (lethality > 0) {
            result.add(new TooltipElement.TextElement(Component.literal("§7 | ")));

            result.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), ICON_SIZE, ICON_SIZE));
            result.add(new TooltipElement.TextElement(Component.literal(lethality + "")));
        }

        if (soulData != null) {
            result.add(new TooltipElement.TextElement(Component.literal("§7 | ")));

            result.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/soul.png"), ICON_SIZE, ICON_SIZE));
            result.add(new TooltipElement.TextElement(Component.literal(" " + soulData.soulCount() + " souls")));
        }

        return result;
    }
}