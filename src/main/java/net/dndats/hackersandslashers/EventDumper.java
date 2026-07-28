package net.dndats.hackersandslashers;

import com.zigythebird.playeranimcore.animation.keyframe.event.CustomKeyFrameEvents;

public class EventDumper {
    public static void dump() {
        for (java.lang.reflect.Field f : CustomKeyFrameEvents.class.getDeclaredFields()) {
            System.out.println("Field: " + f.getName() + " Type: " + f.getType().getName());
        }
    }
}
