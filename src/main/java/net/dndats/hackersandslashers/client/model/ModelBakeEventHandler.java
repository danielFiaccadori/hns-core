package net.dndats.hackersandslashers.client.model;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.Map;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ModelBakeEventHandler {

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();

        for (Map.Entry<ModelResourceLocation, BakedModel> entry : models.entrySet()) {
            ModelResourceLocation mrl = entry.getKey();

            // Check if the resource location is a model for an item (inventory variant)
            if (mrl.variant().equals("inventory")) {
                    // Extract the item's resource location
                    ResourceLocation itemLocation = mrl.id();
                    
                    // Wrap the baked model
                    BakedModel originalModel = entry.getValue();
                    CustomWeaponBakedModel customModel = new CustomWeaponBakedModel(originalModel, itemLocation);
                    
                    // Replace in registry
                    entry.setValue(customModel);
                }
            }
        }
    }
