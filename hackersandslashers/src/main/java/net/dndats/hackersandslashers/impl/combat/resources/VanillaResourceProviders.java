package net.dndats.hackersandslashers.impl.combat.resources;

import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Factory registering built-in polymorphic {@link ICombatResourceProvider} instances
 * for Hackers 'n Slashers Energy, Style Points, and standard Vanilla resource pools.
 */
public final class VanillaResourceProviders {

    public static final ResourceLocation ENERGY_ID = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "energy");
    public static final ResourceLocation STYLE_ID = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "style");
    public static final ResourceLocation HEALTH_ID = ResourceLocation.withDefaultNamespace("health");
    public static final ResourceLocation FOOD_ID = ResourceLocation.withDefaultNamespace("food");
    public static final ResourceLocation EXPERIENCE_ID = ResourceLocation.withDefaultNamespace("experience");
    public static final ResourceLocation AIR_ID = ResourceLocation.withDefaultNamespace("air");

    private VanillaResourceProviders() {
    }

    /**
     * Registers all built-in resource providers into {@link CombatResourceRegistry}.
     */
    public static void registerAll() {
        CombatResourceRegistry.registerNativeProvider(new HnsEnergyProvider());
        CombatResourceRegistry.registerNativeProvider(new HnsStyleProvider());
        CombatResourceRegistry.registerNativeProvider(new VanillaHealthProvider());
        CombatResourceRegistry.registerNativeProvider(new VanillaFoodProvider());
        CombatResourceRegistry.registerNativeProvider(new VanillaExperienceProvider());
        CombatResourceRegistry.registerNativeProvider(new VanillaAirProvider());
    }

    private static final class HnsEnergyProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return ENERGY_ID;
        }

        @Override
        public List<String> getAliases() {
            CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(ENERGY_ID);
            if (def != null && !def.getAliases().isEmpty()) {
                return def.getAliases();
            }
            return List.of("energy", "stamina");
        }

        @Override
        public boolean isEnabled() {
            CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(ENERGY_ID);
            return def == null || def.isEnabled();
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity instanceof Player player ? EnergyHelper.getRawCurrentEnergy(player) : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return EnergyHelper.getMaxEnergy();
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            return entity instanceof Player player && EnergyHelper.tryConsumeRaw(player, (float) amount, simulate);
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            return entity instanceof Player player ? EnergyHelper.restoreRaw(player, (float) amount, true) : 0.0;
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity instanceof Player player) {
                EnergyHelper.setRaw(player, (float) value, true);
            }
        }
    }

    private static final class HnsStyleProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return STYLE_ID;
        }

        @Override
        public List<String> getAliases() {
            CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(STYLE_ID);
            if (def != null && !def.getAliases().isEmpty()) {
                return def.getAliases();
            }
            return List.of("style", "style_points");
        }

        @Override
        public boolean isEnabled() {
            CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(STYLE_ID);
            return def == null || def.isEnabled();
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity instanceof Player player ? StyleResourceHelper.getRawStylePoints(player) : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(STYLE_ID);
            return def != null ? def.getMax() : 100.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (!(entity instanceof Player player)) {
                return false;
            }
            if (amount <= 0.0) {
                return true;
            }
            double current = StyleResourceHelper.getRawStylePoints(player);
            if (current < amount) {
                return false;
            }
            if (!simulate) {
                StyleResourceHelper.setRawStylePoints(player, (byte) Math.max(0, Math.round(current - amount)));
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            if (!(entity instanceof Player player) || amount <= 0.0) {
                return 0.0;
            }
            int before = StyleResourceHelper.getRawStylePoints(player);
            int max = (int) Math.min(Byte.MAX_VALUE, Math.round(getMax(player)));
            int after = (int) Math.min(max, before + Math.round(amount));
            StyleResourceHelper.setRawStylePoints(player, (byte) after);
            return Math.max(0.0, after - before);
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity instanceof Player player) {
                int max = (int) Math.min(Byte.MAX_VALUE, Math.round(getMax(player)));
                int clamped = (int) Math.max(0, Math.min(max, Math.round(value)));
                StyleResourceHelper.setRawStylePoints(player, (byte) clamped);
            }
        }
    }

    private static final class VanillaHealthProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return HEALTH_ID;
        }

        @Override
        public List<String> getAliases() {
            return List.of("health", "hp");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity != null ? entity.getHealth() : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return entity != null ? entity.getMaxHealth() : 20.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (entity == null) {
                return false;
            }
            if (amount <= 0.0) {
                return true;
            }
            if (entity instanceof Player player && player.isCreative()) {
                return true;
            }
            float current = entity.getHealth();
            if (current < amount) {
                return false;
            }
            if (!simulate) {
                entity.setHealth((float) Math.max(0.0, current - amount));
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            if (entity == null || amount <= 0.0) {
                return 0.0;
            }
            float before = entity.getHealth();
            entity.heal((float) amount);
            return Math.max(0.0, entity.getHealth() - before);
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity != null) {
                entity.setHealth((float) Math.max(0.0, Math.min(entity.getMaxHealth(), value)));
            }
        }
    }

    private static final class VanillaFoodProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return FOOD_ID;
        }

        @Override
        public List<String> getAliases() {
            return List.of("food", "hunger");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity instanceof Player player ? player.getFoodData().getFoodLevel() : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return 20.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (!(entity instanceof Player player)) {
                return false;
            }
            if (amount <= 0.0) {
                return true;
            }
            if (player.isCreative()) {
                return true;
            }
            int current = player.getFoodData().getFoodLevel();
            int cost = (int) Math.ceil(amount);
            if (current < cost) {
                return false;
            }
            if (!simulate) {
                player.getFoodData().setFoodLevel(Math.max(0, current - cost));
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            if (!(entity instanceof Player player) || amount <= 0.0) {
                return 0.0;
            }
            int before = player.getFoodData().getFoodLevel();
            int after = (int) Math.min(20, before + Math.round(amount));
            player.getFoodData().setFoodLevel(after);
            return Math.max(0.0, after - before);
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity instanceof Player player) {
                player.getFoodData().setFoodLevel((int) Math.max(0, Math.min(20, Math.round(value))));
            }
        }
    }

    private static final class VanillaExperienceProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return EXPERIENCE_ID;
        }

        @Override
        public List<String> getAliases() {
            return List.of("xp", "experience");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity instanceof Player player ? player.totalExperience : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (!(entity instanceof Player player)) {
                return false;
            }
            if (amount <= 0.0) {
                return true;
            }
            if (player.isCreative()) {
                return true;
            }
            int cost = (int) Math.ceil(amount);
            if (player.totalExperience < cost) {
                return false;
            }
            if (!simulate) {
                player.giveExperiencePoints(-cost);
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            if (!(entity instanceof Player player) || amount <= 0.0) {
                return 0.0;
            }
            int before = player.totalExperience;
            player.giveExperiencePoints((int) Math.round(amount));
            return Math.max(0.0, player.totalExperience - before);
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity instanceof Player player) {
                int target = (int) Math.max(0, Math.round(value));
                player.giveExperiencePoints(target - player.totalExperience);
            }
        }
    }

    private static final class VanillaAirProvider implements ICombatResourceProvider {

        @Override
        public ResourceLocation getId() {
            return AIR_ID;
        }

        @Override
        public List<String> getAliases() {
            return List.of("air", "oxygen");
        }

        @Override
        public double getCurrent(LivingEntity entity) {
            return entity != null ? Math.max(0, entity.getAirSupply()) : 0.0;
        }

        @Override
        public double getMax(LivingEntity entity) {
            return entity != null ? entity.getMaxAirSupply() : 300.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            if (entity == null) {
                return false;
            }
            if (amount <= 0.0) {
                return true;
            }
            int current = entity.getAirSupply();
            int cost = (int) Math.ceil(amount);
            if (current < cost) {
                return false;
            }
            if (!simulate) {
                entity.setAirSupply(Math.max(0, current - cost));
            }
            return true;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            if (entity == null || amount <= 0.0) {
                return 0.0;
            }
            int before = entity.getAirSupply();
            int after = (int) Math.min(entity.getMaxAirSupply(), before + Math.round(amount));
            entity.setAirSupply(after);
            return Math.max(0.0, after - before);
        }

        @Override
        public void set(LivingEntity entity, double value) {
            if (entity != null) {
                entity.setAirSupply((int) Math.max(0, Math.min(entity.getMaxAirSupply(), Math.round(value))));
            }
        }
    }
}
