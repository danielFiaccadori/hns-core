package net.dndats.hackersandslashers.client.animations;

import net.minecraft.client.animation.AnimationDefinition;

import java.io.InputStream;
import java.io.InputStreamReader;

public class ZombieAnimations {
    public static AnimationDefinition ZOMBIE_ATTACK;

    static {
        // Para a PoC, lemos diretamente do Classpath.
        // O correto para Data-Driven no futuro seria carregar isso via ResourceManagerReloadListener.
        try (InputStream is = ZombieAnimations.class.getResourceAsStream("/assets/hackersandslashers/mob_animations/zombie_attack_gecko.json")) {
            if (is != null) {
                ZOMBIE_ATTACK = VanillaAnimationParser.parse(new InputStreamReader(is)).get("zombie_attack");
            } else {
                throw new RuntimeException("zombie_attack_gecko.json não encontrado!");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
