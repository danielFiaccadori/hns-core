package net.dndats.hackersandslashers;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
public class DummyTest {
    public void test(Mob mob, LivingEntity target) {
        boolean b = mob.isWithinMeleeAttackRange(target);
    }
}
