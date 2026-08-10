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

    public static final DeferredHolder<Attribute, Attribute> MAX_ENERGY = ATTRIBUTES.register(
            "max_energy", () ->
                    new RangedAttribute("attribute.hackersandslashers.max_energy", 20, 0, 2000)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> PARRY_RECHARGE_REDUCTION = ATTRIBUTES.register(
            "parry_recharge_reduction", () ->
                    new RangedAttribute("attribute.hackersandslashers.parry_recharge_reduction", 0.0, 0.0, 100.0)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> ATTACK_REACH = ATTRIBUTES.register(
            "attack_reach", () ->
                    new RangedAttribute("attribute.hackersandslashers.attack_reach", 0.65, 0.0, 5.0)
                            .setSyncable(true)
    );

    @SubscribeEvent
    public static void addAttributesToPlayers(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, ModAttributes.SNEAKINESS);
        event.add(EntityType.PLAYER, ModAttributes.POSTURE);
        event.add(EntityType.PLAYER, ModAttributes.PARRY_RECHARGE_REDUCTION);
        event.add(EntityType.PLAYER, ModAttributes.SNEAKY_ATTACK_POWER);
        event.add(EntityType.PLAYER, ModAttributes.RIPOSTE_POWER);
        event.add(EntityType.PLAYER, ModAttributes.HEADSHOT_POWER);
        event.add(EntityType.PLAYER, ModAttributes.MAX_ENERGY);
        event.add(EntityType.PLAYER, ModAttributes.ATTACK_REACH);
    }

    public static void register(IEventBus eventBus) {
        ATTRIBUTES.register(eventBus);
    }

}
