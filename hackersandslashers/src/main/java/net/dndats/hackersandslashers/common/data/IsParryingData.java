package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetPlayerParry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

/**
 * Player data attachment storing active defense state and start timestamp.
 */
public class IsParryingData implements INBTSerializable<CompoundTag> {

    private boolean isParrying = false;
    private long defenseStartTick = -1L;

    public long getDefenseStartTick() {
        return defenseStartTick;
    }

    public void setDefenseStartTick(long defenseStartTick) {
        this.defenseStartTick = defenseStartTick;
    }

    public boolean getIsParrying() {
        return isParrying;
    }

    public void setIsParrying(boolean isParrying) {
        this.isParrying = isParrying;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("isParrying", isParrying);
        tag.putLong("defenseStartTick", defenseStartTick);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        isParrying = tag.getBoolean("isParrying");
        defenseStartTick = tag.contains("defenseStartTick") ? tag.getLong("defenseStartTick") : -1L;
    }

    public void syncData(Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new C2S_PacketSetPlayerParry(this));
        }
    }

}
