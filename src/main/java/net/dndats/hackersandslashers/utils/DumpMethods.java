package net.dndats.hackersandslashers.utils;

public class DumpMethods {
    public static void dump() {
        for (java.lang.reflect.Method m : com.zigythebird.playeranimcore.bones.PlayerAnimBone.class.getMethods()) {
            System.out.println("BONE: " + m.getName() + " " + m.getReturnType().getName());
        }
        for (java.lang.reflect.Method m : net.minecraft.client.Camera.class.getMethods()) {
            System.out.println("CAMERA: " + m.getName() + " " + m.getReturnType().getName());
        }
    }
}
