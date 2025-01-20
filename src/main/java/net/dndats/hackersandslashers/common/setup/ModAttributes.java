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

    public static final DeferredHolder<Attribute, Attribute> SNEAKY_ATTACK_FACTOR = ATTRIBUTES.register(
            "sneaky_attack_factor", () ->
                    new RangedAttribute("attribute.hackersandslashers.sneaky_attack_factor", 0, -1024, 1024)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> RIPOSTE_FACTOR= ATTRIBUTES.register(
            "riposte_factor", () ->
                    new RangedAttribute("attribute.hackersandslashers.riposte_factor", 0, -1024, 1024)
                            .setSyncable(true)
    );

    public static final DeferredHolder<Attribute, Attribute> HEADSHOT_FACTOR = ATTRIBUTES.register(
            "headshot_factor", () ->
                    new RangedAttribute("attribute.hackersandslashers.headshot_factor", 0, -1024, 1024)
                            .setSyncable(true)
    );

    @SubscribeEvent
    public static void addAttributes(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, ModAttributes.SNEAKINESS);
        event.add(EntityType.PLAYER, ModAttributes.SNEAKY_ATTACK_FACTOR);
        event.add(EntityType.PLAYER, ModAttributes.RIPOSTE_FACTOR);
        event.add(EntityType.PLAYER, ModAttributes.HEADSHOT_FACTOR);
    }

    public static void register(IEventBus eventBus) {
        ATTRIBUTES.register(eventBus);
    }

}
