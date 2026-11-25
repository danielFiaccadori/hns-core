package net.dndats.hackersandslashers.mixin.accessor;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SlotAccessor {

    @Accessor("x")
    @Mutable
    void hackersandslashers$setX(int x);

    @Accessor("y")
    @Mutable
    void hackersandslashers$setY(int y);
}
