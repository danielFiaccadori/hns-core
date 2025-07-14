package net.dndats.hackersandslashers.impl.combat.mechanics.ai;

public class CauseType {

    public enum Visual implements CauseStimuli {
        VISUAL_PLAYER(10);

        private final int priority;

        Visual(int priority) {
            this.priority = priority;
        }

        public int getPriority() {
            return priority;
        }

    }

    public enum Sound implements CauseStimuli {
        SOUND_FOOTSTEP(5),
        SOUND_JUMP_LAND(6),
        SOUND_WEAPON(7),
        SOUND_INTERACTION(8),
        SOUND_PROJECTILE(9),
        SOUND_WATER(4),
        SOUND_EXPLOSION(10);

        private final int priority;

        Sound(int priority) {
            this.priority = priority;
        }

        public int getPriority() {
            return priority;
        }

    }

    public enum Environment implements CauseStimuli {
        ALERT_ALLY(10),
        PLAYER_ATTACK(20);

        private final int priority;

        Environment(int priority) {
            this.priority = priority;
        }

        public int getPriority() {
            return priority;
        }

    }

}
