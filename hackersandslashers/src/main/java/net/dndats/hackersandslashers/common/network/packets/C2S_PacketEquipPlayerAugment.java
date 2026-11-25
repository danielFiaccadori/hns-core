package net.dndats.hackersandslashers.common.network.packets;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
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


public record C2S_PacketEquipPlayerAugment(int slotIndex, int sourceInvSlot, ItemStack stack) implements CustomPacketPayload {

    public C2S_PacketEquipPlayerAugment(int slotIndex, ItemStack stack) {
        this(slotIndex, -1, stack);
    }

    public static final Type<C2S_PacketEquipPlayerAugment> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "equip_player_augment"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketEquipPlayerAugment> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketEquipPlayerAugment message) -> {
                buffer.writeInt(message.slotIndex());
                buffer.writeInt(message.sourceInvSlot());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, message.stack());
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketEquipPlayerAugment(
                    buffer.readInt(),
                    buffer.readInt(),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)
            ));

    public static void handleData(final C2S_PacketEquipPlayerAugment message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player == null || message.slotIndex() < 0 || message.slotIndex() >= PlayerRuneData.SLOT_COUNT) {
                    return;
                }

                ItemStack carried = player.containerMenu.getCarried();
                ItemStack equippedStack = ItemStack.EMPTY;
                boolean equippedFromInventorySlot = false;

                if (message.sourceInvSlot() >= 0 && message.sourceInvSlot() < player.getInventory().getContainerSize()) {
                    ItemStack inSlot = player.getInventory().getItem(message.sourceInvSlot());
                    if (RuneManager.canEquipInSlot(inSlot, message.slotIndex())) {
                        equippedStack = inSlot.copyWithCount(1);
                        inSlot.shrink(1);
                        if (inSlot.isEmpty()) {
                            player.getInventory().setItem(message.sourceInvSlot(), ItemStack.EMPTY);
                        }
                        equippedFromInventorySlot = true;
                    } else if (player.isCreative() && RuneManager.canEquipInSlot(message.stack(), message.slotIndex())) {
                        equippedStack = message.stack().copyWithCount(1);
                        equippedFromInventorySlot = true;
                    }
                } else if (RuneManager.canEquipInSlot(carried, message.slotIndex())) {
                    equippedStack = carried.copyWithCount(1);
                    carried.shrink(1);
                    if (carried.isEmpty()) {
                        player.containerMenu.setCarried(ItemStack.EMPTY);
                    }
                } else if (player.isCreative() && RuneManager.canEquipInSlot(message.stack(), message.slotIndex())) {
                    equippedStack = message.stack().copyWithCount(1);
                    if (!carried.isEmpty() && ItemStack.isSameItemSameComponents(carried, message.stack())) {
                        carried.shrink(1);
                        if (carried.isEmpty()) {
                            player.containerMenu.setCarried(ItemStack.EMPTY);
                        }
                    }
                } else if (RuneManager.canEquipInSlot(message.stack(), message.slotIndex())) {
                    // Fallback for survival cursor desync: search item in player inventory
                    int invSlot = player.getInventory().findSlotMatchingItem(message.stack());
                    if (invSlot != -1) {
                        ItemStack inInv = player.getInventory().getItem(invSlot);
                        equippedStack = inInv.copyWithCount(1);
                        inInv.shrink(1);
                        if (inInv.isEmpty()) {
                            player.getInventory().setItem(invSlot, ItemStack.EMPTY);
                        }
                        equippedFromInventorySlot = true;
                    }
                }

                PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
                ItemStack currentSlotRune = runeData.getRune(message.slotIndex());

                if (equippedStack.isEmpty()) {
                    // Invalid equip attempt or desync: broadcast state to restore client sync
                    if (!player.isCreative()) {
                        player.containerMenu.broadcastFullState();
                    }
                    runeData.syncToClient(player);
                    return;
                }

                if (!currentSlotRune.isEmpty()) {
                    if (player.isCreative() && !equippedFromInventorySlot) {
                        // In Creative mode, the swapped item is placed directly on the client cursor locally
                    } else if (!equippedFromInventorySlot && player.containerMenu.getCarried().isEmpty()) {
                        player.containerMenu.setCarried(currentSlotRune);
                    } else if (!player.getInventory().add(currentSlotRune)) {
                        player.drop(currentSlotRune, false);
                    }
                }

                runeData.setRune(message.slotIndex(), equippedStack);
                RuneManager.refreshPlayerRuneAttributes(player);
                if (!player.isCreative() || equippedFromInventorySlot) {
                    player.containerMenu.broadcastChanges();
                    if (!player.isCreative()) {
                        player.containerMenu.broadcastFullState();
                    }
                }
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
                runeData.syncToClient(player);
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketEquipPlayerAugment: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
