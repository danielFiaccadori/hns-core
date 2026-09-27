package net.dndats.hackersandslashers.scratch;

import net.minecraft.client.animation.KeyframeAnimations;
import java.lang.reflect.Method;

public class TestReflect {
    public static void main(String[] args) {
        for (Method m : KeyframeAnimations.class.getDeclaredMethods()) {
            System.out.println(m.getName() + " : " + java.util.Arrays.toString(m.getParameterTypes()));
        }
    }
}
