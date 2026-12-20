package net.dndats.hackersandslashers.impl.manager;

import net.dndats.hackersandslashers.common.data.PairedWeaponData;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.UnaryOperator;

public final class SynergyManager {

    public record UnpairResult(ItemStack primary, ItemStack secondary) {
    }

    private SynergyManager() {
    }

    public static ItemStack pairWeapons(ItemStack primary, ItemStack secondary) {
        if (!SynergyHelper.canPair(primary, secondary)) {
            return ItemStack.EMPTY;
        }
        return pairWeaponsUnchecked(primary, secondary);
    }

    public static ItemStack pairWeaponsUnchecked(ItemStack primary, ItemStack secondary) {
        ItemStack paired = primary.copyWithCount(1);
        paired.set(ModDataComponents.PAIRED_WEAPON.get(), new PairedWeaponData(secondary.copyWithCount(1)));
        return paired;
    }

    public static UnpairResult unpair(ItemStack pairedStack) {
        if (!SynergyHelper.hasPairedWeapon(pairedStack)) {
            return new UnpairResult(pairedStack.copy(), ItemStack.EMPTY);
        }
        ItemStack primary = pairedStack.copy();
        ItemStack secondary = SynergyHelper.getSecondaryWeaponCopy(primary);
        primary.remove(ModDataComponents.PAIRED_WEAPON.get());
        return new UnpairResult(primary, secondary);
    }

    public static boolean handleInventoryInteraction(
            Player player,
            Slot slot,
            ClickAction action,
            ItemStack carried,
            SlotAccess carriedAccess
    ) {
        if (player == null || slot == null || carriedAccess == null) {
            return false;
        }
        ItemStack slotItem = slot.getItem();

        if (!carried.isEmpty() && !slotItem.isEmpty() && SynergyHelper.canPair(slotItem, carried)) {
            if (!slot.mayPlace(slotItem)) {
                return false;
            }
            ItemStack paired = pairWeaponsUnchecked(slotItem, carried);
            slot.set(paired);
            carriedAccess.set(ItemStack.EMPTY);
            playPairSound(player, 1.35f);
            return true;
        }

        if (!SynergyHelper.hasPairedWeapon(carried) || !slotItem.isEmpty()) {
            return false;
        }

        switch (action) {
            case SECONDARY -> {
                UnpairResult result = unpair(carried);
                if (!slot.mayPlace(result.secondary())) {
                    return false;
                }
                slot.set(result.secondary());
                carriedAccess.set(result.primary());
                playPairSound(player, 1.0f);
                return true;
            }
            case PRIMARY -> {
                if (!isRestrictedWorkstationSlot(player, slot)) {
                    return false;
                }
                UnpairResult result = unpair(carried);
                if (!slot.mayPlace(result.primary())) {
                    return false;
                }
                slot.set(result.primary());
                carriedAccess.set(result.secondary());
                playPairSound(player, 1.0f);
                return true;
            }
        }
        return false;
    }

    public static boolean isRestrictedWorkstationMenu(@Nullable AbstractContainerMenu menu) {
        return menu instanceof EnchantmentMenu
                || menu instanceof AnvilMenu
                || menu instanceof GrindstoneMenu
                || menu instanceof SmithingMenu;
    }

    public static boolean isRestrictedWorkstationSlot(Player player, Slot slot) {
        return isRestrictedWorkstationMenu(player.containerMenu)
                && slot.container != player.getInventory();
    }

    public static boolean swapHands(ServerPlayer player) {
        if (player == null || player.isSpectator() || PlayerHelper.isGuarding(player)) {
            return false;
        }
        ItemStack mainHand = player.getMainHandItem();
        if (!SynergyHelper.hasPairedWeapon(mainHand)) {
            return false;
        }
        UnpairResult result = unpair(mainHand);
        if (result.secondary().isEmpty()) {
            return false;
        }
        ItemStack swapped = pairWeaponsUnchecked(result.secondary(), result.primary());
        player.setItemInHand(InteractionHand.MAIN_HAND, swapped);
        PlayerHelper.setComboIndex(player, 0);
        player.inventoryMenu.broadcastChanges();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.45f, 1.25f);
        return true;
    }

    @Nullable
    public static ItemStack handleDrop(Player player, boolean dropAll) {
        if (player == null || dropAll) {
            return null;
        }
        int selectedSlot = player.getInventory().selected;
        ItemStack selected = player.getInventory().getItem(selectedSlot);
        if (!SynergyHelper.hasPairedWeapon(selected)) {
            return null;
        }
        UnpairResult result = unpair(selected);
        player.getInventory().setItem(selectedSlot, result.primary());
        return result.secondary();
    }

    public static boolean handleContainerDoClick(
            AbstractContainerMenu menu,
            int slotId,
            int button,
            ClickType clickType,
            Player player
    ) {
        if (menu == null || player == null || slotId < 0 || slotId >= menu.slots.size()) {
            return false;
        }
        Slot slot = menu.slots.get(slotId);
        ItemStack slotStack = slot.getItem();
        if (!SynergyHelper.hasPairedWeapon(slotStack)) {
            return false;
        }

        return switch (clickType) {
            case THROW -> {
                if (button != 0 || !menu.getCarried().isEmpty() || !slot.mayPickup(player)) {
                    yield false;
                }
                UnpairResult result = unpair(slotStack);
                slot.set(result.primary());
                player.drop(result.secondary(), true);
                yield true;
            }
            case QUICK_MOVE -> {
                if (!isRestrictedWorkstationMenu(menu) || slot.container != player.getInventory() || !slot.mayPickup(player)) {
                    yield false;
                }
                UnpairResult result = unpair(slotStack);
                for (Slot targetSlot : menu.slots) {
                    if (targetSlot.container != player.getInventory()
                            && !(targetSlot instanceof ResultSlot)
                            && !targetSlot.hasItem()
                            && targetSlot.mayPlace(result.primary())) {
                        targetSlot.setByPlayer(result.primary());
                        slot.set(result.secondary());
                        playPairSound(player, 1.0f);
                        yield true;
                    }
                }
                yield true;
            }
            default -> false;
        };
    }

    public static void updateSecondaryWeapon(ItemStack mainHand, UnaryOperator<ItemStack> mutator) {
        if (!SynergyHelper.hasPairedWeapon(mainHand)) {
            return;
        }
        ItemStack copy = SynergyHelper.getSecondaryWeaponCopy(mainHand);
        ItemStack updated = mutator.apply(copy);
        if (updated == null || updated.isEmpty()) {
            mainHand.remove(ModDataComponents.PAIRED_WEAPON.get());
            return;
        }
        mainHand.set(ModDataComponents.PAIRED_WEAPON.get(), new PairedWeaponData(updated));
    }

    public static void damageSecondaryWeapon(
            ServerLevel level,
            @Nullable LivingEntity holder,
            ItemStack mainHand,
            int amount
    ) {
        if (level == null || amount <= 0 || !SynergyHelper.hasPairedWeapon(mainHand)) {
            return;
        }
        updateSecondaryWeapon(mainHand, secondary -> {
            secondary.hurtAndBreak(amount, level, holder, brokenItem -> {
                if (holder != null) {
                    level.playSound(
                            null,
                            holder.getX(),
                            holder.getY(),
                            holder.getZ(),
                            SoundEvents.ITEM_BREAK,
                            holder.getSoundSource(),
                            0.8F,
                            0.8F + level.random.nextFloat() * 0.4F
                    );
                }
            });
            return secondary;
        });
    }

    private static void playPairSound(Player player, float pitch) {
        if (player.level().isClientSide()) {
            player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.55f, pitch);
        }
    }
}
