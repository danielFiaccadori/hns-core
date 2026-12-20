package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LocalPlayer.class)
public class LocalPlayerDropMixin {

    @Redirect(
            method = "drop(Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;removeFromSelected(Z)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack hns$predictDropSecondaryFirst(Inventory inventory, boolean fullStack) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        ItemStack dropped = SynergyManager.handleDrop(player, fullStack);
        return dropped != null ? dropped : inventory.removeFromSelected(fullStack);
    }
}
