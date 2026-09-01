package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.joml.Vector3f;
import net.minecraft.world.item.ItemStack;


public class ProjectileTrailManager {

    public static void tickProjectile(AbstractArrow arrow, ItemStack projectileStack) {
        if (!arrow.level().isClientSide) return;
        
        // Se a flecha já grudou no chão, paramos de gerar pontos e o rastro gradualmente some
        // Usamos a velocidade para determinar isso, já que inGround é protected

        double velocity = arrow.getDeltaMovement().length();
        
        // Ignora se estiver parada ou muito lenta
        if (velocity < 0.1) return;

        // Calcula espessura e tempo de vida baseados na força/velocidade
        // Velocidade normal costuma ser em torno de 1.0 a 3.0 para flechas rápidas
        float thickness = (float) Math.min(0.5f, velocity * 0.15f);
        
        // Tempo de vida longo para flechas (ex: até 1200ms = 1.2 segundos) para uma cauda longa porém controlada
        long lifetimeMs = (long) Math.min(1200, velocity * 400);
        
        // Dano da flecha influência também
        double damage = arrow.getBaseDamage();
        thickness += (float) (damage * 0.02f); 
        
        // Limita o thickness máximo para não ficar estranho
        thickness = Math.min(thickness, 0.6f);

        Vector3f pos = new Vector3f((float) arrow.getX(), (float) arrow.getY(), (float) arrow.getZ());
        
        // Cor dinâmica baseada na textura do projétil
        int color = 0xFFFFFF;
        if (projectileStack != null && !projectileStack.isEmpty()) {
            color = WeaponAnalyzerCache.getItemColor(projectileStack);
        }

        ProjectileTrailSystem.recordPoint(arrow.getId(), pos, color, lifetimeMs, thickness);
    }
}
