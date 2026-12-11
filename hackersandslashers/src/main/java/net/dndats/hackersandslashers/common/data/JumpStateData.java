package net.dndats.hackersandslashers.common.data;

import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpOrigin;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnknownNullability;

/**
 * Per-player attachment storing the causal {@link JumpOrigin} across client and server ticks.
 */
public class JumpStateData implements INBTSerializable<CompoundTag> {

    private static final String TAG_ORIGIN = "jumpOrigin";

    private JumpOrigin origin = JumpOrigin.NONE;

    public JumpOrigin getOrigin() {
        return this.origin;
    }

    public void setOrigin(JumpOrigin origin) {
        this.origin = origin != null ? origin : JumpOrigin.NONE;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.@NotNull Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_ORIGIN, this.origin.ordinal());
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.@NotNull Provider provider, CompoundTag tag) {
        if (tag != null && tag.contains(TAG_ORIGIN)) {
            this.origin = JumpOrigin.fromOrdinal(tag.getInt(TAG_ORIGIN));
        } else {
            this.origin = JumpOrigin.NONE;
        }
    }
}
