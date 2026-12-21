package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncPlayerArtifacts;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class PlayerArtifactData implements INBTSerializable<CompoundTag> {

    public static final int SLOT_COUNT = 3;
    private final NonNullList<ItemStack> artifactSlots = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    public ItemStack getArtifact(int index) {
        if (index >= 0 && index < SLOT_COUNT) {
            return this.artifactSlots.get(index);
        }
        return ItemStack.EMPTY;
    }

    public void setArtifact(int index, ItemStack stack) {
        if (index >= 0 && index < SLOT_COUNT) {
            this.artifactSlots.set(index, stack != null ? stack : ItemStack.EMPTY);
        }
    }

    public List<ItemStack> getAllArtifacts() {
        return Collections.unmodifiableList(this.artifactSlots);
    }

    public boolean hasAnyArtifacts() {
        for (ItemStack stack : this.artifactSlots) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public @NotNull CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        ListTag listTag = new ListTag();

        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = this.artifactSlots.get(i);
            if (!stack.isEmpty()) {
                CompoundTag slotTag = new CompoundTag();
                slotTag.putByte("Slot", (byte) i);
                slotTag.put("Item", stack.save(provider));
                listTag.add(slotTag);
            }
        }

        tag.put("ArtifactSlots", listTag);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, @NotNull CompoundTag tag) {
        for (int i = 0; i < SLOT_COUNT; i++) {
            this.artifactSlots.set(i, ItemStack.EMPTY);
        }

        if (tag.contains("ArtifactSlots", Tag.TAG_LIST)) {
            ListTag listTag = tag.getList("ArtifactSlots", Tag.TAG_COMPOUND);
            for (int i = 0; i < listTag.size(); i++) {
                CompoundTag slotTag = listTag.getCompound(i);
                int slotIndex = slotTag.getByte("Slot");
                if (slotIndex >= 0 && slotIndex < SLOT_COUNT && slotTag.contains("Item", Tag.TAG_COMPOUND)) {
                    ItemStack stack = ItemStack.parse(provider, slotTag.getCompound("Item")).orElse(ItemStack.EMPTY);
                    this.artifactSlots.set(slotIndex, stack);
                }
            }
        }
    }

    public void syncToClient(Player player) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.connection != null) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncPlayerArtifacts(getAllArtifacts()));
        }
    }
}
