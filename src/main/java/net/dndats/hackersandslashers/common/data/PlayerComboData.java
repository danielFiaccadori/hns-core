package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlayerComboData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

public class PlayerComboData implements INBTSerializable<CompoundTag> {

    public int comboIndex = 0;

    public int getComboIndex() {
        return comboIndex;
    }

    public void setComboIndex(int comboIndex) {
        this.comboIndex = comboIndex;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("comboIndex", comboIndex);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        comboIndex = tag.getInt("comboIndex");
    }

    public void syncData(Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketPlayerComboData(this));
        } else if (entity instanceof LocalPlayer) {
            PacketDistributor.sendToServer(new C2S_PacketPlayerComboData(this));
        }
    }

}
