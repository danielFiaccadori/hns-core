package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers custom items for Hackers &amp; Slashers, including runes and fragments.
 */
public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(HackersAndSlashers.MODID);

    public static final DeferredItem<RuneItem> RUNE =
            ITEMS.registerItem("rune", RuneItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<RuneItem> FRAGMENT =
            ITEMS.registerItem("fragment", RuneItem::new, new Item.Properties().stacksTo(1));

    /**
     * Populates creative mode tabs with augment item stacks for each loaded rune and fragment.
     *
     * @param event The build creative mode tab contents event.
     */
    public static void buildCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT || event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            for (ResourceLocation runeId : RuneDefinitionLoader.INSTANCE.getAllRunes().keySet()) {
                event.accept(RuneManager.createRuneStack(runeId, 1));
            }
        }
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
