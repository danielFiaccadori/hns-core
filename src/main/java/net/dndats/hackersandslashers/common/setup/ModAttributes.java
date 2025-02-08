package net.dndats.hackersandslashers.common.setup;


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

@EventBusSubscriber(bus = EventBusSubscriber.Bus.MOD)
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

    public static final DeferredHolder<Attribute, Attribute> BASH_RECHARGE = ATTRIBUTES.register(
            "bash_recharge", () ->
                    new RangedAttribute("attribute.hackersandslashers.bash_recharge", HackersAndSlashers.serverConfig.base_bash_cooldown, 10, 120)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> PARRY_RECHARGE = ATTRIBUTES.register(
            "parry_recharge", () ->
                    new RangedAttribute("attribute.hackersandslashers.parry_recharge", HackersAndSlashers.serverConfig.base_parry_cooldown, 10, 120)
                            .setSyncable(true)
    );

    @SubscribeEvent
    public static void addAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, ModAttributes.SNEAKINESS);
        event.add(EntityType.PLAYER, ModAttributes.SNEAKY_ATTACK_POWER);
        event.add(EntityType.PLAYER, ModAttributes.RIPOSTE_POWER);
        event.add(EntityType.PLAYER, ModAttributes.HEADSHOT_POWER);
        event.add(EntityType.PLAYER, ModAttributes.BASH_RECHARGE);
        event.add(EntityType.PLAYER, ModAttributes.PARRY_RECHARGE);
    }

    public static void register(IEventBus eventBus) {
        ATTRIBUTES.register(eventBus);
    }

}
