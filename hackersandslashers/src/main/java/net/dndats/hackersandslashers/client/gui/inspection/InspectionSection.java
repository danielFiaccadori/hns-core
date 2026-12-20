package net.dndats.hackersandslashers.client.gui.inspection;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface InspectionSection {

    ResourceLocation id();

    Component displayName();

    ItemStack icon();

    default int sortOrder() {
        return 100;
    }

    boolean isAvailable(@Nullable Player player);

    void open(@Nullable Screen sourceScreen);
}
