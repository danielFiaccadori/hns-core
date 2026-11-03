package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

/**
 * Client-to-Server packet requesting to equip a rune from the mouse cursor into a player inspect slot.
 */
public record C2S_PacketEquipPlayerRune(int slotIndex) implements CustomPacketPayload {

    public static final Type<C2S_PacketEquipPlayerRune> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "equip_player_rune"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketEquipPlayerRune> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketEquipPlayerRune message) -> {
                buffer.writeInt(message.slotIndex);
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketEquipPlayerRune(buffer.readInt()));

    public static void handleData(final C2S_PacketEquipPlayerRune message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player == null || message.slotIndex < 0 || message.slotIndex >= PlayerRuneData.SLOT_COUNT) {
                    return;
                }

                ItemStack carried = player.containerMenu.getCarried();
                if (carried.isEmpty() || !(carried.getItem() instanceof RuneItem)) {
                    return;
                }

                PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
                ItemStack currentSlotRune = runeData.getRune(message.slotIndex);

                ItemStack equippedStack = carried.copyWithCount(1);
                carried.shrink(1);
                if (carried.isEmpty()) {
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                }

                if (!currentSlotRune.isEmpty()) {
                    if (player.containerMenu.getCarried().isEmpty()) {
                        player.containerMenu.setCarried(currentSlotRune);
                    } else if (!player.getInventory().add(currentSlotRune)) {
                        player.drop(currentSlotRune, false);
                    }
                }

                runeData.setRune(message.slotIndex, equippedStack);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
                runeData.syncToClient(player);
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketEquipPlayerRune: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
