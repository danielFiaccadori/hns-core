package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerBash;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

public class IsBashingData implements INBTSerializable<CompoundTag> {

    public boolean isBashing = false;
    private int duration = 0;

    public boolean isBashing() {
        return isBashing;
    }

    public void setBashing(boolean bashing) {
        isBashing = bashing;
    }

    public int getDuration() {
        return duration;
    }

    public void setDuration(int duration) {
        this.duration = duration;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("getIsDodging", isBashing);
        tag.putInt("duration", duration);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        isBashing = tag.getBoolean("getIsDodging");
        duration = tag.getInt("duration");
    }

    public void syncData(Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketTriggerPlayerBash(this, duration));
        }
    }

}
