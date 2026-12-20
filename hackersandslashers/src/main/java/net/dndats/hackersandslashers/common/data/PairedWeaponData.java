package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record PairedWeaponData(ItemStack secondary) {

    public static final Codec<PairedWeaponData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("secondary").forGetter(PairedWeaponData::secondary)
    ).apply(instance, PairedWeaponData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PairedWeaponData> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, PairedWeaponData::secondary,
            PairedWeaponData::new
    );

    public PairedWeaponData {
        secondary = secondary == null ? ItemStack.EMPTY : secondary.copy();
    }

    public ItemStack secondaryCopy() {
        return this.secondary.copy();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PairedWeaponData other)) {
            return false;
        }
        return this.secondary.getCount() == other.secondary.getCount()
                && ItemStack.isSameItemSameComponents(this.secondary, other.secondary);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashItemAndComponents(this.secondary) + this.secondary.getCount();
    }
}
