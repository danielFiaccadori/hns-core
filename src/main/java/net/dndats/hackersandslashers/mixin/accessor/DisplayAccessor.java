package net.dndats.hackersandslashers.mixin.accessor;

import com.mojang.math.Transformation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccessor {

    @Invoker("setTransformation")
    void HnS$setTransformation(Transformation blockState);

    @Invoker("setBrightnessOverride")
    void HnS$setBrightnessOverride(Brightness brightness);

    @Accessor("DATA_TRANSFORMATION_INTERPOLATION_DURATION_ID")
    static EntityDataAccessor<Integer> HnS$getInterpolationDurationAccessor() {
        throw new AssertionError();
    }

    @Accessor("DATA_TRANSFORMATION_INTERPOLATION_START_DELTA_TICKS_ID")
    static EntityDataAccessor<Integer> HnS$getInterpolationDelayAccessor() {
        throw new AssertionError();
    }

}
