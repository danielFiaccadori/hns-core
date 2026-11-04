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


public record C2S_PacketUnequipPlayerAugment(int slotIndex, boolean quickMove) implements CustomPacketPayload {

    public C2S_PacketUnequipPlayerAugment(int slotIndex) {
        this(slotIndex, false);
    }

    public static final Type<C2S_PacketUnequipPlayerAugment> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "unequip_player_augment"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2S_PacketUnequipPlayerAugment> STREAM_CODEC =
            StreamCodec.of((RegistryFriendlyByteBuf buffer, C2S_PacketUnequipPlayerAugment message) -> {
                buffer.writeInt(message.slotIndex());
                buffer.writeBoolean(message.quickMove());
            }, (RegistryFriendlyByteBuf buffer) -> new C2S_PacketUnequipPlayerAugment(
                    buffer.readInt(),
                    buffer.readBoolean()
            ));

    public static void handleData(final C2S_PacketUnequipPlayerAugment message, final IPayloadContext context) {
        if (context.flow().isServerbound()) {
            context.enqueueWork(() -> {
                Player player = context.player();
                if (player == null || message.slotIndex() < 0 || message.slotIndex() >= PlayerRuneData.SLOT_COUNT) {
                    return;
                }

                PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
                ItemStack currentSlotRune = runeData.getRune(message.slotIndex());
                if (currentSlotRune.isEmpty()) {
                    if (!player.isCreative()) {
                        player.containerMenu.broadcastFullState();
                    }
                    runeData.syncToClient(player);
                    return;
                }

                if (message.quickMove()) {
                    if (!player.getInventory().add(currentSlotRune)) {
                        if (!player.isCreative()) {
                            player.containerMenu.broadcastFullState();
                        }
                        runeData.syncToClient(player);
                        return;
                    }
                } else if (!player.isCreative()) {
                    ItemStack carried = player.containerMenu.getCarried();
                    if (carried.isEmpty()) {
                        player.containerMenu.setCarried(currentSlotRune);
                    } else if (!player.getInventory().add(currentSlotRune)) {
                        player.drop(currentSlotRune, false);
                    }
                }

                runeData.setRune(message.slotIndex(), ItemStack.EMPTY);
                RuneManager.refreshPlayerRuneAttributes(player);
                if (!player.isCreative() || message.quickMove()) {
                    player.containerMenu.broadcastChanges();
                    if (!player.isCreative()) {
                        player.containerMenu.broadcastFullState();
                    }
                }
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f, 1.1f);
                runeData.syncToClient(player);
            }).exceptionally(e -> {
                context.connection().disconnect(Component.literal("Error handling C2S_PacketUnequipPlayerAugment: " + e.getMessage()));
                return null;
            });
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
