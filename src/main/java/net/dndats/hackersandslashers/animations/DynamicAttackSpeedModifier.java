package net.dndats.hackersandslashers.animations;

import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;

public class DynamicAttackSpeedModifier extends SpeedModifier {

    public DynamicAttackSpeedModifier(float speed) {
        super(speed);
    }

    public void setDynamicSpeed(float newSpeed) {
        if (!Float.isFinite(newSpeed)) return;
        this.speed = newSpeed;
    }

    public float getDynamicSpeed() {
        return this.speed;
    }

}
