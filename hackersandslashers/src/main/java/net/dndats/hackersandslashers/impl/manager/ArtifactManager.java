package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.common.data.PlayerArtifactData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent.AbilityEntry;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.utils.helper.ArtifactHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class ArtifactManager {

    private static final List<String> SLOT_KEYBINDS = List.of("ability_2", "ability_3", "ability_4");

    private ArtifactManager() {
    }

    @Nullable
    public static String resolveKeybindForSlot(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= SLOT_KEYBINDS.size()) {
            return null;
        }
        return SLOT_KEYBINDS.get(slotIndex);
    }

    public static boolean canEquipInSlot(@Nullable ItemStack stack, int slotIndex) {
        return slotIndex >= 0
                && slotIndex < PlayerArtifactData.SLOT_COUNT
                && ArtifactHelper.isArtifactItem(stack);
    }

    public static void syncToClient(@Nullable Player player) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA).syncToClient(player);
    }

    public static void handleEquipRequest(Player player, int slotIndex, int sourceInvSlot, ItemStack clientStack) {
        if (player == null || slotIndex < 0 || slotIndex >= PlayerArtifactData.SLOT_COUNT) {
            return;
        }

        ItemStack carried = player.containerMenu.getCarried();
        ItemStack equippedStack = ItemStack.EMPTY;
        boolean equippedFromInventorySlot = false;

        if (sourceInvSlot >= 0 && sourceInvSlot < player.getInventory().getContainerSize()) {
            ItemStack inSlot = player.getInventory().getItem(sourceInvSlot);
            if (canEquipInSlot(inSlot, slotIndex)) {
                equippedStack = inSlot.copyWithCount(1);
                inSlot.shrink(1);
                if (inSlot.isEmpty()) {
                    player.getInventory().setItem(sourceInvSlot, ItemStack.EMPTY);
                }
                equippedFromInventorySlot = true;
            } else if (player.isCreative() && canEquipInSlot(clientStack, slotIndex)) {
                equippedStack = clientStack.copyWithCount(1);
                equippedFromInventorySlot = true;
            }
        } else if (canEquipInSlot(carried, slotIndex)) {
            equippedStack = carried.copyWithCount(1);
            carried.shrink(1);
            if (carried.isEmpty()) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
            }
        } else if (player.isCreative() && canEquipInSlot(clientStack, slotIndex)) {
            equippedStack = clientStack.copyWithCount(1);
            if (!carried.isEmpty() && ItemStack.isSameItemSameComponents(carried, clientStack)) {
                carried.shrink(1);
                if (carried.isEmpty()) {
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                }
            }
        } else if (canEquipInSlot(clientStack, slotIndex)) {
            int invSlot = player.getInventory().findSlotMatchingItem(clientStack);
            if (invSlot != -1) {
                ItemStack inInv = player.getInventory().getItem(invSlot);
                equippedStack = inInv.copyWithCount(1);
                inInv.shrink(1);
                if (inInv.isEmpty()) {
                    player.getInventory().setItem(invSlot, ItemStack.EMPTY);
                }
                equippedFromInventorySlot = true;
            }
        }

        PlayerArtifactData artifactData = player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        ItemStack previousStack = artifactData.getArtifact(slotIndex);

        if (equippedStack.isEmpty()) {
            if (!player.isCreative()) {
                player.containerMenu.broadcastFullState();
            }
            artifactData.syncToClient(player);
            return;
        }

        if (!previousStack.isEmpty()) {
            if (player.isCreative() && !equippedFromInventorySlot) {
                // Handled locally on the creative client cursor
            } else if (!equippedFromInventorySlot && player.containerMenu.getCarried().isEmpty()) {
                player.containerMenu.setCarried(previousStack);
            } else if (!player.getInventory().add(previousStack)) {
                player.drop(previousStack, false);
            }
        }

        artifactData.setArtifact(slotIndex, equippedStack);
        cancelReplacedAbilityIfUnused(player, artifactData, previousStack);

        if (!player.isCreative() || equippedFromInventorySlot) {
            player.containerMenu.broadcastChanges();
            if (!player.isCreative()) {
                player.containerMenu.broadcastFullState();
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.85f, 1.15f);
        artifactData.syncToClient(player);
    }

    public static void handleUnequipRequest(Player player, int slotIndex, boolean quickMove) {
        if (player == null || slotIndex < 0 || slotIndex >= PlayerArtifactData.SLOT_COUNT) {
            return;
        }

        PlayerArtifactData artifactData = player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        ItemStack currentStack = artifactData.getArtifact(slotIndex);
        if (currentStack.isEmpty()) {
            if (!player.isCreative()) {
                player.containerMenu.broadcastFullState();
            }
            artifactData.syncToClient(player);
            return;
        }

        if (quickMove) {
            if (!player.getInventory().add(currentStack)) {
                if (!player.isCreative()) {
                    player.containerMenu.broadcastFullState();
                }
                artifactData.syncToClient(player);
                return;
            }
        } else if (!player.isCreative()) {
            ItemStack carried = player.containerMenu.getCarried();
            if (carried.isEmpty()) {
                player.containerMenu.setCarried(currentStack);
            } else if (!player.getInventory().add(currentStack)) {
                player.drop(currentStack, false);
            }
        }

        artifactData.setArtifact(slotIndex, ItemStack.EMPTY);
        cancelReplacedAbilityIfUnused(player, artifactData, currentStack);

        if (!player.isCreative() || quickMove) {
            player.containerMenu.broadcastChanges();
            if (!player.isCreative()) {
                player.containerMenu.broadcastFullState();
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.75f, 0.9f);
        artifactData.syncToClient(player);
    }

    private static void cancelReplacedAbilityIfUnused(Player player, PlayerArtifactData data, ItemStack removedStack) {
        if (removedStack.isEmpty()) {
            return;
        }
        ArtifactDefinition removedDef = ArtifactHelper.resolveArtifact(removedStack);
        AbilityEntry removedEntry = removedDef != null ? removedDef.getAbilityEntry() : null;
        ResourceLocation removedAbilityId = removedEntry != null ? removedEntry.abilityId() : null;
        if (removedAbilityId == null) {
            return;
        }

        for (ItemStack remaining : data.getAllArtifacts()) {
            ArtifactDefinition remainingDef = ArtifactHelper.resolveArtifact(remaining);
            AbilityEntry remainingEntry = remainingDef != null ? remainingDef.getAbilityEntry() : null;
            if (remainingEntry != null && removedAbilityId.equals(remainingEntry.abilityId())) {
                return;
            }
        }
        AbilityManager.cancelAbilityById(player, removedAbilityId);
    }
}
