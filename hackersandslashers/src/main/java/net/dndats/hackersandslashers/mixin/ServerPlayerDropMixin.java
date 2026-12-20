package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerPlayer.class)
public class ServerPlayerDropMixin {

    @Redirect(
            method = "drop(Z)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;removeFromSelected(Z)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack hns$dropSecondaryFirst(Inventory inventory, boolean removeStack) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        ItemStack dropped = SynergyManager.handleDrop(player, removeStack);
        return dropped != null ? dropped : inventory.removeFromSelected(removeStack);
    }
}
