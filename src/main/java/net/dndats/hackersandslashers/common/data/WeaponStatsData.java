package net.dndats.hackersandslashers.common.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record WeaponStatsData(float rangeMultiplier, float criticalMultiplier, float armorPenetration, float lethality) {

    public static final Codec<WeaponStatsData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("range_multiplier").forGetter(WeaponStatsData::rangeMultiplier),
            Codec.FLOAT.fieldOf("critical_multiplier").forGetter(WeaponStatsData::criticalMultiplier),
            Codec.FLOAT.fieldOf("armor_penetration").forGetter(WeaponStatsData::armorPenetration),
            Codec.FLOAT.fieldOf("lethality").forGetter(WeaponStatsData::lethality)
    ).apply(instance, WeaponStatsData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WeaponStatsData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, WeaponStatsData::rangeMultiplier,
            ByteBufCodecs.FLOAT, WeaponStatsData::criticalMultiplier,
            ByteBufCodecs.FLOAT, WeaponStatsData::armorPenetration,
            ByteBufCodecs.FLOAT, WeaponStatsData::lethality,
            WeaponStatsData::new
    );
}