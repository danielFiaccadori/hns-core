package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record SoulWeaponData(int soulCount) {

    public static final Codec<SoulWeaponData> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.INT.fieldOf("soulCount").forGetter(SoulWeaponData::soulCount)
            ).apply(instance, SoulWeaponData::new)
    );

    public static final StreamCodec<ByteBuf, SoulWeaponData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SoulWeaponData::soulCount,
            SoulWeaponData::new

    );

}
