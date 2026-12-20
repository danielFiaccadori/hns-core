package net.dndats.hackersandslashers.client.gui.inspection;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.gui.PlayerInspectScreen;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class AugmentInspectionSection implements InspectionSection {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "augments");

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Component displayName() {
        return Component.translatable("gui.hackersandslashers.tab.inspection");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(ModItems.RUNE.get());
    }

    @Override
    public int sortOrder() {
        return 0;
    }

    @Override
    public boolean isAvailable(@Nullable Player player) {
        return !RuneDefinitionLoader.INSTANCE.getAllRunes().isEmpty();
    }

    @Override
    public void open(@Nullable Screen sourceScreen) {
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
}
