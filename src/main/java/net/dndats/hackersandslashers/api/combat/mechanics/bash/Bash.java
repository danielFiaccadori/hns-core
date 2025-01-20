package net.dndats.hackersandslashers.api.combat.mechanics.bash;

import net.dndats.hackersandslashers.client.effects.SoundEffects;
import net.dndats.hackersandslashers.common.network.packets.PacketTriggerPlayerBash;
import net.dndats.hackersandslashers.common.setup.ModData;
import net.dndats.hackersandslashers.utils.AnimationHelper;
import net.dndats.hackersandslashers.utils.CombatHelper;
import net.dndats.hackersandslashers.utils.PlayerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class Bash {

    public static final int MAX_COOLDOWN = 20;

    public static int getCooldown() {
        return MAX_COOLDOWN;
    }

    public static void bashBehavior(float damageDealt, LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!PlayerHelper.isBashing(player)) return;
        handleBashEffects(player, event, damageDealt);
    }

    private static void handleBashEffects(Player player, LivingIncomingDamageEvent event, float damageDealt) {
        SoundEffects.playBashSound(player);
        event.getSource().getEntity();
        CombatHelper.stunAttackingEntity(event);
        if (event.getEntity() instanceof LivingEntity source) {
            applyKnockback(player, source, 30);
        }
    }

    private static void applyKnockback(Player player, LivingEntity attacker, double strength) {
        double dx = player.getX() - attacker.getX();
        double dz = player.getZ() - attacker.getZ();

        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance != 0) {
            dx /= distance;
            dz /= distance;
        }

        attacker.setDeltaMovement(
                attacker.getDeltaMovement().x + dx * strength,
                attacker.getDeltaMovement().y + 0.5,
                attacker.getDeltaMovement().z + dz * strength
        );
        attacker.hurtMarked = true;
    }

    public static void triggerBashing(int duration, Player player) {
        if (player == null) return;
        if (canBash(player)) {
            AnimationHelper.playBashAnimation(player);
            var playerData = player.getData(ModData.IS_BASHING);
            playerData.setBashing(true);
            PacketDistributor.sendToServer(new PacketTriggerPlayerBash(playerData, duration));
        }
    }

    public static boolean canBash(Player player) {
        return player.isBlocking();
    }

}
