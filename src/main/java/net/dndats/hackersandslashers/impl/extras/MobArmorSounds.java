package net.dndats.hackersandslashers.impl.extras;

import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.List;
import java.util.Optional;

public class MobArmorSounds {

    private static boolean isPlayingArmorSound = false;

    public static void playArmorSounds(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel().isClientSide() || event.getSound() == null) {
            return;
        }

        if (isPlayingArmorSound) {
            return;
        }

        if (event.getSound().toString().contains("step")) {
            AABB soundPosition = new AABB(event.getPosition(), event.getPosition()).inflate(1.5);
            List<Mob> mobsNearSound = event.getLevel().getEntitiesOfClass(Mob.class, soundPosition);
            if (mobsNearSound.isEmpty()) {
                return;
            }
            Mob mob = mobsNearSound.getFirst();

            Optional<Holder<SoundEvent>> armorSoundHolder = StealthHelper.getProminentArmorSound(mob);

            if (armorSoundHolder.isPresent()) {
                try {
                    isPlayingArmorSound = true;

                    float fixedVolume = 0.25f;
                    float pitch = 1.0f + (mob.getRandom().nextFloat() - 0.5f) * 0.2f;

                    mob.playSound(armorSoundHolder.get().value(), fixedVolume, pitch);

                } finally {
                    isPlayingArmorSound = false;
                }
            }
        }
    }

}
