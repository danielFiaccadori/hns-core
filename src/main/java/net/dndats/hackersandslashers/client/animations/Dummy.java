package net.dndats.hackersandslashers.client.animations;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.Keyframe;
import org.joml.Vector3f;

public class Dummy {
    AnimationChannel.Interpolation test = (Vector3f dest, float delta, Keyframe[] keyframes, int index, int nextIndex, float scale) -> {
        Vector3f start = keyframes[index].target();
        Vector3f end = keyframes[nextIndex].target();
        return dest.set(start).lerp(end, delta).mul(scale);
    };
}
