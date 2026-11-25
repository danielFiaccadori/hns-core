package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSetPlayerVisibility;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

public class PlayerStealthinessData implements INBTSerializable<CompoundTag> {

    /**
     * This class stores the data related to the stealth mechanic for players, specifically the visibility
     */

    private double visibilityLevel = 0;

    public double getVisibilityLevel() {
        return visibilityLevel;
    }

    public void setVisibilityLevel(double visibilityLevel) {
        this.visibilityLevel = visibilityLevel;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("visibilityLevel", visibilityLevel);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        visibilityLevel = tag.getInt("visibilityLevel");
    }

    public void syncData(Entity entity) {
        if (entity instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSetPlayerVisibility(this));
        }
    }

}
