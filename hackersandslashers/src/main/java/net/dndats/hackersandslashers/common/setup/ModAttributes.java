package net.dndats.hackersandslashers.common.setup;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class ModAttributes {

    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(BuiltInRegistries.ATTRIBUTE, HackersAndSlashers.MODID);

    public static final DeferredHolder<Attribute, Attribute> SNEAKINESS = ATTRIBUTES.register(
            "sneakiness", () ->
                    new RangedAttribute("attribute.hackersandslashers.sneakiness", 0, -100, 100)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> SNEAKY_ATTACK_POWER = ATTRIBUTES.register(
            "sneaky_attack_power", () ->
                    new RangedAttribute("attribute.hackersandslashers.sneaky_attack_power", 0, -1024, 1024)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> RIPOSTE_POWER = ATTRIBUTES.register(
            "riposte_power", () ->
                    new RangedAttribute("attribute.hackersandslashers.riposte_power", 0, -1024, 1024)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> HEADSHOT_POWER = ATTRIBUTES.register(
            "headshot_power", () ->
                    new RangedAttribute("attribute.hackersandslashers.headshot_power", 0, -1024, 1024)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> POSTURE = ATTRIBUTES.register(
            "posture", () ->
                    new RangedAttribute("attribute.hackersandslashers.posture", 0, -2048, 2048)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> ENERGY_RECHARGE = ATTRIBUTES.register(
            "energy_recharge", () ->
                    new RangedAttribute("attribute.hackersandslashers.energy_recharge", 40.0, 1.0, 1024.0)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> ATTACK_REACH = ATTRIBUTES.register(
            "attack_reach", () ->
                    new RangedAttribute("attribute.hackersandslashers.attack_reach", 0, 0.0, 5.0)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> LETHALITY = ATTRIBUTES.register(
            "lethality", () ->
                    new RangedAttribute("attribute.hackersandslashers.lethality", 0.0, 0.0, 2048.0)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> ARMOR_PENETRATION = ATTRIBUTES.register(
            "armor_penetration", () ->
                    new RangedAttribute("attribute.hackersandslashers.armor_penetration", 0.0, 0.0, 100.0)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> CRITICAL_MULTIPLIER = ATTRIBUTES.register(
            "critical_multiplier", () ->
                    new RangedAttribute("attribute.hackersandslashers.critical_multiplier", 0.0, 0.0, 100.0)
                            .setSyncable(true)
    );

    @SubscribeEvent
    public static void addAttributesToPlayers(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, ModAttributes.SNEAKINESS);
        event.add(EntityType.PLAYER, ModAttributes.POSTURE);
        event.add(EntityType.PLAYER, ModAttributes.SNEAKY_ATTACK_POWER);
        event.add(EntityType.PLAYER, ModAttributes.RIPOSTE_POWER);
        event.add(EntityType.PLAYER, ModAttributes.HEADSHOT_POWER);
        event.add(EntityType.PLAYER, ModAttributes.ENERGY_RECHARGE);
        event.add(EntityType.PLAYER, ModAttributes.ATTACK_REACH);
        event.add(EntityType.PLAYER, ModAttributes.LETHALITY);
        event.add(EntityType.PLAYER, ModAttributes.ARMOR_PENETRATION);
        event.add(EntityType.PLAYER, ModAttributes.CRITICAL_MULTIPLIER);
    }

    public static void register(IEventBus eventBus) {
        ATTRIBUTES.register(eventBus);
    }

}
