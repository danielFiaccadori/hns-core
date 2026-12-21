package net.dndats.hackersandslashers.client.gui.inspection;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.gui.PlayerInspectScreen;
import net.dndats.hackersandslashers.common.setup.ModItems;
import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class ArtifactInspectionSection implements InspectionSection {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "artifacts");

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
        return 1;
    }

    @Override
    public boolean isAvailable(@Nullable Player player) {
        return !ArtifactLoader.INSTANCE.getAllArtifacts().isEmpty();
    }

    @Override
    public void open(@Nullable Screen sourceScreen) {
        PlayerInspectScreen.openFrom(sourceScreen);
    }
}
